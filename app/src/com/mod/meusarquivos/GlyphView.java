package com.mod.meusarquivos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

public class GlyphView extends View {

    public static final int SEARCH = 1;
    public static final int SORT = 2;
    public static final int BACK = 3;
    public static final int MORE = 4;
    public static final int RECENTS = 5;
    public static final int CATEGORIES = 6;
    public static final int FILES = 7;
    public static final int IMAGE = 10;
    public static final int VIDEO = 11;
    public static final int AUDIO = 12;
    public static final int DOCUMENT = 13;
    public static final int DOWNLOAD = 14;
    public static final int APK = 15;
    public static final int ARCHIVE = 16;
    public static final int ALL_FILES = 17;
    public static final int FOLDER = 18;
    public static final int PLAY = 20;
    public static final int PAUSE = 21;
    public static final int STOP = 22;
    public static final int REWIND = 23;
    public static final int FORWARD = 24;
    public static final int CLOSE = 25;
    public static final int PENCIL = 26;

    private int glyphType = FILES;
    private int color = Color.WHITE;

    public GlyphView(Context context) {
        super(context);
    }

    public void setGlyph(int glyphType, int color) {
        this.glyphType = glyphType;
        this.color = color;
        invalidate();
    }

    public void setGlyphColor(int color) {
        this.color = color;
        invalidate();
    }

    public void setGlyphType(int glyphType) {
        this.glyphType = glyphType;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = Math.round(24 * getResources().getDisplayMetrics().density);
        int w = resolveSize(size, widthMeasureSpec);
        int h = resolveSize(size, heightMeasureSpec);
        int finalSize = Math.min(w, h);
        setMeasuredDimension(finalSize, finalSize);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float s = Math.min(w, h);
        if (s <= 0) return;
        float ox = (w - s) / 2f;
        float oy = (h - s) / 2f;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.085f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(color);
        fill.setStyle(Paint.Style.FILL);

        switch (glyphType) {
            case SEARCH: {
                canvas.drawCircle(ox + s * 0.42f, oy + s * 0.42f, s * 0.22f, p);
                canvas.drawLine(ox + s * 0.59f, oy + s * 0.59f,
                        ox + s * 0.82f, oy + s * 0.82f, p);
                break;
            }
            case SORT: {
                canvas.drawLine(ox + s * 0.20f, oy + s * 0.32f,
                        ox + s * 0.80f, oy + s * 0.32f, p);
                canvas.drawLine(ox + s * 0.20f, oy + s * 0.50f,
                        ox + s * 0.66f, oy + s * 0.50f, p);
                canvas.drawLine(ox + s * 0.20f, oy + s * 0.68f,
                        ox + s * 0.52f, oy + s * 0.68f, p);
                break;
            }
            case BACK: {
                Path path = new Path();
                path.moveTo(ox + s * 0.62f, oy + s * 0.20f);
                path.lineTo(ox + s * 0.34f, oy + s * 0.50f);
                path.lineTo(ox + s * 0.62f, oy + s * 0.80f);
                canvas.drawPath(path, p);
                break;
            }
            case MORE: {
                canvas.drawCircle(ox + s * 0.22f, oy + s * 0.50f, s * 0.075f, fill);
                canvas.drawCircle(ox + s * 0.50f, oy + s * 0.50f, s * 0.075f, fill);
                canvas.drawCircle(ox + s * 0.78f, oy + s * 0.50f, s * 0.075f, fill);
                break;
            }
            case RECENTS: {
                canvas.drawCircle(ox + s * 0.50f, oy + s * 0.50f, s * 0.31f, p);
                canvas.drawLine(ox + s * 0.50f, oy + s * 0.50f,
                        ox + s * 0.50f, oy + s * 0.29f, p);
                canvas.drawLine(ox + s * 0.50f, oy + s * 0.50f,
                        ox + s * 0.66f, oy + s * 0.58f, p);
                break;
            }
            case CATEGORIES: {
                float r = s * 0.06f;
                canvas.drawRoundRect(new RectF(ox + s * 0.20f, oy + s * 0.20f,
                        ox + s * 0.46f, oy + s * 0.46f), r, r, fill);
                canvas.drawRoundRect(new RectF(ox + s * 0.54f, oy + s * 0.20f,
                        ox + s * 0.80f, oy + s * 0.46f), r, r, fill);
                canvas.drawRoundRect(new RectF(ox + s * 0.20f, oy + s * 0.54f,
                        ox + s * 0.46f, oy + s * 0.80f), r, r, fill);
                canvas.drawRoundRect(new RectF(ox + s * 0.54f, oy + s * 0.54f,
                        ox + s * 0.80f, oy + s * 0.80f), r, r, fill);
                break;
            }
            case FILES:
            case FOLDER: {
                Path path = new Path();
                path.moveTo(ox + s * 0.14f, oy + s * 0.32f);
                path.lineTo(ox + s * 0.40f, oy + s * 0.32f);
                path.lineTo(ox + s * 0.49f, oy + s * 0.42f);
                path.lineTo(ox + s * 0.86f, oy + s * 0.42f);
                path.lineTo(ox + s * 0.86f, oy + s * 0.76f);
                path.lineTo(ox + s * 0.14f, oy + s * 0.76f);
                path.close();
                if (glyphType == FOLDER) {
                    canvas.drawPath(path, p);
                } else {
                    canvas.drawPath(path, fill);
                }
                break;
            }
            case IMAGE: {
                canvas.drawRoundRect(new RectF(ox + s * 0.16f, oy + s * 0.22f,
                        ox + s * 0.84f, oy + s * 0.78f), s * 0.08f, s * 0.08f, p);
                canvas.drawCircle(ox + s * 0.64f, oy + s * 0.39f, s * 0.065f, fill);
                Path path = new Path();
                path.moveTo(ox + s * 0.22f, oy + s * 0.72f);
                path.lineTo(ox + s * 0.42f, oy + s * 0.50f);
                path.lineTo(ox + s * 0.55f, oy + s * 0.63f);
                path.lineTo(ox + s * 0.66f, oy + s * 0.53f);
                path.lineTo(ox + s * 0.80f, oy + s * 0.72f);
                canvas.drawPath(path, p);
                break;
            }
            case VIDEO: {
                canvas.drawRoundRect(new RectF(ox + s * 0.14f, oy + s * 0.24f,
                        ox + s * 0.86f, oy + s * 0.76f), s * 0.10f, s * 0.10f, p);
                Path path = new Path();
                path.moveTo(ox + s * 0.42f, oy + s * 0.37f);
                path.lineTo(ox + s * 0.42f, oy + s * 0.63f);
                path.lineTo(ox + s * 0.65f, oy + s * 0.50f);
                path.close();
                canvas.drawPath(path, fill);
                break;
            }
            case AUDIO: {
                canvas.drawLine(ox + s * 0.58f, oy + s * 0.26f,
                        ox + s * 0.58f, oy + s * 0.66f, p);
                canvas.drawLine(ox + s * 0.58f, oy + s * 0.26f,
                        ox + s * 0.78f, oy + s * 0.34f, p);
                canvas.drawLine(ox + s * 0.78f, oy + s * 0.34f,
                        ox + s * 0.78f, oy + s * 0.58f, p);
                canvas.drawCircle(ox + s * 0.46f, oy + s * 0.70f, s * 0.11f, fill);
                canvas.drawCircle(ox + s * 0.66f, oy + s * 0.62f, s * 0.11f, fill);
                break;
            }
            case DOCUMENT: {
                Path path = new Path();
                path.moveTo(ox + s * 0.26f, oy + s * 0.16f);
                path.lineTo(ox + s * 0.58f, oy + s * 0.16f);
                path.lineTo(ox + s * 0.76f, oy + s * 0.34f);
                path.lineTo(ox + s * 0.76f, oy + s * 0.84f);
                path.lineTo(ox + s * 0.26f, oy + s * 0.84f);
                path.close();
                canvas.drawPath(path, p);
                canvas.drawLine(ox + s * 0.36f, oy + s * 0.50f,
                        ox + s * 0.66f, oy + s * 0.50f, p);
                canvas.drawLine(ox + s * 0.36f, oy + s * 0.64f,
                        ox + s * 0.66f, oy + s * 0.64f, p);
                break;
            }
            case DOWNLOAD: {
                canvas.drawLine(ox + s * 0.50f, oy + s * 0.18f,
                        ox + s * 0.50f, oy + s * 0.62f, p);
                canvas.drawLine(ox + s * 0.32f, oy + s * 0.46f,
                        ox + s * 0.50f, oy + s * 0.64f, p);
                canvas.drawLine(ox + s * 0.68f, oy + s * 0.46f,
                        ox + s * 0.50f, oy + s * 0.64f, p);
                Path tray = new Path();
                tray.moveTo(ox + s * 0.18f, oy + s * 0.64f);
                tray.lineTo(ox + s * 0.18f, oy + s * 0.80f);
                tray.lineTo(ox + s * 0.82f, oy + s * 0.80f);
                tray.lineTo(ox + s * 0.82f, oy + s * 0.64f);
                canvas.drawPath(tray, p);
                break;
            }
            case APK: {
                canvas.drawRoundRect(new RectF(ox + s * 0.16f, oy + s * 0.26f,
                        ox + s * 0.84f, oy + s * 0.76f), s * 0.10f, s * 0.10f, p);
                p.setStyle(Paint.Style.FILL);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(s * 0.19f);
                p.setFakeBoldText(true);
                Paint.FontMetrics fm = p.getFontMetrics();
                float baseline = oy + s * 0.51f - (fm.ascent + fm.descent) / 2f;
                canvas.drawText("APK", ox + s * 0.50f, baseline, p);
                break;
            }
            case ARCHIVE: {
                canvas.drawRoundRect(new RectF(ox + s * 0.18f, oy + s * 0.24f,
                        ox + s * 0.82f, oy + s * 0.78f), s * 0.06f, s * 0.06f, p);
                float dash = s * 0.07f;
                for (float y = oy + s * 0.30f; y < oy + s * 0.66f; y += dash * 2f) {
                    canvas.drawLine(ox + s * 0.50f, y,
                            ox + s * 0.50f, Math.min(oy + s * 0.70f, y + dash), p);
                }
                break;
            }
            case ALL_FILES: {
                float r = s * 0.05f;
                canvas.drawRoundRect(new RectF(ox + s * 0.18f, oy + s * 0.18f,
                        ox + s * 0.44f, oy + s * 0.44f), r, r, fill);
                canvas.drawRoundRect(new RectF(ox + s * 0.56f, oy + s * 0.18f,
                        ox + s * 0.82f, oy + s * 0.44f), r, r, fill);
                canvas.drawRoundRect(new RectF(ox + s * 0.18f, oy + s * 0.56f,
                        ox + s * 0.44f, oy + s * 0.82f), r, r, fill);
                canvas.drawRoundRect(new RectF(ox + s * 0.56f, oy + s * 0.56f,
                        ox + s * 0.82f, oy + s * 0.82f), r, r, fill);
                break;
            }
            case PLAY: {
                android.graphics.Path play = new android.graphics.Path();
                play.moveTo(ox + s * 0.38f, oy + s * 0.32f);
                play.lineTo(ox + s * 0.38f, oy + s * 0.68f);
                play.lineTo(ox + s * 0.66f, oy + s * 0.50f);
                play.close();
                canvas.drawPath(play, fill);
                canvas.drawPath(play, p);
                break;
            }
            case PAUSE: {
                float barW = s * 0.10f;
                float radius = barW / 2f;
                canvas.drawRoundRect(new RectF(ox + s * 0.36f, oy + s * 0.30f,
                        ox + s * 0.36f + barW, oy + s * 0.70f), radius, radius, fill);
                canvas.drawRoundRect(new RectF(ox + s * 0.54f, oy + s * 0.30f,
                        ox + s * 0.54f + barW, oy + s * 0.70f), radius, radius, fill);
                break;
            }
            case STOP: {
                canvas.drawRoundRect(new RectF(ox + s * 0.38f, oy + s * 0.30f,
                        ox + s * 0.62f, oy + s * 0.70f), s * 0.05f, s * 0.05f, fill);
                break;
            }
            case REWIND: {
                canvas.drawPath(new android.graphics.Path() {{
                    moveTo(ox + s * 0.64f, oy + s * 0.30f);
                    lineTo(ox + s * 0.34f, oy + s * 0.50f);
                    lineTo(ox + s * 0.64f, oy + s * 0.70f);
                    close();
                }}, fill);
                canvas.drawRect(ox + s * 0.64f, oy + s * 0.30f, ox + s * 0.77f, oy + s * 0.70f, fill);
                break;
            }
            case FORWARD: {
                canvas.drawPath(new android.graphics.Path() {{
                    moveTo(ox + s * 0.36f, oy + s * 0.30f);
                    lineTo(ox + s * 0.66f, oy + s * 0.50f);
                    lineTo(ox + s * 0.36f, oy + s * 0.70f);
                    close();
                }}, fill);
                canvas.drawRect(ox + s * 0.23f, oy + s * 0.30f, ox + s * 0.36f, oy + s * 0.70f, fill);
                break;
            }
            case CLOSE: {
                float t = s * 0.10f;
                canvas.drawLine(ox + s * 0.30f, oy + s * 0.30f,
                        ox + s * 0.70f, oy + s * 0.70f, p);
                canvas.drawLine(ox + s * 0.70f, oy + s * 0.30f,
                        ox + s * 0.30f, oy + s * 0.70f, p);
                break;
            }
            case PENCIL: {
                android.graphics.Path body = new android.graphics.Path();
                body.moveTo(ox + s * 0.30f, oy + s * 0.64f);
                body.lineTo(ox + s * 0.60f, oy + s * 0.34f);
                body.lineTo(ox + s * 0.72f, oy + s * 0.46f);
                body.lineTo(ox + s * 0.42f, oy + s * 0.76f);
                body.close();
                canvas.drawPath(body, fill);
                android.graphics.Path tip = new android.graphics.Path();
                tip.moveTo(ox + s * 0.26f, oy + s * 0.68f);
                tip.lineTo(ox + s * 0.22f, oy + s * 0.86f);
                tip.lineTo(ox + s * 0.40f, oy + s * 0.82f);
                tip.close();
                canvas.drawPath(tip, fill);
                break;
            }
            default:
                break;
        }
    }
}
