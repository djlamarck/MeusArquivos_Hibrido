package com.mod.meusarquivos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

public class PdfPageView extends View {

    private static final float MAX_ZOOM = 5f;

    private Bitmap bitmap;
    private final List<RectF> highlights = new ArrayList<RectF>();
    private RectF currentHighlight;

    private final Matrix matrix = new Matrix();
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG
            | Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint currentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float fit = 1f;
    private float zoom = 1f;
    private float tx = 0f;
    private float ty = 0f;

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    public PdfPageView(Context context) {
        super(context);
        highlightPaint.setColor(0x66FFD54F);
        currentPaint.setColor(0x99FF9800);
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
                        constrain();
                        updateMatrix();
                        invalidate();
                        return true;
                    }
                });
        gestureDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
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
                        constrain();
                        updateMatrix();
                        invalidate();
                        return true;
                    }

                    @Override
                    public boolean onScroll(MotionEvent e1, MotionEvent e2,
                                            float distanceX, float distanceY) {
                        if (zoom <= 1.01f) return false;
                        tx -= distanceX;
                        ty -= distanceY;
                        constrain();
                        updateMatrix();
                        invalidate();
                        return true;
                    }
                });
    }

    public void setPage(Bitmap pageBitmap) {
        if (bitmap != null && bitmap != pageBitmap) {
            try { bitmap.recycle(); } catch (Throwable ignored) {}
        }
        bitmap = pageBitmap;
        zoom = 1f;
        tx = 0f;
        ty = 0f;
        if (bitmap != null && getWidth() > 0) {
            fit = getWidth() / (float) bitmap.getWidth();
        }
        updateMatrix();
        requestLayout();
        invalidate();
    }

    public void setHighlights(List<RectF> rects, RectF current) {
        highlights.clear();
        if (rects != null) highlights.addAll(rects);
        currentHighlight = current;
        invalidate();
    }

    public Bitmap getBitmap() {
        return bitmap;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (bitmap != null && bitmap.getWidth() > 0 && w > 0) {
            fit = w / (float) bitmap.getWidth();
        }
        constrain();
        updateMatrix();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height;
        if (bitmap != null && bitmap.getWidth() > 0) {
            height = Math.max(1, Math.round(width * bitmap.getHeight() / (float) bitmap.getWidth()));
        } else {
            height = Math.max(1, heightMeasureSpec != 0
                    ? MeasureSpec.getSize(heightMeasureSpec) : ThemeUtils.dp(getContext(), 600));
        }
        setMeasuredDimension(width, height);
    }

    private void updateMatrix() {
        float s = fit * zoom;
        matrix.setScale(s, s);
        matrix.postTranslate(tx, ty);
    }

    private void constrain() {
        if (bitmap == null) return;
        int viewW = getWidth();
        int viewH = getHeight();
        if (viewW <= 0 || viewH <= 0) return;
        float s = fit * zoom;
        float contentW = bitmap.getWidth() * s;
        float contentH = bitmap.getHeight() * s;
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
    protected void onDraw(Canvas canvas) {
        if (bitmap == null || bitmap.isRecycled()) return;
        canvas.save();
        canvas.concat(matrix);
        canvas.drawBitmap(bitmap, 0, 0, bitmapPaint);
        for (RectF rect : highlights) {
            canvas.drawRoundRect(rect, 4f, 4f, highlightPaint);
        }
        if (currentHighlight != null) {
            canvas.drawRoundRect(currentHighlight, 4f, 4f, currentPaint);
        }
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null) {
                parent.requestDisallowInterceptTouchEvent(zoom > 1.01f);
            }
        }
        return true;
    }
}
