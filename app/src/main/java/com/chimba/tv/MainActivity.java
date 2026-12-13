package com.chimba.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.view.KeyEvent;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewParent;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.view.WindowCompat;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * CHIMBA TV Premium. Responsive Android interface for phones, Android TV and TV sticks.
 * Supports user-managed M3U/M3U8 sources with persistent ordering and activation.
 */
public class MainActivity extends Activity {
    private static final String DEFAULT_PLAYLIST_NAME = "IPTV-org";
    private static final String DEFAULT_PLAYLIST_URL = "https://iptv-org.github.io/iptv/index.m3u";
    private static final String SECONDARY_PLAYLIST_NAME = "Lista M3U adicional";
    private static final String SECONDARY_PLAYLIST_URL = "http://190.60.32.178:8178/playlist.m3u";
    private static final String PREFS_NAME = "chimba_tv_settings";
    private static final String PREF_FAVORITES = "favorite_channel_urls";
    private static final String PREF_PLAYLISTS = "playlist_sources_json";
    private static final String PREF_SECONDARY_PLAYLIST_SEEDED = "secondary_playlist_seeded_240";

    private static final String SECTION_HOME = "Inicio";
    private static final String SECTION_LIVE = "TV en vivo";
    private static final String SECTION_SPORTS = "Deportes";
    private static final String SECTION_MOVIES = "Películas";
    private static final String SECTION_SERIES = "Series";
    private static final String SECTION_KIDS = "Infantil";
    private static final String SECTION_FAVORITES = "Favoritos";
    private static final String SECTION_MUSIC = "Música";

    private final String[] sections = {
            SECTION_HOME, SECTION_LIVE, SECTION_MOVIES, SECTION_SERIES,
            SECTION_SPORTS, SECTION_FAVORITES, SECTION_KIDS, SECTION_MUSIC
    };
    private final String[] sectionIcons = {"⌂", "▣", "▤", "▥", "⚽", "☆", "✦", "♫"};
    // Additional folders are discovered from each loaded M3U group-title / EXTGRP value.
    private final List<String> dynamicGroups = new ArrayList<>();

    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final List<Channel> allChannels = new ArrayList<>();
    private final Set<String> favorites = new HashSet<>();
    private final List<PlaylistSource> playlistSources = new ArrayList<>();

    private static class PlaylistSource {
        String name;
        String url;
        boolean enabled;

        PlaylistSource(String name, String url, boolean enabled) {
            this.name = name;
            this.url = url;
            this.enabled = enabled;
        }

        PlaylistSource copy() {
            return new PlaylistSource(name, url, enabled);
        }
    }

    private LinearLayout root;
    private LinearLayout mainContent;
    private LinearLayout contentColumn;
    private LinearLayout navigationContainer;
    private View selectedNavigationItem;
    private GridView channelGrid;
    private FrameLayout contentFrame;
    private EditText searchInput;
    private TextView statusText;
    private TextView emptyText;
    private ProgressBar progressBar;
    private ChannelAdapter adapter;
    private View heroBanner;

    private boolean tvMode;
    private boolean wideLayout;
    private boolean sideLayout;
    private boolean loading;
    private boolean reloadRequested;
    private boolean heroCollapsed;
    private String selectedSection = SECTION_HOME;
    private String selectedDynamicGroup;
    private String searchQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, true);
        window.setStatusBarColor(Color.rgb(7, 12, 22));
        window.setNavigationBarColor(Color.rgb(5, 8, 15));

        int uiMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK;
        tvMode = uiMode == Configuration.UI_MODE_TYPE_TELEVISION
                || getResources().getConfiguration().smallestScreenWidthDp >= 600;
        wideLayout = tvMode || getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        Set<String> savedFavorites = prefs.getStringSet(PREF_FAVORITES, Collections.emptySet());
        favorites.addAll(savedFavorites);
        loadPlaylistSettings(prefs);

        buildInterface();
        loadPlaylists();
    }

    private void loadPlaylistSettings(SharedPreferences prefs) {
        String saved = prefs.getString(PREF_PLAYLISTS, null);
        if (saved == null) {
            playlistSources.add(new PlaylistSource(
                    DEFAULT_PLAYLIST_NAME, DEFAULT_PLAYLIST_URL, true));
        } else {
            try {
                JSONArray array = new JSONArray(saved);
                Set<String> seenUrls = new HashSet<>();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.optJSONObject(i);
                    if (item == null) continue;
                    String name = item.optString("name", "").trim();
                    String url = item.optString("url", "").trim();
                    boolean enabled = item.optBoolean("enabled", true);
                    if (name.isEmpty() || !isHttpPlaylistUrl(url)) continue;
                    if (seenUrls.add(url.toLowerCase(Locale.ROOT))) {
                        playlistSources.add(new PlaylistSource(name, url, enabled));
                    }
                }
            } catch (Exception ignored) {
                playlistSources.clear();
                playlistSources.add(new PlaylistSource(
                        DEFAULT_PLAYLIST_NAME, DEFAULT_PLAYLIST_URL, true));
            }
        }

        // One-time migration: add the user's second M3U source without disturbing saved order/settings.
        if (!prefs.getBoolean(PREF_SECONDARY_PLAYLIST_SEEDED, false)) {
            boolean defaultPresent = false;
            boolean secondaryPresent = false;
            for (PlaylistSource source : playlistSources) {
                if (DEFAULT_PLAYLIST_URL.equalsIgnoreCase(source.url)) defaultPresent = true;
                if (SECONDARY_PLAYLIST_URL.equalsIgnoreCase(source.url)) secondaryPresent = true;
            }
            if (!defaultPresent) {
                playlistSources.add(0, new PlaylistSource(
                        DEFAULT_PLAYLIST_NAME, DEFAULT_PLAYLIST_URL, true));
            }
            if (!secondaryPresent) {
                playlistSources.add(new PlaylistSource(
                        SECONDARY_PLAYLIST_NAME, SECONDARY_PLAYLIST_URL, true));
            }
            savePlaylistSettings();
            prefs.edit().putBoolean(PREF_SECONDARY_PLAYLIST_SEEDED, true).apply();
        }
    }

    private void savePlaylistSettings() {
        JSONArray array = new JSONArray();
        for (PlaylistSource source : playlistSources) {
            JSONObject item = new JSONObject();
            try {
                item.put("name", source.name);
                item.put("url", source.url);
                item.put("enabled", source.enabled);
                array.put(item);
            } catch (Exception ignored) { }
        }
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putString(PREF_PLAYLISTS, array.toString()).apply();
    }

    private boolean hasEnabledPlaylists() {
        for (PlaylistSource source : playlistSources) {
            if (source.enabled) return true;
        }
        return false;
    }

    private boolean isHttpPlaylistUrl(String value) {
        if (value == null || value.trim().isEmpty()) return false;
        try {
            URL parsed = new URL(value.trim());
            String protocol = parsed.getProtocol();
            return parsed.getHost() != null && !parsed.getHost().isEmpty()
                    && ("http".equalsIgnoreCase(protocol) || "https".equalsIgnoreCase(protocol));
        } catch (Exception ignored) {
            return false;
        }
    }

    private void buildInterface() {
        wideLayout = tvMode || getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        sideLayout = tvMode || getResources().getConfiguration().smallestScreenWidthDp >= 600;
        heroCollapsed = false;
        heroBanner = null;
        selectedNavigationItem = null;

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable appBackground = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(3, 8, 18), Color.rgb(7, 15, 29), Color.rgb(3, 7, 16)});
        root.setBackground(appBackground);
        setContentView(root);

        mainContent = new LinearLayout(this);
        mainContent.setOrientation(sideLayout ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        mainContent.setPadding(dp(sideLayout ? 10 : 14), dp(8),
                dp(sideLayout ? 10 : 14), dp(6));
        root.addView(mainContent, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        if (sideLayout) {
            buildSidebarLayout();
            if (SECTION_HOME.equals(selectedSection) && selectedDynamicGroup == null) addHeroBanner();
            addSectionHeading();
            addContentArea();
            if (selectedNavigationItem != null) {
                selectedNavigationItem.post(() -> selectedNavigationItem.requestFocus());
            }
        } else {
            contentColumn = mainContent;
            if (wideLayout) addWideToolbar();
            else addPhoneHeader();
            if (SECTION_HOME.equals(selectedSection) && selectedDynamicGroup == null) addHeroBanner();
            addSearchBar(mainContent);
            if (wideLayout) addWideNavigation();
            else addPhoneNavigation();
            addSectionHeading();
            addContentArea();
        }
    }

    /** TV/tablet layout: compact controls on the left and the channel grid on the right. */
    private void buildSidebarLayout() {
        LinearLayout sidebar = new LinearLayout(this);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setPadding(dp(tvMode ? 9 : 7), dp(8), dp(tvMode ? 9 : 7), dp(8));
        GradientDrawable sidebarBackground = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(10, 22, 38), Color.rgb(7, 14, 25)});
        sidebarBackground.setCornerRadius(dp(14));
        sidebarBackground.setStroke(dp(1), Color.argb(105, 41, 217, 242));
        sidebar.setBackground(sidebarBackground);
        mainContent.addView(sidebar, new LinearLayout.LayoutParams(
                dp(tvMode ? 206 : 166), LinearLayout.LayoutParams.MATCH_PARENT));

        addSidebarBrand(sidebar);
        addSearchBar(sidebar);

        TextView categoryLabel = text("CATEGORÍAS", tvMode ? 11 : 10,
                Color.rgb(119, 151, 183), true);
        categoryLabel.setPadding(dp(5), dp(9), 0, dp(5));
        sidebar.addView(categoryLabel);

        ScrollView navScroll = new ScrollView(this);
        navScroll.setFillViewport(false);
        navScroll.setVerticalScrollBarEnabled(false);
        navScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sidebar.addView(navScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        navigationContainer = new LinearLayout(this);
        navigationContainer.setOrientation(LinearLayout.VERTICAL);
        navScroll.addView(navigationContainer, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        for (int i = 0; i < sections.length; i++) {
            final String section = sections[i];
            TextView item = text(sectionIcons[i] + "   " + section,
                    tvMode ? 13 : 12, Color.WHITE, true);
            item.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            item.setPadding(dp(11), 0, dp(7), 0);
            item.setSingleLine(true);
            item.setEllipsize(android.text.TextUtils.TruncateAt.END);
            item.setBackgroundResource(R.drawable.chip_selector);
            item.setSelected(selectedDynamicGroup == null && section.equals(selectedSection));
            item.setFocusable(true);
            item.setFocusableInTouchMode(false);
            item.setClickable(true);
            item.setOnClickListener(v -> selectSection(section));
            item.setOnKeyListener((v, keyCode, event) -> {
                if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN
                        && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    focusChannelGrid();
                    return true;
                }
                return false;
            });
            LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 38 : 36));
            itemParams.bottomMargin = dp(4);
            navigationContainer.addView(item, itemParams);
            if (selectedDynamicGroup == null && section.equals(selectedSection)) selectedNavigationItem = item;
        }
        addDynamicGroupNavigationItems(true);

        TextView manage = actionButton("MIS LISTAS IPTV", "Administrar listas IPTV", this::showPlaylistManager);
        manage.setTextSize(tvMode ? 12 : 11);
        manage.setOnKeyListener((v, keyCode, event) -> {
            if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN
                    && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                focusChannelGrid();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams manageParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 42 : 38));
        manageParams.topMargin = dp(8);
        sidebar.addView(manage, manageParams);

        TextView refresh = actionButton("↻  ACTUALIZAR", "Actualizar listas IPTV", this::loadPlaylists);
        refresh.setTextSize(tvMode ? 11 : 10);
        refresh.setOnKeyListener((v, keyCode, event) -> {
            if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN
                    && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                focusChannelGrid();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams refreshParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 38 : 36));
        refreshParams.topMargin = dp(5);
        sidebar.addView(refresh, refreshParams);

        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(27, 52, 76));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                dp(1), LinearLayout.LayoutParams.MATCH_PARENT);
        dividerParams.leftMargin = dp(9);
        dividerParams.rightMargin = dp(9);
        mainContent.addView(divider, dividerParams);

        contentColumn = new LinearLayout(this);
        contentColumn.setOrientation(LinearLayout.VERTICAL);
        contentColumn.setPadding(dp(2), dp(2), dp(2), 0);
        mainContent.addView(contentColumn, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
    }

    private void addSidebarBrand(LinearLayout sidebar) {
        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        sidebar.addView(brandRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 52 : 46)));

        ImageView brand = new ImageView(this);
        brand.setImageResource(R.mipmap.ic_launcher);
        brand.setScaleType(ImageView.ScaleType.CENTER_CROP);
        brand.setFocusable(false);
        brandRow.addView(brand, new LinearLayout.LayoutParams(dp(tvMode ? 42 : 36),
                dp(tvMode ? 42 : 36)));

        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        titleColumn.setGravity(Gravity.CENTER_VERTICAL);
        titleColumn.setPadding(dp(7), 0, 0, 0);
        TextView brandTitle = text("CHIMBA TV", tvMode ? 17 : 15, Color.WHITE, true);
        brandTitle.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD_ITALIC));
        brandTitle.setLetterSpacing(0.035f);
        brandTitle.setShadowLayer(dp(8), 0f, 0f, Color.rgb(25, 190, 255));
        titleColumn.addView(brandTitle);
        TextView brandSubtitle = text("EL STREAMING DE COLOMBIA", tvMode ? 7 : 6,
                Color.rgb(55, 224, 245), true);
        brandSubtitle.setShadowLayer(dp(4), 0f, 0f, Color.argb(150, 35, 190, 255));
        titleColumn.addView(brandSubtitle);
        brandRow.addView(titleColumn, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));
    }

    private void addPhoneHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        mainContent.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        ImageView brand = new ImageView(this);
        brand.setImageResource(R.mipmap.ic_launcher);
        brand.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        header.addView(brand, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        titleColumn.setPadding(dp(8), 0, 0, 0);
        titleColumn.setGravity(Gravity.CENTER_VERTICAL);
        titleColumn.addView(text("CHIMBA TV", 20, Color.WHITE, true));
        titleColumn.addView(text("EL STREAMING DE COLOMBIA", 9, Color.rgb(41, 217, 194), true));
        header.addView(titleColumn, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        TextView manage = actionButton("M3U", "Administrar listas IPTV", this::showPlaylistManager);
        manage.setTextSize(10);
        header.addView(manage, new LinearLayout.LayoutParams(dp(42), dp(42)));
        header.addView(actionButton("↻", "Actualizar canales", this::loadPlaylists),
                new LinearLayout.LayoutParams(dp(42), dp(42)));
    }

    private void addWideToolbar() {
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        mainContent.addView(toolbar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));

        ImageView brand = new ImageView(this);
        brand.setImageResource(R.mipmap.ic_launcher);
        brand.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        toolbar.addView(brand, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        titleColumn.setGravity(Gravity.CENTER_VERTICAL);
        titleColumn.setPadding(dp(9), 0, 0, 0);
        titleColumn.addView(text("CHIMBA TV", 18, Color.WHITE, true));
        titleColumn.addView(text("EL STREAMING DE COLOMBIA", 9,
                Color.rgb(41, 217, 194), true));
        toolbar.addView(titleColumn, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        TextView manage = actionButton("M3U", "Administrar listas IPTV", this::showPlaylistManager);
        manage.setTextSize(11);
        toolbar.addView(manage, new LinearLayout.LayoutParams(dp(48), dp(40)));
        toolbar.addView(actionButton("↻", "Actualizar canales", this::loadPlaylists),
                new LinearLayout.LayoutParams(dp(48), dp(40)));
    }

    private void addHeroBanner() {
        FrameLayout hero = new FrameLayout(this);
        heroBanner = hero;
        hero.setFocusable(false);
        hero.setFocusableInTouchMode(false);
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(12, 30, 48), Color.rgb(5, 9, 17)});
        background.setCornerRadius(dp(16));
        background.setStroke(dp(1), Color.argb(190, 41, 217, 242));
        hero.setBackground(background);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            hero.setClipToOutline(true);
            hero.setElevation(dp(2));
        }

        // On TV, keep the branded artwork as a slim header above the channel grid.
        // It fades/slides away once the user scrolls down, then returns at the top.
        int heroHeight = tvMode ? 132 : (sideLayout ? 112 : (wideLayout ? 96 : 78));
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heroHeight));
        heroParams.topMargin = dp(tvMode ? 1 : 4);
        heroParams.bottomMargin = dp(tvMode ? 5 : 8);
        LinearLayout heroParent = (sideLayout && contentColumn != null) ? contentColumn : mainContent;
        heroParent.addView(hero, heroParams);
        if (heroCollapsed && shouldCollapseHeroOnScroll()) hero.setVisibility(View.GONE);

        // Animated full artwork: fit the entire original composition so the sombrero
        // vueltiao, chiva and Willys remain visible on TV and mobile screens.
        AnimatedGifView artwork = new AnimatedGifView(
                this, R.raw.chimba_banner_animated, R.drawable.chimba_banner_full_fallback);
        artwork.setFocusable(false);
        artwork.setFocusableInTouchMode(false);
        artwork.setContentDescription("CHIMBA TV — chiva, Willys y sombrero vueltiao animados");
        hero.addView(artwork, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER));

        // The approved panorama is 1280x180. Size the hero to that ratio on TV so the
        // chiva, Willys, logo and sombrero all remain visible without center-cropping.
        hero.post(() -> {
            if (hero.getWidth() <= 0) return;
            int desiredHeight = Math.round(hero.getWidth() / (1280f / 180f));
            int minimum = dp(tvMode ? 108 : 72);
            int maximum = dp(tvMode ? 170 : 112);
            desiredHeight = Math.max(minimum, Math.min(maximum, desiredHeight));
            ViewGroup.LayoutParams current = hero.getLayoutParams();
            if (current != null && current.height != desiredHeight) {
                current.height = desiredHeight;
                hero.setLayoutParams(current);
            }
        });
    }

    private boolean shouldCollapseHeroOnScroll() {
        return tvMode || (wideLayout
                && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE);
    }

    private boolean isChannelGridAtTop() {
        if (channelGrid == null || channelGrid.getFirstVisiblePosition() != 0) return false;
        View firstChild = channelGrid.getChildAt(0);
        return firstChild == null || firstChild.getTop() >= -dp(8);
    }

    private void collapseHeroBanner() {
        if (heroBanner != null && shouldCollapseHeroOnScroll() && !heroCollapsed) {
            heroCollapsed = true;
            heroBanner.animate().cancel();
            heroBanner.setVisibility(View.VISIBLE);
            heroBanner.animate()
                    .alpha(0f)
                    .translationY(-dp(18))
                    .setDuration(220)
                    .withEndAction(() -> {
                        if (heroBanner != null && heroCollapsed) {
                            heroBanner.setVisibility(View.GONE);
                        }
                    })
                    .start();
        }
    }

    private void expandHeroBanner() {
        if (heroBanner != null && heroCollapsed) {
            heroCollapsed = false;
            heroBanner.animate().cancel();
            heroBanner.setVisibility(View.VISIBLE);
            heroBanner.setAlpha(0f);
            heroBanner.setTranslationY(-dp(18));
            heroBanner.animate().alpha(1f).translationY(0f).setDuration(220).start();
        }
    }

    private void focusChannelGrid() {
        if (channelGrid == null) return;
        if (adapter != null && adapter.getCount() > 0
                && channelGrid.getSelectedItemPosition() < 0) {
            channelGrid.setSelection(0);
        }
        channelGrid.post(() -> {
            if (channelGrid == null) return;
            int position = channelGrid.getSelectedItemPosition();
            if (position < 0) position = 0;
            channelGrid.requestFocus();
            focusGridPosition(position);
        });
    }

    private void focusGridPosition(int position) {
        if (channelGrid == null || adapter == null || position < 0 || position >= adapter.getCount()) return;
        channelGrid.setSelection(position);
        channelGrid.post(() -> {
            if (channelGrid == null) return;
            int childIndex = position - channelGrid.getFirstVisiblePosition();
            if (childIndex >= 0 && childIndex < channelGrid.getChildCount()) {
                View item = channelGrid.getChildAt(childIndex);
                if (item != null) item.requestFocus();
            }
        });
    }

    private int getFocusedGridPosition() {
        if (channelGrid == null) return GridView.INVALID_POSITION;
        View focused = getCurrentFocus();
        View item = focused;
        while (item != null && item.getParent() != channelGrid) {
            ViewParent parent = item.getParent();
            item = parent instanceof View ? (View) parent : null;
        }
        if (item != null) return channelGrid.getPositionForView(item);
        return channelGrid.getSelectedItemPosition();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN && channelGrid != null
                && adapter != null && adapter.getCount() > 0) {
            View focused = getCurrentFocus();
            if (isInsideChannelGrid(focused)) {
                int position = getFocusedGridPosition();
                if (position < 0) position = Math.max(0, channelGrid.getSelectedItemPosition());
                int columns = Math.max(1, channelGrid.getNumColumns());
                int next = -1;
                switch (event.getKeyCode()) {
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        next = position + columns;
                        if (next < adapter.getCount()) focusGridPosition(next);
                        return true;
                    case KeyEvent.KEYCODE_DPAD_UP:
                        next = position - columns;
                        if (next >= 0) focusGridPosition(next);
                        else if (selectedNavigationItem != null) selectedNavigationItem.requestFocus();
                        return true;
                    case KeyEvent.KEYCODE_DPAD_RIGHT:
                        if (position % columns < columns - 1 && position + 1 < adapter.getCount()) {
                            focusGridPosition(position + 1);
                        }
                        return true;
                    case KeyEvent.KEYCODE_DPAD_LEFT:
                        if (position % columns == 0) {
                            if (selectedNavigationItem != null) selectedNavigationItem.requestFocus();
                        } else {
                            focusGridPosition(position - 1);
                        }
                        return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean isInsideChannelGrid(View view) {
        View current = view;
        while (current != null) {
            if (current == channelGrid) return true;
            ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    private void addSearchBar(LinearLayout parent) {
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(13), 0, dp(13), 0);
        searchRow.setBackgroundResource(R.drawable.bg_search);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(sideLayout ? (tvMode ? 44 : 40) : (tvMode ? 54 : 46)));
        params.topMargin = dp(sideLayout ? 7 : 3);
        params.bottomMargin = dp(sideLayout ? 5 : 6);
        parent.addView(searchRow, params);

        TextView icon = text("⌕", sideLayout ? 21 : (tvMode ? 26 : 23), Color.rgb(41, 217, 194), true);
        searchRow.addView(icon);
        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setTextColor(Color.WHITE);
        searchInput.setHintTextColor(Color.rgb(126, 143, 168));
        searchInput.setHint("Buscar canal, equipo o categoría...");
        searchInput.setTextSize(sideLayout ? 12 : (tvMode ? 17 : 14));
        searchInput.setPadding(dp(9), 0, dp(4), 0);
        searchInput.setBackgroundColor(Color.TRANSPARENT);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT);
        searchInput.setText(searchQuery);
        searchRow.addView(searchInput, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString();
                filterChannels();
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void addWideNavigation() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        scroll.setFocusable(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 54 : 46));
        params.bottomMargin = dp(6);
        mainContent.addView(scroll, params);

        navigationContainer = new LinearLayout(this);
        navigationContainer.setOrientation(LinearLayout.HORIZONTAL);
        navigationContainer.setGravity(Gravity.CENTER_VERTICAL);
        selectedNavigationItem = null;
        scroll.addView(navigationContainer, new HorizontalScrollView.LayoutParams(
                HorizontalScrollView.LayoutParams.WRAP_CONTENT,
                HorizontalScrollView.LayoutParams.MATCH_PARENT));

        for (int i = 0; i < sections.length; i++) {
            final String section = sections[i];
            TextView chip = new TextView(this);
            chip.setText(sectionIcons[i] + "   " + section);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(tvMode ? 14 : 12);
            chip.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(tvMode ? 17 : 13), 0, dp(tvMode ? 17 : 13), 0);
            chip.setSingleLine(true);
            chip.setBackgroundResource(R.drawable.chip_selector);
            chip.setSelected(selectedDynamicGroup == null && section.equals(selectedSection));
            chip.setFocusable(true);
            chip.setFocusableInTouchMode(false);
            chip.setClickable(true);
            chip.setOnFocusChangeListener((v, hasFocus) -> {
                if (tvMode && hasFocus) expandHeroBanner();
            });
            chip.setOnKeyListener((v, keyCode, event) -> {
                if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN
                        && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    focusChannelGrid();
                    return true;
                }
                return false;
            });
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(tvMode ? 42 : 36));
            chipParams.rightMargin = dp(8);
            navigationContainer.addView(chip, chipParams);
            if (selectedDynamicGroup == null && section.equals(selectedSection)) selectedNavigationItem = chip;
            chip.setOnClickListener(v -> selectSection(section));
        }
        addDynamicGroupNavigationItems(false);

        if (tvMode) {
            TextView manage = actionButton("M3U", "Administrar listas IPTV", this::showPlaylistManager);
            manage.setTextSize(tvMode ? 12 : 11);
            manage.setOnFocusChangeListener((v, hasFocus) -> {
                if (tvMode && hasFocus) expandHeroBanner();
            });
            manage.setOnKeyListener((v, keyCode, event) -> {
                if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN
                        && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    focusChannelGrid();
                    return true;
                }
                return false;
            });
            LinearLayout.LayoutParams manageParams = new LinearLayout.LayoutParams(
                    dp(tvMode ? 48 : 42), dp(tvMode ? 42 : 36));
            manageParams.leftMargin = dp(3);
            navigationContainer.addView(manage, manageParams);

        }

        TextView refresh = actionButton("↻", "Actualizar canales", this::loadPlaylists);
        refresh.setTextSize(tvMode ? 19 : 16);
        refresh.setOnFocusChangeListener((v, hasFocus) -> {
            if (tvMode && hasFocus) expandHeroBanner();
        });
        refresh.setOnKeyListener((v, keyCode, event) -> {
            if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN
                    && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                focusChannelGrid();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams refreshParams = new LinearLayout.LayoutParams(
                dp(tvMode ? 48 : 42), dp(tvMode ? 42 : 36));
        refreshParams.leftMargin = dp(3);
        navigationContainer.addView(refresh, refreshParams);
    }

    private void addPhoneNavigation() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(43));
        params.bottomMargin = dp(5);
        mainContent.addView(scroll, params);
        navigationContainer = new LinearLayout(this);
        navigationContainer.setOrientation(LinearLayout.HORIZONTAL);
        navigationContainer.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(navigationContainer, new HorizontalScrollView.LayoutParams(
                HorizontalScrollView.LayoutParams.WRAP_CONTENT, HorizontalScrollView.LayoutParams.MATCH_PARENT));
        for (int i = 0; i < sections.length; i++) {
            final String section = sections[i];
            TextView chip = new TextView(this);
            chip.setText(sectionIcons[i] + "  " + section);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(11);
            chip.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(13), 0, dp(13), 0);
            chip.setSingleLine(true);
            chip.setBackgroundResource(R.drawable.chip_selector);
            chip.setSelected(selectedDynamicGroup == null && section.equals(selectedSection));
            chip.setFocusable(true);
            chip.setClickable(true);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
            chipParams.rightMargin = dp(7);
            navigationContainer.addView(chip, chipParams);
            if (selectedDynamicGroup == null && section.equals(selectedSection)) selectedNavigationItem = chip;
            chip.setOnClickListener(v -> selectSection(section));
        }
        addDynamicGroupNavigationItems(false);
    }

    /** Adds only groups actually present in the loaded playlists; no guessed countries/categories. */
    private void addDynamicGroupNavigationItems(boolean vertical) {
        if (navigationContainer == null || dynamicGroups.isEmpty()) return;

        TextView label = text(vertical ? "CARPETAS DE TUS LISTAS" : "CARPETAS",
                tvMode ? 10 : 9, Color.rgb(41, 217, 194), true);
        if (vertical) {
            label.setPadding(dp(5), dp(12), 0, dp(5));
            navigationContainer.addView(label, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        } else {
            label.setGravity(Gravity.CENTER);
            label.setPadding(dp(8), 0, dp(8), 0);
            navigationContainer.addView(label, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        }

        for (String group : dynamicGroups) {
            TextView item = text("▰  " + group, tvMode ? 13 : 11, Color.WHITE, true);
            item.setSingleLine(true);
            item.setEllipsize(android.text.TextUtils.TruncateAt.END);
            item.setBackgroundResource(R.drawable.chip_selector);
            item.setSelected(group.equalsIgnoreCase(selectedDynamicGroup == null ? "" : selectedDynamicGroup));
            item.setFocusable(true);
            item.setFocusableInTouchMode(false);
            item.setClickable(true);

            LinearLayout.LayoutParams itemParams;
            if (vertical) {
                item.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
                item.setPadding(dp(11), 0, dp(7), 0);
                itemParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 38 : 36));
                itemParams.bottomMargin = dp(4);
                item.setOnKeyListener((v, keyCode, event) -> {
                    if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN
                            && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        focusChannelGrid();
                        return true;
                    }
                    return false;
                });
            } else {
                item.setGravity(Gravity.CENTER);
                item.setPadding(dp(tvMode ? 17 : 13), 0, dp(tvMode ? 17 : 13), 0);
                itemParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, dp(tvMode ? 42 : 34));
                itemParams.rightMargin = dp(7);
                item.setOnFocusChangeListener((v, hasFocus) -> {
                    if (tvMode && hasFocus) expandHeroBanner();
                });
                item.setOnKeyListener((v, keyCode, event) -> {
                    if (tvMode && event.getAction() == KeyEvent.ACTION_DOWN
                            && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        focusChannelGrid();
                        return true;
                    }
                    return false;
                });
            }
            navigationContainer.addView(item, itemParams);
            if (group.equalsIgnoreCase(selectedDynamicGroup == null ? "" : selectedDynamicGroup)) {
                selectedNavigationItem = item;
            }
            item.setOnClickListener(v -> selectDynamicGroup(group));
        }
    }

    private void addSectionHeading() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 42 : 34));
        rowParams.topMargin = dp(1);
        (contentColumn != null ? contentColumn : mainContent).addView(row, rowParams);

        String heading = selectedDynamicGroup != null
                ? selectedDynamicGroup.toUpperCase(Locale.ROOT)
                : (SECTION_HOME.equals(selectedSection) ? "CANALES EN VIVO" : selectedSection.toUpperCase(Locale.ROOT));
        TextView headingView = text(heading, tvMode ? 21 : 15, Color.WHITE, true);
        headingView.setShadowLayer(dp(6), 0f, 0f, Color.argb(90, 41, 217, 242));
        row.addView(headingView,
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        statusText = text(loading ? "Cargando catálogo..." : formatCount(allChannels.size()),
                tvMode ? 13 : 11, Color.rgb(145, 162, 186), false);
        statusText.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        row.addView(statusText);
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        progressBar.setIndeterminate(true);
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        progressParams.leftMargin = dp(7);
        row.addView(progressBar, progressParams);

        View underline = new View(this);
        GradientDrawable line = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(41, 217, 242), Color.rgb(154, 76, 255), Color.TRANSPARENT});
        line.setCornerRadius(dp(2));
        underline.setBackground(line);
        LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(2));
        lineParams.topMargin = dp(2);
        lineParams.bottomMargin = dp(7);
        (contentColumn != null ? contentColumn : mainContent).addView(underline, lineParams);
    }

    private void addContentArea() {
        contentFrame = new FrameLayout(this);
        (contentColumn != null ? contentColumn : mainContent).addView(contentFrame, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        channelGrid = new GridView(this);
        channelGrid.setSelector(android.R.color.transparent);
        channelGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        channelGrid.setHorizontalSpacing(dp(tvMode ? 8 : 7));
        channelGrid.setVerticalSpacing(dp(tvMode ? 8 : 7));
        channelGrid.setPadding(dp(tvMode ? 2 : 0), dp(3), dp(tvMode ? 2 : 0), dp(7));
        channelGrid.setClipToPadding(false);
        int initialColumns = tvMode ? 6 : (sideLayout ? 4 : (wideLayout ? 3 : 2));
        channelGrid.setNumColumns(initialColumns);
        channelGrid.setColumnWidth(dp(tvMode ? 124 : (sideLayout ? 128 : (wideLayout ? 104 : 154))));
        channelGrid.setFocusable(true);
        channelGrid.setFocusableInTouchMode(false);
        channelGrid.setSmoothScrollbarEnabled(true);
        channelGrid.setVerticalScrollBarEnabled(true);
        channelGrid.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        channelGrid.setOnFocusChangeListener((view, hasFocus) -> {
            if (tvMode && hasFocus) {
                if (isChannelGridAtTop()) expandHeroBanner();
                else collapseHeroBanner();
            }
        });
        channelGrid.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(android.widget.AbsListView view, int scrollState) { }

            @Override
            public void onScroll(android.widget.AbsListView view, int firstVisibleItem,
                                 int visibleItemCount, int totalItemCount) {
                if (!shouldCollapseHeroOnScroll()) return;
                boolean atTop = firstVisibleItem == 0
                        && isChannelGridAtTop();
                if (atTop) {
                    expandHeroBanner();
                } else {
                    collapseHeroBanner();
                }
            }
        });
        adapter = new ChannelAdapter(this, tvMode, wideLayout, favorites,
                this::playChannel, this::toggleFavorite);
        channelGrid.setAdapter(adapter);
        contentFrame.addView(channelGrid, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        emptyText = text("Estamos preparando tus canales...", tvMode ? 18 : 14,
                Color.rgb(145, 162, 186), false);
        emptyText.setGravity(Gravity.CENTER);
        contentFrame.addView(emptyText, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        channelGrid.setEmptyView(emptyText);
        channelGrid.post(this::updateGridColumns);

        filterChannels();
    }

    private void updateGridColumns() {
        if (channelGrid == null || channelGrid.getWidth() <= 0) return;
        int availableWidth = channelGrid.getWidth()
                - channelGrid.getPaddingLeft() - channelGrid.getPaddingRight();
        int spacing = channelGrid.getHorizontalSpacing();
        int minimumColumns = tvMode ? 6 : (sideLayout ? 4 : (wideLayout ? 3 : 2));
        int preferredCellWidth = dp(tvMode ? 124 : (sideLayout ? 128 : (wideLayout ? 104 : 154)));
        int fitColumns = (availableWidth + spacing) / Math.max(1, preferredCellWidth + spacing);
        int columns = Math.max(minimumColumns, fitColumns);
        int cellWidth = Math.max(1, (availableWidth - spacing * (columns - 1)) / columns);
        if (channelGrid.getNumColumns() != columns) channelGrid.setNumColumns(columns);
        channelGrid.setColumnWidth(cellWidth);
        channelGrid.requestLayout();
    }

    private void selectSection(String section) {
        if (section == null || (selectedDynamicGroup == null && section.equals(selectedSection))) return;
        heroCollapsed = false;
        selectedDynamicGroup = null;
        selectedSection = section;
        buildInterface();
        filterChannels();
    }

    private void selectDynamicGroup(String group) {
        if (group == null || group.trim().isEmpty() || group.equals(selectedDynamicGroup)) return;
        heroCollapsed = false;
        selectedDynamicGroup = group;
        buildInterface();
        filterChannels();
    }

    private void filterChannels() {
        if (adapter == null) return;
        String query = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);
        List<Channel> filtered = new ArrayList<>();
        for (Channel channel : allChannels) {
            String group = channel.group.toLowerCase(Locale.ROOT);
            String name = channel.name.toLowerCase(Locale.ROOT);
            if (selectedDynamicGroup != null) {
                if (!selectedDynamicGroup.equalsIgnoreCase(channel.group.trim())) continue;
            } else {
                if (SECTION_FAVORITES.equals(selectedSection) && !favorites.contains(channel.url)) continue;
                if (SECTION_SPORTS.equals(selectedSection)
                        && !(group.contains("deporte") || group.contains("sport") || group.contains("espn")
                        || name.contains("espn") || name.contains("sport") || name.contains("futbol")
                        || name.contains("fútbol"))) continue;
                if (SECTION_MOVIES.equals(selectedSection)
                        && !(group.contains("película") || group.contains("pelicula") || group.contains("movie")
                        || group.contains("cine") || name.contains("película") || name.contains("movie"))) continue;
                if (SECTION_SERIES.equals(selectedSection)
                        && !(group.contains("serie") || group.contains("series") || name.contains("series"))) continue;
                if (SECTION_KIDS.equals(selectedSection)
                        && !(group.contains("infantil") || group.contains("kids") || group.contains("cartoon")
                        || name.contains("kids") || name.contains("cartoon"))) continue;
                if (SECTION_MUSIC.equals(selectedSection)
                        && !(group.contains("música") || group.contains("musica") || group.contains("music"))) continue;
                if (SECTION_LIVE.equals(selectedSection)
                        && (group.contains("película") || group.contains("pelicula") || group.contains("movie")
                        || group.contains("serie") || group.contains("infantil") || group.contains("kids"))) continue;
            }
            if (!query.isEmpty() && !name.contains(query) && !group.contains(query)
                    && !channel.sourceName.toLowerCase(Locale.ROOT).contains(query)) continue;
            filtered.add(channel);
        }
        adapter.setItems(filtered, favorites);
        if (selectedDynamicGroup != null && statusText != null && !loading) {
            statusText.setText(formatCount(filtered.size()));
        }
        if (tvMode && !filtered.isEmpty() && channelGrid != null) {
            channelGrid.post(() -> {
                if (channelGrid.getSelectedItemPosition() < 0) channelGrid.setSelection(0);
                if (channelGrid.hasFocus()) {
                    View selectedCard = channelGrid.getSelectedView();
                    if (selectedCard != null) selectedCard.requestFocus();
                }
            });
        }
        if (emptyText != null) {
            if (allChannels.isEmpty() && loading) {
                emptyText.setText("Cargando canales de tus listas IPTV...");
            } else if (allChannels.isEmpty() && !hasEnabledPlaylists()) {
                emptyText.setText("No hay listas activas. Abre MIS LISTAS IPTV para agregar o activar una.");
            } else if (allChannels.isEmpty()) {
                emptyText.setText("No se pudieron cargar canales. Revisa las listas o tu conexión.");
            } else if (filtered.isEmpty()) {
                emptyText.setText("No encontramos canales con esos filtros.");
            }
        }
    }

    private void loadPlaylists() {
        if (loading) {
            reloadRequested = true;
            return;
        }

        List<PlaylistSource> activeSources = new ArrayList<>();
        for (PlaylistSource source : playlistSources) {
            if (source.enabled) activeSources.add(source.copy());
        }

        if (activeSources.isEmpty()) {
            loading = false;
            allChannels.clear();
            if (rebuildDynamicGroups()) buildInterface();
            updateLoadingState();
            filterChannels();
            if (statusText != null) statusText.setText("No hay listas IPTV activas");
            return;
        }

        loading = true;
        updateLoadingState();

        executor.execute(() -> {
            LinkedHashMap<String, Channel> unique = new LinkedHashMap<>();
            List<String> errors = new ArrayList<>();
            for (int i = 0; i < activeSources.size(); i++) {
                PlaylistSource source = activeSources.get(i);
                final String progress = "Cargando " + source.name + " (" + (i + 1)
                        + "/" + activeSources.size() + ")...";
                runOnUiThread(() -> {
                    if (statusText != null) statusText.setText(progress);
                });
                try {
                    List<Channel> channels = downloadPlaylist(source.url, source.name);
                    mergeChannels(unique, channels, source.name);
                } catch (Exception e) {
                    errors.add(source.name + ": " + safeMessage(e));
                }
            }
            publishPlaylistSnapshot(unique, errors, true);
        });
    }

    private void publishPlaylistSnapshot(Map<String, Channel> unique,
                                         List<String> errors, boolean finished) {
        List<Channel> result = new ArrayList<>(unique.values());
        List<String> errorSnapshot = new ArrayList<>(errors);
        runOnUiThread(() -> {
            allChannels.clear();
            allChannels.addAll(result);
            loading = !finished;
            if (rebuildDynamicGroups()) buildInterface();
            updateLoadingState();
            filterChannels();

            String status = formatCount(allChannels.size());
            if (!finished) status += " · cargando catálogo...";
            if (!errorSnapshot.isEmpty()) status += " · la fuente no respondió";
            if (statusText != null) statusText.setText(status);
            if (finished && !errorSnapshot.isEmpty() && allChannels.isEmpty()) {
                Toast.makeText(MainActivity.this,
                        "No se pudo cargar ninguna lista. Revisa las URL y tu conexión.",
                        Toast.LENGTH_LONG).show();
            } else if (finished && !errorSnapshot.isEmpty()) {
                Toast.makeText(MainActivity.this,
                        "Se cargaron algunas listas, pero otras fuentes no respondieron.",
                        Toast.LENGTH_LONG).show();
            }
            if (finished && reloadRequested) {
                reloadRequested = false;
                loadPlaylists();
            }
        });
    }

    private List<Channel> downloadPlaylist(String urlText, String sourceName) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(urlText);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) CHIMBA-TV/2.0");
            connection.setRequestProperty("Accept", "application/x-mpegURL, audio/x-mpegurl, */*");
            connection.connect();
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("Respuesta HTTP " + code);
            try (InputStream input = connection.getInputStream()) {
                return M3uParser.parse(input, sourceName);
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void mergeChannels(Map<String, Channel> unique, List<Channel> channels, String sourceName) {
        for (Channel channel : channels) {
            if (channel.url == null || channel.url.trim().isEmpty()) continue;
            String playlistGroup = normalizeGroup(channel.group);
            Channel normalized = new Channel(channel.name, channel.url, playlistGroup,
                    channel.logo, sourceName);
            unique.putIfAbsent(normalized.url, normalized);
        }
    }

    /** Keeps the playlist's own group-title intact; only repairs whitespace/known UTF-8 mojibake. */
    private String normalizeGroup(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "Otros";
        String group = raw.replace("EspaÃ±a", "España").replace("Espa\u00c3\u00b1a", "España")
                .replace("PaÃ­s", "País").replace("paÃ­s", "país").trim();
        group = group.replaceAll("\\s+", " ");
        return group.isEmpty() || "-".equals(group) ? "Otros" : group;
    }

    /** Rebuilds folders from real M3U metadata, preserving source order and suppressing placeholders. */
    private boolean rebuildDynamicGroups() {
        Map<String, String> orderedGroups = new LinkedHashMap<>();
        for (Channel channel : allChannels) {
            String group = normalizeGroup(channel.group);
            if (isPlaceholderGroup(group) || isBuiltInSectionGroup(group)) continue;
            orderedGroups.putIfAbsent(comparableGroup(group), group);
        }

        List<String> updated = new ArrayList<>(orderedGroups.values());
        boolean changed = !updated.equals(dynamicGroups);
        dynamicGroups.clear();
        dynamicGroups.addAll(updated);

        if (selectedDynamicGroup != null && !containsIgnoreCase(dynamicGroups, selectedDynamicGroup)) {
            selectedDynamicGroup = null;
            selectedSection = SECTION_HOME;
            changed = true;
        }
        return changed;
    }

    private boolean isBuiltInSectionGroup(String group) {
        String key = comparableGroup(group);
        for (String section : sections) {
            if (comparableGroup(section).equals(key)) return true;
        }
        return false;
    }

    private String comparableGroup(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").trim();
    }

    private boolean isPlaceholderGroup(String group) {
        String plain = comparableGroup(group);
        return plain.isEmpty() || plain.equals("-") || plain.equals("otros") || plain.equals("other")
                || plain.equals("others") || plain.equals("unknown") || plain.equals("unknown country")
                || plain.equals("uncategorized") || plain.equals("unclassified") || plain.equals("unidentified")
                || plain.equals("none") || plain.equals("n/a") || plain.equals("no country")
                || plain.equals("no country identified") || plain.contains("no identificado")
                || plain.contains("sin categoria") || plain.contains("sin clasificar")
                || plain.contains("pais no identificado") || plain.contains("no pais identificado")
                || plain.contains("country not identified");
    }

    private boolean containsIgnoreCase(List<String> values, String target) {
        for (String value : values) {
            if (value.equalsIgnoreCase(target)) return true;
        }
        return false;
    }

    private void updateLoadingState() {
        if (statusText != null) statusText.setText(loading ? "Cargando listas IPTV..." : formatCount(allChannels.size()));
        if (progressBar != null) progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (emptyText != null && loading && allChannels.isEmpty()) emptyText.setText("Cargando canales del catálogo...");
    }

    private String formatCount(int count) {
        return String.format(Locale.getDefault(), "%,d canales disponibles", count);
    }

    private void playChannel(Channel channel) {
        if (channel == null || channel.url == null || channel.url.trim().isEmpty()) {
            Toast.makeText(this, "Este canal no tiene un enlace válido.", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(MainActivity.this, PlayerActivity.class);
        intent.putExtra(PlayerActivity.EXTRA_CHANNEL_NAME, channel.name);
        intent.putExtra(PlayerActivity.EXTRA_CHANNEL_URL, channel.url);
        try {
            startActivity(intent);
        } catch (Exception error) {
            Toast.makeText(this, "No se pudo abrir el reproductor: " + safeMessage(error), Toast.LENGTH_LONG).show();
        }
    }

    private void toggleFavorite(Channel channel) {
        if (channel == null || channel.url == null || channel.url.trim().isEmpty()) return;
        boolean added;
        if (favorites.contains(channel.url)) {
            favorites.remove(channel.url);
            added = false;
        } else {
            favorites.add(channel.url);
            added = true;
        }
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putStringSet(PREF_FAVORITES, new HashSet<>(favorites)).apply();
        filterChannels();
        Toast.makeText(this, added ? "Canal agregado a favoritos" : "Canal eliminado de favoritos",
                Toast.LENGTH_SHORT).show();
    }

    private void showPlaylistManager() {
        List<PlaylistSource> working = new ArrayList<>();
        for (PlaylistSource source : playlistSources) working.add(source.copy());

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(8), dp(14), dp(10));
        content.setFocusable(true);
        content.setFocusableInTouchMode(true);

        TextView intro = text(
                "Agrega tus enlaces M3U/M3U8, activa las fuentes que quieras usar y organiza el orden de carga.",
                tvMode ? 14 : 12, Color.rgb(173, 190, 211), false);
        intro.setPadding(0, 0, 0, dp(7));
        content.addView(intro, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        final AlertDialog[] dialogHolder = new AlertDialog[1];

        // Keep the primary actions ABOVE the scrolling playlist list.
        // This avoids the bottom system-navigation area clipping "Guardar y cargar"
        // on Fire TV Stick and ONN devices.
        final Runnable[] refreshRows = new Runnable[1];

        TextView addButton = actionButton("+  AGREGAR LISTA IPTV",
                "Agregar una nueva lista M3U o M3U8",
                () -> showAddPlaylistDialog(working, refreshRows[0]));
        addButton.setTextSize(tvMode ? 14 : 12);
        addButton.setPadding(dp(10), dp(7), dp(10), dp(7));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 44 : 40));
        addParams.bottomMargin = dp(6);
        content.addView(addButton, addParams);

        LinearLayout actionsRow = new LinearLayout(this);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(actionsRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 48 : 44)));

        TextView closeButton = actionButton("CERRAR", "Cerrar sin guardar los cambios",
                () -> {
                    if (dialogHolder[0] != null) dialogHolder[0].dismiss();
                });
        closeButton.setTextSize(tvMode ? 12 : 10);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 0.85f);
        closeParams.rightMargin = dp(6);
        actionsRow.addView(closeButton, closeParams);

        TextView saveButton = actionButton("GUARDAR Y CARGAR",
                "Guardar las listas IPTV y volver a cargarlas",
                () -> {
                    playlistSources.clear();
                    for (PlaylistSource source : working) playlistSources.add(source.copy());
                    savePlaylistSettings();
                    if (dialogHolder[0] != null) dialogHolder[0].dismiss();
                    loadPlaylists();
                    Toast.makeText(this, "Listas IPTV guardadas.", Toast.LENGTH_SHORT).show();
                });
        saveButton.setTextSize(tvMode ? 14 : 11);
        saveButton.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1.5f);
        actionsRow.addView(saveButton, saveParams);

        LinearLayout listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);

        ScrollView listScroll = new ScrollView(this);
        listScroll.setFillViewport(false);
        listScroll.setVerticalScrollBarEnabled(true);
        listScroll.setFocusable(true);
        listScroll.setFocusableInTouchMode(false);
        listScroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        listScroll.addView(listContainer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        content.addView(listScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        refreshRows[0] = () -> rebuildPlaylistRows(working, listContainer, refreshRows[0]);
        refreshRows[0].run();

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("MIS LISTAS IPTV")
                .setView(content)
                .create();
        dialogHolder[0] = dialog;

        dialog.setOnShowListener(ignored -> {
            if (dialog.getWindow() != null) {
                int width = (int) (getResources().getDisplayMetrics().widthPixels
                        * (tvMode ? 0.86f : 0.94f));
                int height = (int) (getResources().getDisplayMetrics().heightPixels
                        * (tvMode ? 0.84f : 0.78f));
                dialog.getWindow().setLayout(width, height);
            }

            // Initial focus stays in the list when sources exist; DPAD-UP reaches
            // the always-visible action buttons above it.
            if (working.isEmpty()) {
                addButton.requestFocus();
            } else {
                View firstRow = listContainer.getChildAt(0);
                if (firstRow != null) {
                    firstRow.setFocusable(true);
                    firstRow.setFocusableInTouchMode(false);
                    firstRow.requestFocus();
                } else {
                    addButton.requestFocus();
                }
            }
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            int width = (int) (getResources().getDisplayMetrics().widthPixels
                    * (tvMode ? 0.86f : 0.94f));
            int height = (int) (getResources().getDisplayMetrics().heightPixels
                    * (tvMode ? 0.84f : 0.78f));
            dialog.getWindow().setLayout(width, height);
        }
    }

    private void rebuildPlaylistRows(List<PlaylistSource> working,
                                     LinearLayout container, Runnable refreshRows) {
        container.removeAllViews();
        if (working.isEmpty()) {
            TextView empty = text("Todavía no tienes listas. Usa AGREGAR LISTA IPTV para comenzar.",
                    tvMode ? 15 : 13, Color.rgb(173, 190, 211), false);
            empty.setPadding(dp(8), dp(18), dp(8), dp(18));
            container.addView(empty);
            return;
        }

        for (int i = 0; i < working.size(); i++) {
            final int position = i;
            PlaylistSource source = working.get(i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(10), dp(8), dp(10), dp(8));
            GradientDrawable background = new GradientDrawable();
            background.setColor(Color.rgb(13, 24, 39));
            background.setCornerRadius(dp(10));
            background.setStroke(dp(1), Color.rgb(35, 59, 82));
            card.setBackground(background);
            card.setFocusable(true);
            card.setFocusableInTouchMode(false);
            card.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = dp(8);
            container.addView(card, cardParams);

            TextView name = text((i + 1) + ". " + source.name,
                    tvMode ? 16 : 14, Color.WHITE, true);
            card.addView(name);

            TextView url = text(source.url, tvMode ? 12 : 10,
                    Color.rgb(145, 169, 194), false);
            url.setMaxLines(2);
            url.setPadding(0, dp(3), 0, dp(5));
            card.addView(url);

            LinearLayout controls = new LinearLayout(this);
            controls.setOrientation(LinearLayout.HORIZONTAL);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(controls, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 44 : 38)));

            CheckBox enabled = new CheckBox(this);
            enabled.setText("Activa");
            enabled.setTextColor(Color.WHITE);
            enabled.setTextSize(tvMode ? 13 : 11);
            enabled.setButtonTintList(android.content.res.ColorStateList.valueOf(
                    Color.rgb(41, 217, 194)));
            enabled.setChecked(source.enabled);
            enabled.setFocusable(true);
            enabled.setOnCheckedChangeListener((button, checked) -> source.enabled = checked);
            controls.addView(enabled, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.MATCH_PARENT, 1f));

            TextView up = actionButton("↑", "Subir " + source.name,
                    () -> {
                        if (position > 0) {
                            Collections.swap(working, position, position - 1);
                            refreshRows.run();
                        }
                    });
            up.setTextSize(tvMode ? 19 : 17);
            controls.addView(up, new LinearLayout.LayoutParams(dp(tvMode ? 48 : 42),
                    LinearLayout.LayoutParams.MATCH_PARENT));

            TextView down = actionButton("↓", "Bajar " + source.name,
                    () -> {
                        if (position < working.size() - 1) {
                            Collections.swap(working, position, position + 1);
                            refreshRows.run();
                        }
                    });
            down.setTextSize(tvMode ? 19 : 17);
            LinearLayout.LayoutParams downParams = new LinearLayout.LayoutParams(
                    dp(tvMode ? 48 : 42), LinearLayout.LayoutParams.MATCH_PARENT);
            downParams.leftMargin = dp(5);
            controls.addView(down, downParams);

            TextView remove = actionButton("✕", "Eliminar " + source.name,
                    () -> new AlertDialog.Builder(this)
                            .setTitle("Eliminar lista")
                            .setMessage("¿Quieres quitar la lista \"" + source.name + "\"?")
                            .setNegativeButton("Cancelar", null)
                            .setPositiveButton("Eliminar", (dialog, which) -> {
                                working.remove(source);
                                refreshRows.run();
                            }).show());
            remove.setTextSize(tvMode ? 17 : 15);
            LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(
                    dp(tvMode ? 48 : 42), LinearLayout.LayoutParams.MATCH_PARENT);
            removeParams.leftMargin = dp(5);
            controls.addView(remove, removeParams);
        }
    }

    private void showAddPlaylistDialog(List<PlaylistSource> working, Runnable refreshRows) {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(dp(20), dp(8), dp(20), dp(4));

        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setTextColor(Color.WHITE);
        nameInput.setHintTextColor(Color.rgb(126, 143, 168));
        nameInput.setHint("Nombre de la lista");
        nameInput.setTextSize(15);
        fields.addView(nameInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        EditText urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setTextColor(Color.WHITE);
        urlInput.setHintTextColor(Color.rgb(126, 143, 168));
        urlInput.setHint("https://servidor.com/lista.m3u");
        urlInput.setTextSize(15);
        urlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        fields.addView(urlInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        AlertDialog addDialog = new AlertDialog.Builder(this)
                .setTitle("Agregar lista IPTV")
                .setView(fields)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Agregar", null)
                .create();

        addDialog.setOnShowListener(ignored -> {
            android.widget.Button add = addDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            add.setOnClickListener(v -> {
                String name = nameInput.getText().toString().trim();
                String url = urlInput.getText().toString().trim();
                if (name.isEmpty()) {
                    nameInput.setError("Escribe un nombre para la lista.");
                    nameInput.requestFocus();
                    return;
                }
                if (!isHttpPlaylistUrl(url)) {
                    urlInput.setError("Ingresa una URL M3U/M3U8 válida con http o https.");
                    urlInput.requestFocus();
                    return;
                }
                for (PlaylistSource source : working) {
                    if (source.url.equalsIgnoreCase(url)) {
                        urlInput.setError("Esta URL ya está agregada.");
                        urlInput.requestFocus();
                        return;
                    }
                }
                working.add(new PlaylistSource(name, url, true));
                refreshRows.run();
                addDialog.dismiss();
            });
        });
        addDialog.show();
    }

    private TextView actionButton(String label, String description, Runnable action) {
        TextView button = text(label, tvMode ? 17 : 16, Color.rgb(41, 217, 194), true);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundResource(R.drawable.chip_selector);
        button.setFocusable(true);
        button.setClickable(true);
        button.setContentDescription(description);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private String safeMessage(Exception e) {
        String message = e == null ? null : e.getMessage();
        return message == null || message.trim().isEmpty() ? "Error de conexión" : message;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        heroCollapsed = false;
        wideLayout = tvMode || newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE;
        buildInterface();
        filterChannels();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
