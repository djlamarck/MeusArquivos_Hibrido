package com.mod.meusarquivos;

import android.content.Context;
import android.graphics.Canvas;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewGroup;

public class PdfZoomView extends ViewGroup {

    public interface OnViewportChangeListener {
        void onViewportChanged();
    }

    private static final float MAX_ZOOM = 4f;

    private float zoom = 1f;
    private float tx = 0f;
    private float ty = 0f;

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;
    private OnViewportChangeListener listener;

    public PdfZoomView(Context context) {
        super(context);
        setWillNotDraw(false);
        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        float factor = detector.getScaleFactor();
                        if (Float.isNaN(factor) || factor <= 0f) return true;
                        float next = Math.max(1f, Math.min(MAX_ZOOM, zoom * factor));
                        float real = next / zoom;
                        tx = detector.getFocusX() - (detector.getFocusX() - tx) * real;
                        ty = detector.getFocusY() - (detector.getFocusY() - ty) * real;
                        zoom = next;
                        clamp();
                        invalidate();
                        notifyViewport();
                        return true;
                    }

                    @Override
                    public void onScaleEnd(ScaleGestureDetector detector) {
                        notifyViewport();
                    }
                });
        gestureDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onScroll(MotionEvent e1, MotionEvent e2,
                                            float distanceX, float distanceY) {
                        tx -= distanceX;
                        ty -= distanceY;
                        clamp();
                        invalidate();
                        notifyViewport();
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        if (zoom > 1.15f) {
                            zoom = 1f;
                            tx = 0f;
                            ty = 0f;
                        } else {
                            float target = 2.5f;
                            float real = target / zoom;
                            tx = e.getX() - (e.getX() - tx) * real;
                            ty = e.getY() - (e.getY() - ty) * real;
                            zoom = target;
                        }
                        clamp();
                        invalidate();
                        notifyViewport();
                        return true;
                    }
                });
    }

    public void setOnViewportChangeListener(OnViewportChangeListener l) {
        listener = l;
    }

    private void notifyViewport() {
        if (listener != null) listener.onViewportChanged();
    }

    public float getVisibleTop() {
        return (-ty) / zoom;
    }

    public float getVisibleBottom() {
        return (getHeight() - ty) / zoom;
    }

    public float getZoom() {
        return zoom;
    }

    public void scrollToPage(int pageTop) {
        ty = -pageTop * zoom;
        clamp();
        invalidate();
        notifyViewport();
    }

    private void clamp() {
        int viewW = getWidth();
        int viewH = getHeight();
        if (viewW <= 0 || viewH <= 0) return;
        float contentW = viewW * zoom;
        float contentH = getChildCount() > 0 ? getChildAt(0).getMeasuredHeight() * zoom : viewH;
        float minX, maxX, minY, maxY;
        if (contentW <= viewW) {
            minX = (viewW - contentW) / 2f;
            maxX = minX;
        } else {
            minX = viewW - contentW;
            maxX = 0f;
        }
        if (contentH <= viewH) {
            minY = (viewH - contentH) / 2f;
            maxY = minY;
        } else {
            minY = viewH - contentH;
            maxY = 0f;
        }
        tx = Math.max(minX, Math.min(maxX, tx));
        ty = Math.max(minY, Math.min(maxY, ty));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        if (getChildCount() > 0) {
            getChildAt(0).measure(
                    MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (getChildCount() > 0) {
            getChildAt(0).layout(0, 0, r - l, getChildAt(0).getMeasuredHeight());
        }
        clamp();
        notifyViewport();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        canvas.save();
        canvas.translate(tx, ty);
        canvas.scale(zoom, zoom);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        return true;
    }
}
