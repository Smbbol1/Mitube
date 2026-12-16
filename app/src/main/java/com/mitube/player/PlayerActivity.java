package com.mitube.player;
import android.os.Bundle;
import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.*;
import android.util.Rational;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.*;
import androidx.media3.ui.PlayerView;
import java.util.concurrent.Executors;
public class PlayerActivity extends AppCompatActivity {
    private PlayerView playerView;
    private TextView txtStatus;
    private boolean bgAudioMode = false;
    private float speed = 1.0f;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable sleepTask;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_player);
        playerView = findViewById(R.id.playerView);
        txtStatus = findViewById(R.id.txtPlayerStatus);
        TextView txtTitle = findViewById(R.id.txtPlayerTitle);
        String title = getIntent().getStringExtra("title");
        String url = getIntent().getStringExtra("url");
        boolean audioOnly = getIntent().getBooleanExtra("audio", false);
        txtTitle.setText(title != null ? title : "Reproduciendo");
        startService(new Intent(this, PlaybackService.class));
        handler.postDelayed(() -> initPlayback(url, audioOnly), 250);
        setupButtons();
    }
    private void initPlayback(String url, boolean audioOnly) {
        if (PlaybackService.sharedPlayer == null || url == null) return;
        playerView.setPlayer(PlaybackService.sharedPlayer);
        bgAudioMode = audioOnly;
        PlaybackService.setVideoTrackEnabled(!audioOnly);
        txtStatus.setText(audioOnly ? "Modo Solo Audio (Ahorro Bateria)" : "Cargando flujo...");
        Executors.newSingleThreadExecutor().execute(() -> {
            String finalUrl = url.startsWith("yt://") ? YoutubeResolver.resolveStream(url.substring(5), audioOnly, AppConfig.dataSaver(this)) : url;
            runOnUiThread(() -> {
                if (finalUrl.isEmpty()) { txtStatus.setText("Error al cargar enlace"); return; }
                PlaybackService.sharedPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(finalUrl)));
                PlaybackService.sharedPlayer.prepare();
                PlaybackService.sharedPlayer.play();
                txtStatus.setText(bgAudioMode ? "Segundo Plano Activo" : "Reproduciendo");
            });
        });
    }
    private void setupButtons() {
        findViewById(R.id.btnBgAudio).setOnClickListener(v -> {
            bgAudioMode = !bgAudioMode;
            PlaybackService.setVideoTrackEnabled(!bgAudioMode);
            playerView.setPlayer(bgAudioMode ? null : PlaybackService.sharedPlayer);
            txtStatus.setText(bgAudioMode ? "Modo Audio (GPU Apagada)" : "Video Activo");
        });
        findViewById(R.id.btnPip).setOnClickListener(v -> enterPip());
        Button bSpd = findViewById(R.id.btnSpeed);
        bSpd.setOnClickListener(v -> {
            speed = speed >= 2.0f ? 1.0f : speed + 0.25f;
            if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.setPlaybackParameters(new PlaybackParameters(speed));
            bSpd.setText("Velocidad " + speed + "x");
        });
        findViewById(R.id.btnSleep).setOnClickListener(v -> {
            if (sleepTask != null) handler.removeCallbacks(sleepTask);
            sleepTask = () -> { if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.pause(); };
            handler.postDelayed(sleepTask, 30 * 60 * 1000L);
            Toast.makeText(this, "Se apagara en 30 min", Toast.LENGTH_SHORT).show();
        });
    }
    private void setupButtons() {
        findViewById(R.id.btnBgAudio).setOnClickListener(v -> {
            bgAudioMode = !bgAudioMode;
            PlaybackService.setVideoTrackEnabled(!bgAudioMode);
            playerView.setPlayer(bgAudioMode ? null : PlaybackService.sharedPlayer);
            txtStatus.setText(bgAudioMode ? "Modo Audio (GPU Apagada)" : "Video Activo");
        });
        findViewById(R.id.btnPip).setOnClickListener(v -> enterPip());
        Button bSpd = findViewById(R.id.btnSpeed);
        bSpd.setOnClickListener(v -> {
            speed = speed >= 2.0f ? 1.0f : speed + 0.25f;
            if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.setPlaybackParameters(new PlaybackParameters(speed));
            bSpd.setText("Velocidad " + speed + "x");
        });
        findViewById(R.id.btnSleep).setOnClickListener(v -> {
            if (sleepTask != null) handler.removeCallbacks(sleepTask);
            sleepTask = () -> { if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.pause(); };
            handler.postDelayed(sleepTask, 30 * 60 * 1000L);
            Toast.makeText(this, "Se apagara en 30 min", Toast.LENGTH_SHORT).show();
        });
    }
    private void enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
    }
    @Override public void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!bgAudioMode && PlaybackService.sharedPlayer != null && PlaybackService.sharedPlayer.isPlaying()) enterPip();
    }
    @Override public void onPictureInPictureModeChanged(boolean isInPip, Configuration cfg) {
        super.onPictureInPictureModeChanged(isInPip, cfg);
        findViewById(R.id.controlsPanel).setVisibility(isInPip ? View.GONE : View.VISIBLE);
    }
    @Override protected void onStop() {
        super.onStop();
        if (!isInPictureInPictureMode()) {
            playerView.setPlayer(null);
            if (AppConfig.autoBg(this)) PlaybackService.setVideoTrackEnabled(false);
            else if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.pause();
        }
    }
    @Override protected void onStart() {
        super.onStart();
        if (PlaybackService.sharedPlayer != null && !bgAudioMode) { PlaybackService.setVideoTrackEnabled(true); playerView.setPlayer(PlaybackService.sharedPlayer); }
    }
}
