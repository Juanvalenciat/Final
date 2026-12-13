package com.chimba.tv;

import android.app.Activity;
import android.graphics.Color;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.util.Locale;

public class PlayerActivity extends Activity {
    public static final String EXTRA_CHANNEL_NAME = "channel_name";
    public static final String EXTRA_CHANNEL_URL = "channel_url";

    private ExoPlayer player;
    private PlayerView playerView;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable audioTrackCheckRunnable;
    private boolean audioWarningShown;
    private boolean audioOverrideApplied;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);

        String channelName = getIntent().getStringExtra(EXTRA_CHANNEL_NAME);
        String channelUrl = getIntent().getStringExtra(EXTRA_CHANNEL_URL);
        if (channelUrl == null || channelUrl.trim().isEmpty()) {
            Toast.makeText(this, "No se recibió el enlace del canal.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        FrameLayout container = new FrameLayout(this);
        container.setBackgroundColor(Color.BLACK);
        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setControllerAutoShow(true);
        playerView.setControllerShowTimeoutMs(6000);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        playerView.setContentDescription(channelName == null ? "Reproductor CHIMBA TV" : channelName);
        playerView.setKeepScreenOn(true);
        container.addView(playerView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(container);

        DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36 CHIMBA-TV")
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(25000)
                .setAllowCrossProtocolRedirects(true);

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(httpFactory))
                .build();
        playerView.setPlayer(player);

        // Explicitly enable media audio, audio focus and full player volume.
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build();
        player.setAudioAttributes(audioAttributes, true);
        player.setHandleAudioBecomingNoisy(true);
        player.setVolume(1.0f);
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .setPreferredAudioLanguage("es")
                .build());

        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                String reason = error.getMessage();
                if (reason == null || reason.trim().isEmpty()) {
                    reason = "Error de reproducción";
                }
                Toast.makeText(PlayerActivity.this,
                        "No se pudo reproducir " + (channelName == null ? "el canal" : channelName)
                                + ". " + reason,
                        Toast.LENGTH_LONG).show();
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    handleAudioTracksChanged();
                }
            }

            @Override
            public void onTracksChanged(Tracks tracks) {
                handleAudioTracksChanged();
            }
        });

        MediaItem.Builder mediaItem = new MediaItem.Builder().setUri(Uri.parse(channelUrl));
        String normalizedUrl = channelUrl.toLowerCase(Locale.ROOT);
        if (normalizedUrl.contains(".m3u8")) {
            mediaItem.setMimeType(MimeTypes.APPLICATION_M3U8);
        } else if (normalizedUrl.contains(".mpd")) {
            mediaItem.setMimeType(MimeTypes.APPLICATION_MPD);
        }

        player.setMediaItem(mediaItem.build());
        player.prepare();
        player.play();
        playerView.requestFocus();
    }

    /**
     * Waits for the manifest/track list to settle before deciding that a channel has no audio.
     * Some live HLS streams publish their audio groups after the first READY callback.
     */
    private void handleAudioTracksChanged() {
        if (player == null || audioWarningShown) return;

        if (hasSelectedAudioTrack()) {
            cancelAudioTrackCheck();
            return;
        }

        boolean selectionRequested = trySelectAvailableAudioTrack();
        scheduleAudioTrackCheck(selectionRequested ? 3500L : 7000L);
    }

    private boolean hasSelectedAudioTrack() {
        if (player == null) return false;

        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != C.TRACK_TYPE_AUDIO) continue;
            for (int i = 0; i < group.length; i++) {
                if (group.isTrackSelected(i)) return true;
            }
        }
        return false;
    }

    /**
     * If ExoPlayer exposes a supported audio group but did not select it automatically,
     * explicitly select a supported track. Spanish is preferred; otherwise use the first
     * supported track supplied by the channel.
     */
    private boolean trySelectAvailableAudioTrack() {
        if (player == null || audioOverrideApplied) return false;

        Tracks.Group chosenGroup = null;
        int chosenTrack = -1;
        boolean chosenSpanish = false;

        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != C.TRACK_TYPE_AUDIO) continue;

            for (int i = 0; i < group.length; i++) {
                if (!group.isTrackSupported(i)) continue;

                String language = group.getTrackFormat(i).language;
                boolean isSpanish = language != null
                        && (language.equalsIgnoreCase("es")
                        || language.toLowerCase(Locale.ROOT).startsWith("es-"));

                if (chosenTrack < 0 || (isSpanish && !chosenSpanish)) {
                    chosenGroup = group;
                    chosenTrack = i;
                    chosenSpanish = isSpanish;
                }
                if (chosenSpanish) break;
            }
            if (chosenSpanish) break;
        }

        if (chosenGroup == null || chosenTrack < 0) return false;

        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setOverrideForType(new TrackSelectionOverride(
                        chosenGroup.getMediaTrackGroup(), chosenTrack))
                .build());

        audioOverrideApplied = true;
        return true;
    }

    private void scheduleAudioTrackCheck(long delayMs) {
        if (player == null || audioWarningShown) return;
        cancelAudioTrackCheck();

        audioTrackCheckRunnable = () -> {
            if (player == null || audioWarningShown || isFinishing()) return;

            if (hasSelectedAudioTrack()) return;

            // One final attempt in case the audio group arrived after the video track.
            if (!audioOverrideApplied && trySelectAvailableAudioTrack()) {
                scheduleAudioTrackCheck(3500L);
                return;
            }

            audioWarningShown = true;
            Toast.makeText(this,
                    "Esta transmisión no ofrece una pista de audio compatible. "
                            + "Si el canal debería tener sonido, puede ser un problema de la fuente.",
                    Toast.LENGTH_LONG).show();
        };

        mainHandler.postDelayed(audioTrackCheckRunnable, delayMs);
    }

    private void cancelAudioTrackCheck() {
        if (audioTrackCheckRunnable != null) {
            mainHandler.removeCallbacks(audioTrackCheckRunnable);
            audioTrackCheckRunnable = null;
        }
    }

    @Override
    protected void onStop() {
        releasePlayer();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        releasePlayer();
        super.onDestroy();
    }

    private void releasePlayer() {
        cancelAudioTrackCheck();
        if (player != null) {
            if (playerView != null) playerView.setPlayer(null);
            player.release();
            player = null;
        }
    }
}
