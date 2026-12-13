package com.chimba.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.LruCache;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** TV-friendly channel cards with asynchronous logo loading and D-pad-safe focus. */
public class ChannelAdapter extends BaseAdapter {
    public interface ChannelClickListener { void onChannelSelected(Channel channel); }
    public interface FavoriteListener { void onFavoriteChanged(Channel channel); }

    private static final ExecutorService LOGO_EXECUTOR = Executors.newFixedThreadPool(3);
    private static final Set<String> LOGOS_IN_FLIGHT = Collections.synchronizedSet(new HashSet<>());
    private static final LruCache<String, Bitmap> LOGO_CACHE = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value == null ? 0 : value.getByteCount();
        }
    };

    private final Context context;
    private final boolean tvMode;
    private final boolean wideLayout;
    private final ChannelClickListener channelClickListener;
    private final FavoriteListener favoriteListener;
    private final List<Channel> items = new ArrayList<>();
    private Set<String> favorites;

    // One adapter-level long-press state survives GridView row recycling/rebinding.
    private static final long FAVORITE_LONG_PRESS_MS = 650L;
    private final Handler remoteKeyHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingFavoriteLongPress;
    private boolean remoteCenterKeyDown;
    private boolean remoteLongPressHandled;
    private Channel remotePressedChannel;

    private static class Holder {
        LinearLayout card;
        FrameLayout logoPanel;
        ImageView logoImage;
        TextView initials;
        TextView title;
        TextView subtitle;
        TextView favorite;
        Channel channel;
        int accentColor;
    }

    public ChannelAdapter(Context context, boolean tvMode, boolean wideLayout, Set<String> favorites,
                          ChannelClickListener channelClickListener, FavoriteListener favoriteListener) {
        this.context = context;
        this.tvMode = tvMode;
        this.wideLayout = wideLayout;
        this.favorites = favorites;
        this.channelClickListener = channelClickListener;
        this.favoriteListener = favoriteListener;
    }

    public void setItems(List<Channel> channels, Set<String> favoriteSet) {
        items.clear();
        items.addAll(channels);
        favorites = favoriteSet;
        notifyDataSetChanged();
    }

    @Override public int getCount() { return items.size(); }
    @Override public Channel getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder holder;
        if (convertView == null) {
            holder = createHolder();
            convertView = holder.card;
            convertView.setTag(holder);
        } else {
            holder = (Holder) convertView.getTag();
        }

        Channel channel = getItem(position);
        holder.channel = channel;
        holder.accentColor = neonAccent(channel.name);
        holder.card.setBackground(neonCardBackground(holder.accentColor));
        holder.logoPanel.setBackground(logoPanelBackground(holder.accentColor));
        holder.initials.setShadowLayer(dp(7), 0f, 0f, holder.accentColor);
        holder.title.setShadowLayer(dp(2), 0f, 0f, colorWithAlpha(holder.accentColor, 75));
        holder.favorite.setBackground(favoriteBadgeBackground(holder.accentColor));
        holder.initials.setText(initials(channel.name));
        holder.title.setText(channel.name);
        holder.subtitle.setText(channel.group);

        boolean isFavorite = favorites != null && favorites.contains(channel.url);
        holder.favorite.setText(isFavorite ? "★" : "☆");
        holder.favorite.setTextColor(isFavorite
                ? Color.rgb(255, 218, 105) : Color.rgb(236, 245, 255));
        holder.favorite.setContentDescription(isFavorite ? "Quitar de favoritos" : "Agregar a favoritos");
        holder.card.setContentDescription("Reproducir " + channel.name);
        bindLogo(holder, channel.logo);
        return convertView;
    }

    private Holder createHolder() {
        Holder holder = new Holder();
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        int padding = dp(tvMode ? 4 : (wideLayout ? 5 : 6));
        card.setPadding(padding, padding, padding, padding);
        card.setBackground(neonCardBackground(neonAccent("CHIMBA")));
        card.setFocusable(true);
        card.setFocusableInTouchMode(false);
        card.setClickable(true);
        card.setMinimumHeight(dp(tvMode ? 98 : (wideLayout ? 104 : 108)));
        card.setOnClickListener(v -> openChannel(holder.channel));
        card.setOnKeyListener((view, keyCode, event) -> handleRemoteKey(holder, keyCode, event));
        holder.card = card;

        FrameLayout logoPanel = new FrameLayout(context);
        logoPanel.setBackground(logoPanelBackground(neonAccent("CHIMBA")));
        int logoHeight = tvMode ? 52 : (wideLayout ? 58 : 58);
        LinearLayout.LayoutParams logoPanelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(logoHeight));
        card.addView(logoPanel, logoPanelParams);
        holder.logoPanel = logoPanel;

        ImageView logoImage = new ImageView(context);
        logoImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logoImage.setPadding(dp(3), dp(3), dp(3), dp(3));
        logoImage.setVisibility(View.GONE);
        logoImage.setFocusable(false);
        logoPanel.addView(logoImage, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        holder.logoImage = logoImage;

        TextView initials = new TextView(context);
        initials.setTextColor(Color.WHITE);
        initials.setTextSize(tvMode ? 19 : 20);
        initials.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        initials.setGravity(Gravity.CENTER);
        initials.setFocusable(false);
        logoPanel.addView(initials, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        holder.initials = initials;

        TextView favorite = new TextView(context);
        favorite.setTextSize(tvMode ? 14 : 15);
        favorite.setGravity(Gravity.CENTER);
        favorite.setBackground(favoriteBadgeBackground(neonAccent("CHIMBA")));
        favorite.setFocusable(false); // D-pad focus stays on the whole channel card.
        favorite.setFocusableInTouchMode(false);
        favorite.setClickable(true);  // Still works with touch on phones/tablets.
        favorite.setOnClickListener(v -> {
            if (favoriteListener != null && holder.channel != null) {
                favoriteListener.onFavoriteChanged(holder.channel);
            }
        });
        FrameLayout.LayoutParams favoriteParams = new FrameLayout.LayoutParams(dp(tvMode ? 25 : 28), dp(tvMode ? 23 : 26),
                Gravity.RIGHT | Gravity.TOP);
        favoriteParams.setMargins(0, dp(4), dp(4), 0);
        logoPanel.addView(favorite, favoriteParams);
        holder.favorite = favorite;

        TextView title = new TextView(context);
        title.setTextColor(Color.WHITE);
        title.setTextSize(tvMode ? 11 : (wideLayout ? 11 : 12));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = dp(tvMode ? 4 : 5);
        card.addView(title, titleParams);
        holder.title = title;

        TextView subtitle = new TextView(context);
        subtitle.setTextColor(Color.rgb(145, 169, 194));
        subtitle.setTextSize(tvMode ? 8 : 9);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setMaxLines(1);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleParams.topMargin = dp(1);
        card.addView(subtitle, subtitleParams);
        holder.subtitle = subtitle;
        return holder;
    }

    private boolean handleRemoteKey(Holder holder, int keyCode, KeyEvent event) {
        if (event == null) return false;

        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (event.getAction() == KeyEvent.ACTION_UP && event.getRepeatCount() == 0) {
                toggleFavorite(holder.channel);
            }
            return true;
        }

        boolean selectKey = keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (!selectKey) return false;

        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            // Only the initial DOWN starts a new press. Repeated DOWN events are consumed
            // but never toggle the favorite again.
            if (event.getRepeatCount() == 0) {
                cancelPendingFavoriteLongPress();
                remoteCenterKeyDown = true;
                remoteLongPressHandled = false;
                remotePressedChannel = holder.channel;

                pendingFavoriteLongPress = () -> {
                    if (remoteCenterKeyDown && !remoteLongPressHandled
                            && remotePressedChannel != null) {
                        // Set the guard BEFORE notifying MainActivity: it refreshes the GridView.
                        remoteLongPressHandled = true;
                        toggleFavorite(remotePressedChannel);
                    }
                };
                remoteKeyHandler.postDelayed(pendingFavoriteLongPress, FAVORITE_LONG_PRESS_MS);
            }
            return true;
        }

        if (event.getAction() == KeyEvent.ACTION_UP) {
            cancelPendingFavoriteLongPress();

            if (remoteCenterKeyDown) {
                boolean wasLongPress = remoteLongPressHandled;
                Channel pressedChannel = remotePressedChannel != null
                        ? remotePressedChannel : holder.channel;

                // Clear the state before opening/toggling to make rapid subsequent presses safe.
                remoteCenterKeyDown = false;
                remoteLongPressHandled = false;
                remotePressedChannel = null;

                if (!wasLongPress) openChannel(pressedChannel);
            }
            return true;
        }

        return true;
    }

    private void cancelPendingFavoriteLongPress() {
        if (pendingFavoriteLongPress != null) {
            remoteKeyHandler.removeCallbacks(pendingFavoriteLongPress);
            pendingFavoriteLongPress = null;
        }
    }

    private void toggleFavorite(Channel channel) {
        if (favoriteListener != null && channel != null) {
            favoriteListener.onFavoriteChanged(channel);
        }
    }

    private void bindLogo(Holder holder, String logoUrl) {
        holder.logoImage.setTag(logoUrl);
        holder.logoImage.setImageDrawable(null);
        holder.logoImage.setVisibility(View.GONE);
        holder.initials.setVisibility(View.VISIBLE);

        if (logoUrl == null || !(logoUrl.startsWith("http://") || logoUrl.startsWith("https://"))) {
            return;
        }

        Bitmap cached = LOGO_CACHE.get(logoUrl);
        if (cached != null) {
            holder.logoImage.setImageBitmap(cached);
            holder.logoImage.setVisibility(View.VISIBLE);
            holder.initials.setVisibility(View.GONE);
            return;
        }

        if (!LOGOS_IN_FLIGHT.add(logoUrl)) return;
        LOGO_EXECUTOR.execute(() -> {
            Bitmap downloaded = downloadLogo(logoUrl);
            LOGOS_IN_FLIGHT.remove(logoUrl);
            if (downloaded == null) return;
            LOGO_CACHE.put(logoUrl, downloaded);
            holder.logoImage.post(() -> {
                if (logoUrl.equals(holder.logoImage.getTag())) {
                    holder.logoImage.setImageBitmap(downloaded);
                    holder.logoImage.setVisibility(View.VISIBLE);
                    holder.initials.setVisibility(View.GONE);
                }
            });
        });
    }

    private Bitmap downloadLogo(String logoUrl) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(logoUrl).openConnection();
            connection.setConnectTimeout(3500);
            connection.setReadTimeout(4500);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) CHIMBA-TV");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) return null;
            try (InputStream input = connection.getInputStream()) {
                Bitmap bitmap = BitmapFactory.decodeStream(input);
                if (bitmap == null) return null;
                int maxDimension = Math.max(bitmap.getWidth(), bitmap.getHeight());
                if (maxDimension > 480) {
                    float scale = 480f / maxDimension;
                    Bitmap resized = Bitmap.createScaledBitmap(bitmap,
                            Math.max(1, Math.round(bitmap.getWidth() * scale)),
                            Math.max(1, Math.round(bitmap.getHeight() * scale)), true);
                    if (resized != bitmap) bitmap.recycle();
                    bitmap = resized;
                }
                return bitmap;
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void openChannel(Channel channel) {
        if (channelClickListener != null && channel != null) {
            channelClickListener.onChannelSelected(channel);
        }
    }

    private int neonAccent(String value) {
        int[][] palette = {
                {35, 222, 255},   // electric cyan
                {177, 76, 255},   // violet
                {58, 137, 255},   // royal blue
                {244, 67, 220},   // magenta
                {31, 226, 194}    // aqua
        };
        int hash = value == null ? 0 : value.toLowerCase(Locale.ROOT).hashCode();
        int[] rgb = palette[(hash & 0x7fffffff) % palette.length];
        return Color.rgb(rgb[0], rgb[1], rgb[2]);
    }

    private int colorWithAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha)) & 0xFF) << 24);
    }

    private int mixColor(int base, int accent, float amount) {
        float inverse = 1f - amount;
        return Color.rgb(
                Math.round(Color.red(base) * inverse + Color.red(accent) * amount),
                Math.round(Color.green(base) * inverse + Color.green(accent) * amount),
                Math.round(Color.blue(base) * inverse + Color.blue(accent) * amount));
    }

    /**
     * Each channel gets a subtle neon edge. Focus/press states brighten the same accent
     * instead of changing card size, so the six-column TV grid remains compact.
     */
    private StateListDrawable neonCardBackground(int accent) {
        StateListDrawable selector = new StateListDrawable();
        selector.addState(new int[]{android.R.attr.state_focused},
                layeredNeonCard(accent, true));
        selector.addState(new int[]{android.R.attr.state_pressed},
                layeredNeonCard(accent, true));
        selector.addState(new int[]{android.R.attr.state_selected},
                layeredNeonCard(accent, true));
        selector.addState(new int[]{}, layeredNeonCard(accent, false));
        selector.setEnterFadeDuration(90);
        selector.setExitFadeDuration(90);
        return selector;
    }

    private LayerDrawable layeredNeonCard(int accent, boolean emphasized) {
        GradientDrawable outer = new GradientDrawable();
        outer.setColor(Color.rgb(5, 11, 22));
        outer.setCornerRadius(dp(14));
        outer.setStroke(dp(emphasized ? 4 : 3),
                colorWithAlpha(accent, emphasized ? 205 : 72));

        int top = emphasized ? mixColor(Color.rgb(10, 19, 35), accent, 0.18f)
                : Color.rgb(10, 18, 32);
        GradientDrawable inner = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{top, Color.rgb(5, 10, 20)});
        inner.setCornerRadius(dp(12));
        inner.setStroke(dp(emphasized ? 2 : 1),
                colorWithAlpha(accent, emphasized ? 255 : 205));

        LayerDrawable layers = new LayerDrawable(new Drawable[]{outer, inner});
        int inset = dp(emphasized ? 4 : 3);
        layers.setLayerInset(1, inset, inset, inset, inset);
        return layers;
    }

    private GradientDrawable logoPanelBackground(int accent) {
        GradientDrawable panel = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{
                        mixColor(Color.rgb(13, 24, 42), accent, 0.13f),
                        Color.rgb(6, 13, 25)
                });
        panel.setCornerRadius(dp(10));
        panel.setStroke(dp(1), colorWithAlpha(accent, 90));
        return panel;
    }

    private GradientDrawable favoriteBadgeBackground(int accent) {
        GradientDrawable badge = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(13, 24, 42), Color.rgb(5, 11, 22)});
        badge.setCornerRadius(dp(20));
        badge.setStroke(dp(1), colorWithAlpha(accent, 210));
        return badge;
    }

    private String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "TV";
        String clean = name.trim();
        String[] parts = clean.split("\\s+");
        if (parts.length > 1) {
            return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.ROOT);
        }
        return clean.substring(0, Math.min(2, clean.length())).toUpperCase(Locale.ROOT);
    }

    private int dp(float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
