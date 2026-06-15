package com.example.videoplayerlib;

import android.content.Context;
import android.net.Uri;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class VideoPlayerView extends FrameLayout {

    private PlayerView playerView;
    private ExoPlayer player;
    private boolean isAttachedToWindow;

    private Uri currentVideoUri;
    private List<MediaItem.SubtitleConfiguration> currentSubtitleConfigs;
    private PlayerControlListener controlListener;
    private boolean isFullscreen = false;

    // TrackItem
    public static class TrackItem {
        public int trackType;
        public String trackId;
        public String label;
        public String language;
        public boolean selected;

        public TrackItem(int trackType, String trackId, String label, String language, boolean selected) {
            this.trackType = trackType;
            this.trackId = trackId;
            this.label = label;
            this.language = language;
            this.selected = selected;
        }

        @Override
        public String toString() {
            return label + (language != null && !language.isEmpty() ? " (" + language + ")" : "");
        }
    }

    // Слушатели
    public interface PlayerEventListener {
        void onPlaybackStateChanged(boolean isPlaying);
        void onPlayerError(PlaybackException error);
        void onVideoEnded();
    }

    public interface PlayerControlListener {
        void onFullscreenToggle(boolean enterFullscreen);
        void onAudioTrackClick();
        void onSubtitleClick();
    }

    public VideoPlayerView(@NonNull Context context) { this(context, null); }
    public VideoPlayerView(@NonNull Context context, @Nullable AttributeSet attrs) { this(context, attrs, 0); }
    public VideoPlayerView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        LayoutInflater.from(context).inflate(R.layout.view_video_player, this, true);
        playerView = findViewById(R.id.player_view);
        player = new ExoPlayer.Builder(context).build();
        playerView.setPlayer(player);
        currentSubtitleConfigs = new ArrayList<>();

        playerView.post(() -> {
            ImageButton fullscreenBtn = playerView.findViewById(R.id.fullscreen_button);
            if (fullscreenBtn != null) {
                fullscreenBtn.setOnClickListener(v -> {
                    isFullscreen = !isFullscreen;
                    updateFullscreenIcon(fullscreenBtn);
                    if (controlListener != null) {
                        controlListener.onFullscreenToggle(isFullscreen);
                    }
                });
            }

            ImageButton audioBtn = playerView.findViewById(R.id.audio_track_button);
            if (audioBtn != null) {
                audioBtn.setOnClickListener(v -> {
                    if (controlListener != null) controlListener.onAudioTrackClick();
                });
            }

            ImageButton subtitleBtn = playerView.findViewById(R.id.subtitle_track_button);
            if (subtitleBtn != null) {
                subtitleBtn.setOnClickListener(v -> {
                    if (controlListener != null) controlListener.onSubtitleClick();
                });
            }
        });
    }

    public void setPlayerControlListener(PlayerControlListener listener) {
        this.controlListener = listener;
    }

    private void updateFullscreenIcon(ImageButton button) {
        if (button != null) {
            button.setImageResource(
                    isFullscreen ? android.R.drawable.ic_menu_revert : android.R.drawable.ic_menu_crop);
        }
    }

    // Установка видео
    public void setVideoUri(Uri uri) {
        setVideoUri(uri, Collections.emptyList());
    }

    public void setVideoUri(Uri videoUri, List<MediaItem.SubtitleConfiguration> subtitleConfigs) {
        currentVideoUri = videoUri;
        currentSubtitleConfigs = new ArrayList<>(subtitleConfigs != null ? subtitleConfigs : Collections.emptyList());
        MediaItem.Builder builder = new MediaItem.Builder().setUri(videoUri);
        if (!currentSubtitleConfigs.isEmpty()) {
            builder.setSubtitleConfigurations(currentSubtitleConfigs);
        }
        player.setMediaItem(builder.build());
        player.prepare();
    }

    public void addSubtitle(Uri subtitleUri) {
        if (currentVideoUri == null) return;
        long pos = player.getCurrentPosition();
        boolean wasPlaying = player.isPlaying();

        String mimeType = getMimeTypeFromUri(subtitleUri);
        MediaItem.SubtitleConfiguration.Builder builder = new MediaItem.SubtitleConfiguration.Builder(subtitleUri);
        if (mimeType != null) {
            builder.setMimeType(mimeType);
        }
        currentSubtitleConfigs.add(builder.build());

        MediaItem.Builder mediaBuilder = new MediaItem.Builder().setUri(currentVideoUri);
        mediaBuilder.setSubtitleConfigurations(currentSubtitleConfigs);
        player.setMediaItem(mediaBuilder.build());
        player.prepare();
        player.seekTo(pos);
        if (wasPlaying) player.play();
    }

    private String getMimeTypeFromUri(Uri uri) {
        String path = uri.getLastPathSegment();
        if (path == null) return null;
        String lower = path.toLowerCase();
        if (lower.endsWith(".srt")) return "application/x-subrip";
        if (lower.endsWith(".vtt")) return "text/vtt";
        if (lower.endsWith(".ass") || lower.endsWith(".ssa")) return "text/x-ssa";
        if (lower.endsWith(".ttml")) return "application/ttml+xml";
        return null;
    }

    public void setVideoRawResource(int rawResId) {
        Uri uri = Uri.parse("android.resource://" + getContext().getPackageName() + "/" + rawResId);
        setVideoUri(uri);
    }

    // Базовое управление
    public void play() { if (player != null) player.play(); }
    public void pause() { if (player != null) player.pause(); }
    public void stop() { if (player != null) { player.stop(); player.clearMediaItems(); } }
    public void seekTo(long positionMs) { if (player != null) player.seekTo(positionMs); }
    public long getCurrentPosition() { return player != null ? player.getCurrentPosition() : 0; }
    public long getDuration() { return player != null ? player.getDuration() : 0; }
    public boolean isPlaying() { return player != null && player.isPlaying(); }
    public void setPlaybackSpeed(float speed) { if (player != null) player.setPlaybackSpeed(speed); }

    // Слушатель событий плеера
    public void setPlayerEventListener(PlayerEventListener listener) {
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_ENDED) listener.onVideoEnded();
            }
            @Override public void onIsPlayingChanged(boolean isPlaying) {
                listener.onPlaybackStateChanged(isPlaying);
            }
            @Override public void onPlayerError(PlaybackException error) {
                listener.onPlayerError(error);
            }
        });
    }

    // Дорожки
    public List<TrackItem> getAudioTracks() {
        List<TrackItem> tracks = new ArrayList<>();
        Tracks currentTracks = player.getCurrentTracks();
        for (Tracks.Group group : currentTracks.getGroups()) {
            if (group.getType() == C.TRACK_TYPE_AUDIO) {
                for (int i = 0; i < group.length; i++) {
                    Format format = group.getTrackFormat(i);
                    boolean selected = group.isTrackSelected(i);
                    String id = format.id != null ? format.id : String.valueOf(i);
                    String label = format.label != null ? format.label : "Audio " + (i + 1);
                    String lang = format.language != null ? format.language : "und";
                    tracks.add(new TrackItem(C.TRACK_TYPE_AUDIO, id, label, lang, selected));
                }
            }
        }
        return tracks;
    }

    public List<TrackItem> getSubtitleTracks() {
        List<TrackItem> tracks = new ArrayList<>();
        Tracks currentTracks = player.getCurrentTracks();
        for (Tracks.Group group : currentTracks.getGroups()) {
            if (group.getType() == C.TRACK_TYPE_TEXT) {
                for (int i = 0; i < group.length; i++) {
                    Format format = group.getTrackFormat(i);
                    boolean selected = group.isTrackSelected(i);
                    String id = format.id != null ? format.id : String.valueOf(i);
                    String label = format.label != null ? format.label : "Subtitle " + (i + 1);
                    String lang = format.language != null ? format.language : "und";
                    tracks.add(new TrackItem(C.TRACK_TYPE_TEXT, id, label, lang, selected));
                }
            }
        }
        return tracks;
    }

    public void selectTrack(int trackType, String trackId) {
        TrackSelectionParameters parameters = player.getTrackSelectionParameters()
                .buildUpon().clearOverridesOfType(trackType).build();
        Tracks currentTracks = player.getCurrentTracks();
        for (Tracks.Group group : currentTracks.getGroups()) {
            if (group.getType() == trackType) {
                for (int i = 0; i < group.length; i++) {
                    Format format = group.getTrackFormat(i);
                    String id = format.id != null ? format.id : String.valueOf(i);
                    if (id.equals(trackId)) {
                        TrackSelectionOverride override = new TrackSelectionOverride(
                                group.getMediaTrackGroup(), i);
                        parameters = parameters.buildUpon().addOverride(override).build();
                        break;
                    }
                }
            }
        }
        player.setTrackSelectionParameters(parameters);
    }

    public void deselectTrack(int trackType) {
        TrackSelectionParameters parameters = player.getTrackSelectionParameters()
                .buildUpon()
                .clearOverridesOfType(trackType)
                .setTrackTypeDisabled(trackType, true)
                .build();
        player.setTrackSelectionParameters(parameters);
    }

    // Жизненный цикл
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        isAttachedToWindow = true;
        if (player != null && player.getPlaybackState() == Player.STATE_IDLE) player.prepare();
    }
    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        isAttachedToWindow = false;
        if (player != null) player.release();
    }
    public void onResume() { if (player != null && isAttachedToWindow) player.play(); }
    public void onPause() { if (player != null) player.pause(); }
    public void onDestroy() { if (player != null) { player.release(); player = null; } }
}