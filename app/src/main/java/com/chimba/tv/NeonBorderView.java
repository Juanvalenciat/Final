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

/** Hardware-friendly animated cyan-blue-violet neon trim for the sidebar. */
public class NeonBorderView extends View {
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix shaderMatrix = new Matrix();
    private SweepGradient sweepGradient;
    private ValueAnimator animator;
    private float rotation;
    private final float density;
    private long lastFrameNanos;

    public NeonBorderView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        // Keep the view on the normal hardware-accelerated canvas. A software
        // layer plus blurred shadow was too expensive on Fire TV/ONN hardware.
        setLayerType(View.LAYER_TYPE_NONE, null);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        edgePaint.setStyle(Paint.Style.STROKE);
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

        // Simulate the neon halo with three inexpensive GPU strokes rather
        // than expensive per-frame Paint.setShadowLayer() software blurs.
        glowPaint.setShader(sweepGradient);
        glowPaint.setStrokeWidth(dp(7f));
        glowPaint.setAlpha(28);
        canvas.drawRoundRect(bounds, radius, radius, glowPaint);
        glowPaint.setStrokeWidth(dp(4f));
        glowPaint.setAlpha(78);
        canvas.drawRoundRect(bounds, radius, radius, glowPaint);
        glowPaint.setStrokeWidth(dp(2.4f));
        glowPaint.setAlpha(175);
        canvas.drawRoundRect(bounds, radius, radius, glowPaint);
        glowPaint.setShader(null);

        edgePaint.setShader(sweepGradient);
        edgePaint.setStrokeWidth(dp(1.35f));
        edgePaint.setAlpha(255);
        canvas.drawRoundRect(bounds, radius, radius, edgePaint);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 360f);
            animator.setDuration(7600L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(value -> {
                long now = System.nanoTime();
                // Limit redraws to ~30 fps. The animation remains smooth while
                // reducing GPU work on entry-level streaming devices.
                if (now - lastFrameNanos >= 33_000_000L) {
                    rotation = (Float) value.getAnimatedValue();
                    lastFrameNanos = now;
                    invalidate();
                }
            });
        }
        lastFrameNanos = 0L;
        if (!animator.isStarted()) animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        lastFrameNanos = 0L;
        super.onDetachedFromWindow();
    }
}
