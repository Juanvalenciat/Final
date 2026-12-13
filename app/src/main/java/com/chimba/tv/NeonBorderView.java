package com.chimba.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A restrained animated cyan-blue-violet neon line that travels around the sidebar. */
public class NeonBorderView extends View {
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix shaderMatrix = new Matrix();
    private SweepGradient sweepGradient;
    private ValueAnimator animator;
    private float rotation;
    private final float density;

    public NeonBorderView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        // Software rendering enables a soft coloured halo around the animated stroke.
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeWidth(dp(2.8f));
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(dp(1.5f));
        edgePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    private float dp(float value) { return value * density; }

    private void ensureGradient(float cx, float cy) {
        if (sweepGradient == null) {
            sweepGradient = new SweepGradient(cx, cy,
                    new int[]{
                            Color.rgb(0, 235, 255),
                            Color.rgb(37, 108, 255),
                            Color.rgb(174, 55, 255),
                            Color.rgb(255, 48, 225),
                            Color.rgb(0, 235, 255)
                    },
                    new float[]{0f, 0.25f, 0.52f, 0.76f, 1f});
        }
        shaderMatrix.setRotate(rotation, cx, cy);
        sweepGradient.setLocalMatrix(shaderMatrix);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float inset = dp(9f);
        RectF bounds = new RectF(inset, inset, getWidth() - inset, getHeight() - inset);
        if (bounds.width() <= 0 || bounds.height() <= 0) return;
        float radius = dp(20f);
        ensureGradient(bounds.centerX(), bounds.centerY());

        glowPaint.setShader(sweepGradient);
        glowPaint.setShadowLayer(dp(8f), 0f, 0f, Color.argb(210, 0, 190, 255));
        canvas.drawRoundRect(bounds, radius, radius, glowPaint);
        glowPaint.clearShadowLayer();
        glowPaint.setStrokeWidth(dp(1.5f));
        glowPaint.setShadowLayer(dp(4f), 0f, 0f, Color.argb(160, 184, 54, 255));
        canvas.drawRoundRect(bounds, radius, radius, glowPaint);
        glowPaint.clearShadowLayer();

        edgePaint.setShader(sweepGradient);
        edgePaint.setStrokeWidth(dp(1.25f));
        canvas.drawRoundRect(bounds, radius, radius, edgePaint);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 360f);
            animator.setDuration(6200L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(value -> {
                rotation = (Float) value.getAnimatedValue();
                invalidate();
            });
        }
        if (!animator.isStarted()) animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }
}
