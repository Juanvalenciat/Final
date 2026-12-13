package com.chimba.tv;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.view.WindowCompat;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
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

/**
 * CHIMBA TV Premium. Responsive Android interface for phones, Android TV and TV sticks.
 * Controlled test build: loads only the IPTV-org catalogue.
 */
public class MainActivity extends Activity {
    private static final String PRIMARY_PLAYLIST_URL = "https://iptv-org.github.io/iptv/index.m3u";
    private static final String PREFS_NAME = "chimba_tv_settings";
    private static final String PREF_FAVORITES = "favorite_channel_urls";
    private static final String LEGACY_PREF_CUSTOM_FILES = "custom_playlist_files";
    private static final String LEGACY_PREF_CUSTOM_URLS = "custom_playlist_urls";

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

    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final List<Channel> allChannels = new ArrayList<>();
    private final Set<String> favorites = new HashSet<>();

    private LinearLayout root;
    private LinearLayout mainContent;
    private LinearLayout navigationContainer;
    private View selectedNavigationItem;
    private GridView channelGrid;
    private FrameLayout contentFrame;
    private EditText searchInput;
    private TextView statusText;
    private TextView emptyText;
    private ProgressBar progressBar;
    private ChannelAdapter adapter;

    private boolean tvMode;
    private boolean wideLayout;
    private boolean loading;
    private boolean reloadRequested;
    private String selectedSection = SECTION_HOME;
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
        // Controlled test build: remove stale custom M3U entries from previous versions.
        prefs.edit().remove(LEGACY_PREF_CUSTOM_FILES).remove(LEGACY_PREF_CUSTOM_URLS).apply();

        buildInterface();
        loadPlaylists();
    }

    private void buildInterface() {
        wideLayout = tvMode || getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(5, 9, 17));
        setContentView(root);

        mainContent = new LinearLayout(this);
        mainContent.setOrientation(LinearLayout.VERTICAL);
        mainContent.setPadding(dp(wideLayout ? 18 : 14), dp(wideLayout ? 8 : 8),
                dp(wideLayout ? 18 : 14), dp(6));
        root.addView(mainContent, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        if (tvMode) {
            // On televisions the Colombian banner replaces the old left sidebar/header.
            addHeroBanner();
        } else {
            if (wideLayout) addWideToolbar();
            else addPhoneHeader();
            if (SECTION_HOME.equals(selectedSection)) addHeroBanner();
        }

        addSearchBar();
        if (wideLayout) addWideNavigation();
        else addPhoneNavigation();
        addSectionHeading();
        addContentArea();
        if (tvMode && selectedNavigationItem != null) selectedNavigationItem.requestFocus();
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
        toolbar.addView(actionButton("↻", "Actualizar canales", this::loadPlaylists),
                new LinearLayout.LayoutParams(dp(48), dp(40)));
    }

    private void addHeroBanner() {
        FrameLayout hero = new FrameLayout(this);
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(12, 30, 48), Color.rgb(5, 9, 17)});
        background.setCornerRadius(dp(16));
        hero.setBackground(background);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            hero.setClipToOutline(true);
            hero.setElevation(dp(2));
        }

        int heroHeight = tvMode ? 210 : (wideLayout ? 118 : 104);
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heroHeight));
        heroParams.topMargin = dp(4);
        heroParams.bottomMargin = dp(8);
        mainContent.addView(hero, heroParams);

        ImageView artwork = new ImageView(this);
        artwork.setImageResource(R.drawable.chimba_banner);
        artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.setBackgroundColor(Color.rgb(5, 9, 17));
        artwork.setContentDescription("CHIMBA TV — El streaming de Colombia");
        hero.addView(artwork, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void addSearchBar() {
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(13), 0, dp(13), 0);
        searchRow.setBackgroundResource(R.drawable.bg_search);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 54 : 46));
        params.topMargin = dp(3);
        params.bottomMargin = dp(6);
        mainContent.addView(searchRow, params);

        TextView icon = text("⌕", tvMode ? 26 : 23, Color.rgb(41, 217, 194), true);
        searchRow.addView(icon);
        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setTextColor(Color.WHITE);
        searchInput.setHintTextColor(Color.rgb(126, 143, 168));
        searchInput.setHint("Buscar canal, equipo o categoría...");
        searchInput.setTextSize(tvMode ? 17 : 14);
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
            chip.setSelected(section.equals(selectedSection));
            chip.setFocusable(true);
            chip.setFocusableInTouchMode(false);
            chip.setClickable(true);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(tvMode ? 42 : 36));
            chipParams.rightMargin = dp(8);
            navigationContainer.addView(chip, chipParams);
            if (section.equals(selectedSection)) selectedNavigationItem = chip;
            chip.setOnClickListener(v -> selectSection(section));
        }

        TextView refresh = actionButton("↻", "Actualizar canales", this::loadPlaylists);
        refresh.setTextSize(tvMode ? 19 : 16);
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
            chip.setSelected(section.equals(selectedSection));
            chip.setFocusable(true);
            chip.setClickable(true);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
            chipParams.rightMargin = dp(7);
            navigationContainer.addView(chip, chipParams);
            chip.setOnClickListener(v -> selectSection(section));
        }
    }

    private void addSectionHeading() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(tvMode ? 42 : 34));
        rowParams.topMargin = dp(1);
        mainContent.addView(row, rowParams);

        String heading = SECTION_HOME.equals(selectedSection) ? "CANALES EN VIVO" : selectedSection.toUpperCase(Locale.ROOT);
        TextView headingView = text(heading, tvMode ? 21 : 15, Color.WHITE, true);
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
                new int[]{Color.rgb(41, 217, 242), Color.rgb(21, 91, 126), Color.TRANSPARENT});
        line.setCornerRadius(dp(2));
        underline.setBackground(line);
        LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(2));
        lineParams.topMargin = dp(2);
        lineParams.bottomMargin = dp(7);
        mainContent.addView(underline, lineParams);
    }

    private void addContentArea() {
        contentFrame = new FrameLayout(this);
        mainContent.addView(contentFrame, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        channelGrid = new GridView(this);
        channelGrid.setSelector(android.R.color.transparent);
        channelGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        channelGrid.setHorizontalSpacing(dp(tvMode ? 14 : 9));
        channelGrid.setVerticalSpacing(dp(tvMode ? 14 : 9));
        channelGrid.setPadding(dp(tvMode ? 3 : 0), dp(4), dp(tvMode ? 3 : 0), dp(10));
        channelGrid.setClipToPadding(false);
        int widthDp = (int) (getResources().getDisplayMetrics().widthPixels /
                getResources().getDisplayMetrics().density);
        int availableWidthDp = widthDp - (wideLayout ? 40 : 28);
        int columns;
        if (tvMode) columns = availableWidthDp >= 1120 ? 5 : (availableWidthDp >= 880 ? 4 : 3);
        else if (wideLayout) columns = availableWidthDp >= 980 ? 4 : 3;
        else columns = 1;
        channelGrid.setNumColumns(columns);
        channelGrid.setItemsCanFocus(true);
        channelGrid.setFocusable(true);
        channelGrid.setFocusableInTouchMode(false);
        channelGrid.setSmoothScrollbarEnabled(true);
        channelGrid.setVerticalScrollBarEnabled(true);
        channelGrid.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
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

        filterChannels();
    }

    private void selectSection(String section) {
        if (section == null || section.equals(selectedSection)) return;
        selectedSection = section;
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
            if (!query.isEmpty() && !name.contains(query) && !group.contains(query)
                    && !channel.sourceName.toLowerCase(Locale.ROOT).contains(query)) continue;
            filtered.add(channel);
        }
        adapter.setItems(filtered, favorites);
        if (tvMode && !filtered.isEmpty() && channelGrid != null) {
            channelGrid.post(() -> {
                if (channelGrid.getSelectedItemPosition() < 0) channelGrid.setSelection(0);
            });
        }
        if (emptyText != null) {
            if (allChannels.isEmpty()) emptyText.setText("Cargando canales del catálogo...");
            else if (filtered.isEmpty()) emptyText.setText("No encontramos canales con esos filtros.");
        }
    }

    private void loadPlaylists() {
        if (loading) {
            reloadRequested = true;
            return;
        }
        loading = true;
        updateLoadingState();

        executor.execute(() -> {
            LinkedHashMap<String, Channel> unique = new LinkedHashMap<>();
            List<String> errors = new ArrayList<>();
            try {
                List<Channel> primary = downloadPlaylist(PRIMARY_PLAYLIST_URL, "IPTV-org");
                mergeChannels(unique, primary);
            } catch (Exception e) {
                errors.add("Catálogo IPTV-org: " + safeMessage(e));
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
            updateLoadingState();
            filterChannels();

            String status = formatCount(allChannels.size());
            if (!finished) status += " · cargando catálogo...";
            if (!errorSnapshot.isEmpty()) status += " · la fuente no respondió";
            if (statusText != null) statusText.setText(status);
            if (finished && !errorSnapshot.isEmpty() && allChannels.isEmpty()) {
                Toast.makeText(MainActivity.this,
                        "No se pudo descargar el catálogo. Revisa tu conexión.", Toast.LENGTH_LONG).show();
            } else if (finished && !errorSnapshot.isEmpty()) {
                Toast.makeText(MainActivity.this,
                        "Se cargó el catálogo disponible, pero hubo errores de conexión.", Toast.LENGTH_LONG).show();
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

    private void mergeChannels(Map<String, Channel> unique, List<Channel> channels) {
        for (Channel channel : channels) {
            if (channel.url == null || channel.url.trim().isEmpty()) continue;
            String localizedGroup = localizeGroup(channel.group);
            Channel normalized = new Channel(channel.name, channel.url, localizedGroup,
                    channel.logo, "IPTV-org");
            unique.putIfAbsent(normalized.url, normalized);
        }
    }

    private String localizeGroup(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "Otros";
        String group = raw.replace("EspaÃ±a", "España").replace("Espa\u00c3\u00b1a", "España").trim();
        String lower = group.toLowerCase(Locale.ROOT);
        if (lower.contains("sport") || lower.contains("deporte") || lower.contains("espn")) return "Deportes";
        if (lower.contains("pelicul") || lower.contains("movie") || lower.contains("film") || lower.contains("cine")) return "Películas";
        if (lower.contains("serie")) return "Series";
        if (lower.contains("infantil") || lower.contains("kids") || lower.contains("cartoon")) return "Infantil";
        if (lower.contains("music") || lower.contains("música") || lower.contains("musica")) return "Música";
        if (lower.contains("news") || lower.contains("noticia")) return "Noticias";
        if (lower.contains("document")) return "Documentales";
        if (lower.contains("entertainment")) return "Entretenimiento";
        if (lower.contains("religion")) return "Religión";
        if (lower.contains("latinamerica") || lower.contains("latinoamerica") || lower.contains("latin america")) return "Latinoamérica";
        if (lower.equals("latin")) return "Latino";
        if (lower.contains("europe")) return "Europa";
        if (lower.contains("spain")) return "España";
        if (lower.contains("online")) return "Fuentes en línea";
        if (group.equals("-") || lower.equals("otros")) return "Otros";
        if (lower.equals("general") || lower.equals("live") || lower.equals("tv")) return "TV en vivo";
        return group;
    }

    private void updateLoadingState() {
        if (statusText != null) statusText.setText(loading ? "Cargando catálogo IPTV-org..." : formatCount(allChannels.size()));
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
        if (favorites.contains(channel.url)) favorites.remove(channel.url);
        else favorites.add(channel.url);
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putStringSet(PREF_FAVORITES, new HashSet<>(favorites)).apply();
        filterChannels();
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
