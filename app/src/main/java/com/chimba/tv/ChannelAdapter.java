package com.chimba.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
        holder.initials.setText(initials(channel.name));
        holder.logoPanel.setBackground(logoBackground(channel.name));
        holder.title.setText(channel.name);
        holder.subtitle.setText(channel.group);

        boolean isFavorite = favorites != null && favorites.contains(channel.url);
        holder.favorite.setText(isFavorite ? "★" : "☆");
        holder.favorite.setTextColor(isFavorite
                ? Color.rgb(255, 211, 92) : Color.rgb(160, 181, 205));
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
        card.setBackgroundResource(R.drawable.row_selector);
        card.setFocusable(true);
        card.setFocusableInTouchMode(false);
        card.setClickable(true);
        card.setMinimumHeight(dp(tvMode ? 98 : (wideLayout ? 104 : 108)));
        card.setOnClickListener(v -> openChannel(holder.channel));
        card.setOnKeyListener((view, keyCode, event) -> handleRemoteKey(holder, keyCode, event));
        holder.card = card;

        FrameLayout logoPanel = new FrameLayout(context);
        logoPanel.setBackground(logoBackground("CHIMBA"));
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
        favorite.setBackgroundResource(R.drawable.chip_selector);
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

    private GradientDrawable logoBackground(String value) {
        int hash = value == null ? 0 : value.toLowerCase(Locale.ROOT).hashCode();
        int[][] palette = {
                {14, 83, 111}, {37, 69, 132}, {89, 49, 126}, {111, 56, 74},
                {22, 103, 88}, {93, 78, 37}, {35, 82, 104}, {69, 55, 117}
        };
        int[] c = palette[(hash & 0x7fffffff) % palette.length];
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(Math.min(255, c[0] + 26), Math.min(255, c[1] + 26),
                        Math.min(255, c[2] + 26)), Color.rgb(c[0], c[1], c[2])});
        bg.setCornerRadius(dp(12));
        return bg;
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
