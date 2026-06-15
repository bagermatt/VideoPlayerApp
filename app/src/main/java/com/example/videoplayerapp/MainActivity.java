package com.example.videoplayerapp;

import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.documentfile.provider.DocumentFile;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import com.example.videoplayerlib.VideoPlayerView;
import com.example.videoplayerlib.VideoPlayerView.TrackItem;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private VideoPlayerView videoPlayer;
    private ActivityResultLauncher<String[]> pickVideoLauncher;
    private ActivityResultLauncher<String[]> pickSubtitleLauncher;
    private Toolbar toolbar;
    private View rootView;
    private boolean isFullscreen = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        videoPlayer = findViewById(R.id.videoPlayer);
        rootView = findViewById(R.id.rootLayout);

        // Отступы под системные панели
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
            if (!isFullscreen) {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            }
            return insets;
        });

        // Лаунчер выбора видео
        pickVideoLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        List<MediaItem.SubtitleConfiguration> subtitles = findExternalSubtitles(uri);
                        videoPlayer.setVideoUri(uri, subtitles);
                        videoPlayer.play();
                    }
                });

        // Лаунчер ручного выбора субтитров
        pickSubtitleLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        videoPlayer.addSubtitle(uri);
                        Toast.makeText(this, "Субтитры добавлены", Toast.LENGTH_SHORT).show();
                    }
                });

        // Установка единого слушателя для кастомных кнопок контроллера
        videoPlayer.setPlayerControlListener(new VideoPlayerView.PlayerControlListener() {
            @Override
            public void onFullscreenToggle(boolean enterFullscreen) {
                toggleFullscreen(enterFullscreen);
            }

            @Override
            public void onAudioTrackClick() {
                showAudioTrackDialog();
            }

            @Override
            public void onSubtitleClick() {
                showSubtitleDialog();
            }
        });

        // Слушатель событий плеера
        videoPlayer.setPlayerEventListener(new VideoPlayerView.PlayerEventListener() {
            @Override public void onPlaybackStateChanged(boolean isPlaying) {}

            @Override
            public void onPlayerError(PlaybackException error) {
                String msg = "Ошибка: " + error.getErrorCodeName();
                if (error.getCause() != null) msg += "\n" + error.getCause().getMessage();
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Ошибка воспроизведения")
                        .setMessage(msg)
                        .setPositiveButton("Выбрать видео", (d, w) ->
                                pickVideoLauncher.launch(new String[]{"video/*"}))
                        .setNegativeButton("Отмена", null)
                        .show();
            }

            @Override public void onVideoEnded() {}
        });
    }

    private void toggleFullscreen(boolean enterFullscreen) {
        isFullscreen = enterFullscreen;
        if (enterFullscreen) {
            toolbar.setVisibility(View.GONE);
            rootView.setPadding(0, 0, 0, 0);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN |
                            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        } else {
            toolbar.setVisibility(View.VISIBLE);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
            ViewCompat.requestApplyInsets(rootView);
        }
    }

    //Диалоги
    private void showAudioTrackDialog() {
        List<TrackItem> tracks = videoPlayer.getAudioTracks();
        if (tracks.isEmpty()) {
            Toast.makeText(this, "Нет доступных аудиодорожек", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[tracks.size()];
        int checkedItem = 0;
        for (int i = 0; i < tracks.size(); i++) {
            items[i] = tracks.get(i).toString();
            if (tracks.get(i).selected) checkedItem = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("Выберите аудиодорожку")
                .setSingleChoiceItems(items, checkedItem, (dialog, which) -> {
                    videoPlayer.selectTrack(C.TRACK_TYPE_AUDIO, tracks.get(which).trackId);
                    dialog.dismiss();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showSubtitleDialog() {
        List<TrackItem> tracks = videoPlayer.getSubtitleTracks();
        List<String> items = new ArrayList<>();
        items.add("Отключить субтитры");
        for (TrackItem track : tracks) {
            items.add(track.toString());
        }
        items.add("➕ Добавить внешние субтитры…");

        String[] itemsArray = items.toArray(new String[0]);

        int checkedItem = 0;
        for (int i = 0; i < tracks.size(); i++) {
            if (tracks.get(i).selected) {
                checkedItem = i + 1;
                break;
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Выберите субтитры")
                .setSingleChoiceItems(itemsArray, checkedItem, (dialog, which) -> {
                    if (which == 0) {
                        videoPlayer.deselectTrack(C.TRACK_TYPE_TEXT);
                    } else if (which == items.size() - 1) {
                        dialog.dismiss();
                        pickSubtitleLauncher.launch(new String[]{"*/*"});
                    } else {
                        videoPlayer.selectTrack(C.TRACK_TYPE_TEXT, tracks.get(which - 1).trackId);
                    }
                    dialog.dismiss();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    // Поиск внешних субтитров
    private List<MediaItem.SubtitleConfiguration> findExternalSubtitles(Uri videoUri) {
        List<MediaItem.SubtitleConfiguration> configs = new ArrayList<>();
        try {
            DocumentFile videoFile = DocumentFile.fromSingleUri(this, videoUri);
            if (videoFile == null || videoFile.getName() == null) return configs;

            String fullName = videoFile.getName();
            String baseName = fullName.contains(".") ? fullName.substring(0, fullName.lastIndexOf('.')) : fullName;
            DocumentFile parent = videoFile.getParentFile();
            if (parent == null || !parent.exists()) return configs;

            for (DocumentFile file : parent.listFiles()) {
                if (!file.isFile()) continue;
                String fileName = file.getName();
                if (fileName == null) continue;

                String ext = fileName.lastIndexOf('.') >= 0 ? fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase() : "";
                if (!isSubtitleExtension(ext)) continue;
                if (!fileName.contains(baseName)) continue;

                String language = extractLanguageFromFileName(fileName, baseName, ext);
                MediaItem.SubtitleConfiguration.Builder builder =
                        new MediaItem.SubtitleConfiguration.Builder(file.getUri());
                if (language != null) {
                    builder.setLanguage(language);
                }
                configs.add(builder.build());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return configs;
    }

    private boolean isSubtitleExtension(String ext) {
        return ext.equals("srt") || ext.equals("vtt") || ext.equals("ssa") || ext.equals("ass") || ext.equals("ttml");
    }

    private String extractLanguageFromFileName(String fileName, String baseName, String ext) {
        int start = fileName.indexOf(baseName);
        if (start == -1) return null;
        String suffix = fileName.substring(start + baseName.length());
        if (suffix.startsWith(".")) suffix = suffix.substring(1);
        if (suffix.endsWith("." + ext)) suffix = suffix.substring(0, suffix.length() - ext.length() - 1);
        return extractLanguageFromTags(suffix);
    }

    private String extractLanguageFromTags(String tags) {
        if (tags == null || tags.isEmpty()) return null;
        String[] parts = tags.split("\\.");
        for (String part : parts) {
            if (part.matches("[a-zA-Z]{2,3}")) {
                return part.toLowerCase();
            }
        }
        return null;
    }

    // Меню переполнения
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.overflow_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_pick_video) {
            pickVideoLauncher.launch(new String[]{"video/*"});
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override protected void onResume() { super.onResume(); videoPlayer.onResume(); }
    @Override protected void onPause() { super.onPause(); videoPlayer.onPause(); }
    @Override protected void onDestroy() { super.onDestroy(); videoPlayer.onDestroy(); }
}