package com.chimba.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Small Colombian tricolour ribbon that decorates the bottom of the sidebar. */
public class ColombiaWaveView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    public ColombiaWaveView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setFocusable(false);
    }

    private float dp(float value) { return value * density; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        drawStripe(canvas, w, h, Color.rgb(255, 207, 0), 0f);
        drawStripe(canvas, w, h, Color.rgb(0, 91, 187), dp(5.5f));
        drawStripe(canvas, w, h, Color.rgb(220, 20, 60), dp(11f));
    }

    private void drawStripe(Canvas canvas, float w, float h, int color, float offset) {
        Path path = new Path();
        float base = h * 0.45f + offset;
        path.moveTo(0, base + h * 0.12f);
        path.cubicTo(w * 0.22f, base - h * 0.40f,
                w * 0.42f, base + h * 0.58f,
                w * 0.66f, base + h * 0.05f);
        path.cubicTo(w * 0.80f, base - h * 0.22f,
                w * 0.90f, base - h * 0.20f,
                w, base - h * 0.36f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(5.2f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        paint.setShadowLayer(dp(3.5f), 0f, 0f, color);
        canvas.drawPath(path, paint);
        paint.clearShadowLayer();
    }
}
