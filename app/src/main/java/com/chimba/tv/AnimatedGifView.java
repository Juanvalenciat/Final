package com.chimba.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Movie;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import java.io.InputStream;

/**
 * Lightweight animated GIF view for the CHIMBA TV hero banner.
 * Uses android.graphics.Movie to keep compatibility with older Fire TV / ONN Android versions.
 * The complete source image is fitted inside the view (never center-cropped), keeping the hat visible.
 */
@SuppressWarnings("deprecation")
public class AnimatedGifView extends View {
    private final Movie movie;
    private final Bitmap fallbackBitmap;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private long animationStartTime;

    public AnimatedGifView(Context context, int gifResource, int fallbackDrawable) {
        super(context);
        movie = decodeMovie(context, gifResource);
        fallbackBitmap = movie == null
                ? BitmapFactory.decodeResource(getResources(), fallbackDrawable) : null;
        initialize();
    }

    public AnimatedGifView(Context context, AttributeSet attrs) {
        super(context, attrs);
        movie = null;
        fallbackBitmap = null;
        initialize();
    }

    private void initialize() {
        setWillNotDraw(false);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setBackgroundColor(Color.rgb(5, 9, 17));
        setFocusable(false);
        setFocusableInTouchMode(false);
    }

    private static Movie decodeMovie(Context context, int resourceId) {
        try (InputStream input = context.getResources().openRawResource(resourceId)) {
            return Movie.decodeStream(input);
        } catch (Exception ignored) {
            return null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.rgb(5, 9, 17));

        if (movie != null && movie.width() > 0 && movie.height() > 0
                && getWidth() > 0 && getHeight() > 0) {
            int duration = Math.max(1, movie.duration());
            long now = SystemClock.uptimeMillis();
            if (animationStartTime == 0L) animationStartTime = now;
            int relativeTime = (int) ((now - animationStartTime) % duration);
            movie.setTime(relativeTime);

            float scale = Math.min(getWidth() / (float) movie.width(),
                    getHeight() / (float) movie.height());
            float drawWidth = movie.width() * scale;
            float drawHeight = movie.height() * scale;
            float left = (getWidth() - drawWidth) / 2f;
            float top = (getHeight() - drawHeight) / 2f;

            canvas.save();
            canvas.translate(left, top);
            canvas.scale(scale, scale);
            movie.draw(canvas, 0f, 0f);
            canvas.restore();

            // The source GIF advances at roughly 150 ms per frame. Redrawing every
            // 50 ms repeats the same frame and wastes CPU on Fire Stick/ONN.
            // 100 ms keeps motion visually fluid while avoiding redundant paints.
            if (isShown()) postInvalidateDelayed(100L);
            return;
        }

        // Static fallback if a particular Android build cannot decode the GIF.
        if (fallbackBitmap != null && getWidth() > 0 && getHeight() > 0) {
            float scale = Math.min(getWidth() / (float) fallbackBitmap.getWidth(),
                    getHeight() / (float) fallbackBitmap.getHeight());
            float width = fallbackBitmap.getWidth() * scale;
            float height = fallbackBitmap.getHeight() * scale;
            RectF destination = new RectF((getWidth() - width) / 2f,
                    (getHeight() - height) / 2f,
                    (getWidth() + width) / 2f,
                    (getHeight() + height) / 2f);
            canvas.drawBitmap(fallbackBitmap, null, destination, paint);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animationStartTime = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        animationStartTime = 0L;
        super.onDetachedFromWindow();
    }
}
