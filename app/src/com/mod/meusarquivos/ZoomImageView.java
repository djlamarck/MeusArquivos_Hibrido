package com.mod.meusarquivos;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

public class ZoomImageView extends ImageView {

    private final Matrix matrix = new Matrix();
    private final float[] values = new float[9];
    private float fitScale = 1f;
    private float drawableWidth = 0f;
    private float drawableHeight = 0f;
    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    public ZoomImageView(Context context) {
        super(context);
        init(context);
    }

    public ZoomImageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        setScaleType(ScaleType.MATRIX);
        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float factor = detector.getScaleFactor();
                if (Float.isNaN(factor) || factor <= 0f) return true;
                getImageMatrix().getValues(values);
                float current = values[Matrix.MSCALE_X];
                if (fitScale > 0f && current * factor < fitScale) {
                    factor = fitScale / current;
                }
                matrix.postScale(factor, factor, detector.getFocusX(), detector.getFocusY());
                constrain();
                setImageMatrix(matrix);
                return true;
            }
        });
        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                getImageMatrix().getValues(values);
                float current = values[Matrix.MSCALE_X];
                if (current > fitScale * 1.4f) {
                    fitToView();
                } else {
                    float target = fitScale * 2.2f;
                    float factor = target / current;
                    matrix.postScale(factor, factor, e.getX(), e.getY());
                    constrain();
                    setImageMatrix(matrix);
                }
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
                getImageMatrix().getValues(values);
                if (values[Matrix.MSCALE_X] > fitScale * 1.01f) {
                    matrix.postTranslate(-distanceX, -distanceY);
                    constrain();
                    setImageMatrix(matrix);
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public void setImageDrawable(Drawable drawable) {
        super.setImageDrawable(drawable);
        if (drawable != null) {
            drawableWidth = drawable.getIntrinsicWidth();
            drawableHeight = drawable.getIntrinsicHeight();
        } else {
            drawableWidth = 0f;
            drawableHeight = 0f;
        }
        fitToView();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fitToView();
    }

    private void fitToView() {
        int viewWidth = getWidth();
        int viewHeight = getHeight();
        if (viewWidth <= 0 || viewHeight <= 0 || drawableWidth <= 0f || drawableHeight <= 0f) {
            return;
        }
        fitScale = Math.min(viewWidth / drawableWidth, viewHeight / drawableHeight);
        float dx = (viewWidth - drawableWidth * fitScale) / 2f;
        float dy = (viewHeight - drawableHeight * fitScale) / 2f;
        matrix.reset();
        matrix.postScale(fitScale, fitScale);
        matrix.postTranslate(dx, dy);
        setImageMatrix(matrix);
    }

    private void constrain() {
        int viewWidth = getWidth();
        int viewHeight = getHeight();
        if (viewWidth <= 0 || viewHeight <= 0 || drawableWidth <= 0f || drawableHeight <= 0f) {
            return;
        }
        matrix.getValues(values);
        float scale = values[Matrix.MSCALE_X];
        if (scale < fitScale) {
            fitToView();
            return;
        }
        float transX = values[Matrix.MTRANS_X];
        float transY = values[Matrix.MTRANS_Y];
        float contentWidth = drawableWidth * scale;
        float contentHeight = drawableHeight * scale;
        float minX;
        float maxX;
        float minY;
        float maxY;
        if (contentWidth <= viewWidth) {
            minX = (viewWidth - contentWidth) / 2f;
            maxX = minX;
        } else {
            minX = viewWidth - contentWidth;
            maxX = 0f;
        }
        if (contentHeight <= viewHeight) {
            minY = (viewHeight - contentHeight) / 2f;
            maxY = minY;
        } else {
            minY = viewHeight - contentHeight;
            maxY = 0f;
        }
        float fixedX = Math.max(minX, Math.min(maxX, transX));
        float fixedY = Math.max(minY, Math.min(maxY, transY));
        if (fixedX != transX || fixedY != transY) {
            matrix.postTranslate(fixedX - transX, fixedY - transY);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);
        return true;
    }
}
