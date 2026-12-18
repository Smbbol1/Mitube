package com.mitube.player;

import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.*;
import android.util.Rational;
import android.view.View;
import android.webkit.*;
import android.widget.*;
import android.app.PictureInPictureParams;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.*;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;
import java.util.concurrent.Executors;

public class PlayerActivity extends AppCompatActivity {
    private PlayerView playerView;
    private WebView ytWebView;
    private TextView txtStatus;
    private boolean bgAudioMode = false;
    private boolean ytBgMode = false;
    private String currentVideoId = null;
    private float speed = 1.0f;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable sleepTask;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        AppConfig.initAuditor(this);
        setContentView(R.layout.activity_player);
        playerView = findViewById(R.id.playerView);
        ytWebView = findViewById(R.id.ytWebView);
        setupYtWebView();
        txtStatus = findViewById(R.id.txtPlayerStatus);
        TextView txtTitle = findViewById(R.id.txtPlayerTitle);
        final String mediaTitle = getIntent().getStringExtra("title") != null ? getIntent().getStringExtra("title") : "Mitube";
        String url = getIntent().getStringExtra("url");
        boolean audioOnly = getIntent().getBooleanExtra("audio", false);
        txtTitle.setText(mediaTitle);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 99);
        }
        androidx.core.content.ContextCompat.startForegroundService(this, new Intent(this, PlaybackService.class));
        new MediaController.Builder(this, new SessionToken(this, new ComponentName(this, PlaybackService.class))).buildAsync();
        handler.postDelayed(() -> initPlayback(url, audioOnly), 250);
        setupButtons();
        txtStatus.setOnClickListener(v -> startActivity(new Intent(this, CrashActivity.class).putExtra("error", AppConfig.getAuditReport(this))));
    }

    private void initPlayback(String url, boolean audioOnly) {
        if (PlaybackService.sharedPlayer == null || url == null) return;
        playerView.setPlayer(PlaybackService.sharedPlayer);
        bgAudioMode = audioOnly;
        PlaybackService.setVideoTrackEnabled(!audioOnly);
        txtStatus.setText(audioOnly ? "Modo Solo Audio (Ahorro Batería)" : "Cargando flujo...");
        Executors.newSingleThreadExecutor().execute(() -> {
            String tempUrl = url;
            String vid = null;
            if (url.startsWith("yt://")) {
                vid = url.substring(5);
                currentVideoId = vid;
                tempUrl = YoutubeResolver.resolveStream(vid, audioOnly, AppConfig.dataSaver(this));
            }
            final String finalUrl = tempUrl;
            final String fallbackVid = vid;
            runOnUiThread(() -> {
                if (finalUrl == null || finalUrl.isEmpty()) {
                    AppConfig.logError(this, "NEWPIPE", "VideoID=" + url + " | " + YoutubeResolver.lastError, null);
                    if (fallbackVid != null) {
                        loadYoutubeMobileWatch(fallbackVid);
                    } else {
                        txtStatus.setText("Error (Toca para ver informe): " + YoutubeResolver.lastError);
                    }
                    return;
                }
                ytWebView.setVisibility(View.GONE);
                playerView.setVisibility(View.VISIBLE);
                final String t = getIntent().getStringExtra("title");
                PlaybackService.applyDynamicUserAgent(YoutubeResolver.lastUserAgent);
                PlaybackService.sharedPlayer.setMediaItem(new MediaItem.Builder().setUri(Uri.parse(finalUrl))
                        .setMediaMetadata(new MediaMetadata.Builder().setTitle(t != null && !t.isEmpty() ? t : "Mitube").setArtist("Mitube Player").build()).build());
                PlaybackService.sharedPlayer.addListener(new Player.Listener() {
                    @Override
                    public void onPlayerError(PlaybackException err) {
                        AppConfig.logError(PlayerActivity.this, "EXOPLAYER", err.getErrorCodeName() + ": " + err.getMessage()
                                + "\nCliente resuelto: " + YoutubeResolver.lastClientUsed
                                + "\nUser-Agent activo: " + YoutubeResolver.lastUserAgent
                                + "\nTraza previa:\n" + YoutubeResolver.lastError, err);
                        txtStatus.setText("Error ExoPlayer (Toca para informe)");
                    }
                });
                PlaybackService.sharedPlayer.prepare();
                PlaybackService.sharedPlayer.play();
                txtStatus.setText(bgAudioMode ? "Segundo Plano Activo" : "Reproduciendo (" + YoutubeResolver.lastClientUsed + ")");
            });
        });
    }

    private void setupButtons() {
        // Boton original intacto (funciona perfecto para videos locales)
        findViewById(R.id.btnBgAudio).setOnClickListener(v -> {
            bgAudioMode = !bgAudioMode;
            PlaybackService.setVideoTrackEnabled(!bgAudioMode);
            playerView.setPlayer(bgAudioMode ? null : PlaybackService.sharedPlayer);
            txtStatus.setText(bgAudioMode ? "Modo Audio (GPU Apagada)" : "Video Activo");
        });

        // Nuevo boton exclusivo para YouTube en Segundo Plano (extrae audio puro nativo para ExoPlayer)
        findViewById(R.id.btnYtBg).setOnClickListener(v -> {
            if (currentVideoId == null || currentVideoId.isEmpty()) {
                Toast.makeText(this, "Solo disponible para videos de YouTube", Toast.LENGTH_SHORT).show();
                return;
            }
            ytBgMode = !ytBgMode;
            if (!ytBgMode) {
                bgAudioMode = false;
                PlaybackService.setVideoTrackEnabled(true);
                txtStatus.setText("2do Plano YT desactivado");
                return;
            }
            bgAudioMode = true;
            txtStatus.setText("Extrayendo audio YT para 2do plano...");
            if (ytWebView != null && ytWebView.getVisibility() == View.VISIBLE) {
                ytWebView.evaluateJavascript("var v=document.querySelector('video');if(v)v.pause();", null);
                ytWebView.onPause();
                ytWebView.setVisibility(View.GONE);
            }
            playerView.setVisibility(View.VISIBLE);
            playerView.setPlayer(null);
            final String vidToExtract = currentVideoId;
            Executors.newSingleThreadExecutor().execute(() -> {
                String audioUrl = YoutubeResolver.resolveStream(vidToExtract, true, true);
                runOnUiThread(() -> {
                    if (audioUrl == null || audioUrl.isEmpty()) {
                        ytBgMode = false;
                        bgAudioMode = false;
                        txtStatus.setText("Error 2do Plano YT: " + YoutubeResolver.lastError);
                        return;
                    }
                    final String t = getIntent().getStringExtra("title");
                    PlaybackService.applyDynamicUserAgent(YoutubeResolver.lastUserAgent);
                    PlaybackService.setVideoTrackEnabled(false);
                    PlaybackService.sharedPlayer.setMediaItem(new MediaItem.Builder().setUri(Uri.parse(audioUrl))
                            .setMediaMetadata(new MediaMetadata.Builder().setTitle(t != null && !t.isEmpty() ? t : "Mitube YT").setArtist("YouTube Audio").build()).build());
                    PlaybackService.sharedPlayer.prepare();
                    PlaybackService.sharedPlayer.play();
                    txtStatus.setText("2do Plano YT Activo (" + YoutubeResolver.lastClientUsed + ")");
                });
            });
        });

        findViewById(R.id.btnPip).setOnClickListener(v -> enterPip());
        Button bSpd = findViewById(R.id.btnSpeed);
        bSpd.setOnClickListener(v -> {
            speed = speed >= 2.0f ? 1.0f : speed + 0.25f;
            if (PlaybackService.sharedPlayer != null) {
                PlaybackService.sharedPlayer.setPlaybackParameters(new PlaybackParameters(speed));
            }
            if (ytWebView.getVisibility() == View.VISIBLE) {
                ytWebView.evaluateJavascript("var v=document.querySelector('video');if(v)v.playbackRate=" + speed + ";", null);
            }
            bSpd.setText("Velocidad " + speed + "x");
        });
        findViewById(R.id.btnYtLogin).setOnClickListener(v -> {
            playerView.setVisibility(View.GONE);
            ytWebView.setVisibility(View.VISIBLE);
            ytWebView.loadUrl("https://m." + "youtube.com");
            txtStatus.setText("Inicia sesion y vuelve a abrir tu video");
        });
        findViewById(R.id.btnSleep).setOnClickListener(v -> {
            if (sleepTask != null) handler.removeCallbacks(sleepTask);
            sleepTask = () -> {
                if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.pause();
                if (ytWebView != null) ytWebView.evaluateJavascript("var v=document.querySelector('video');if(v)v.pause();", null);
            };
            handler.postDelayed(sleepTask, 30 * 60 * 1000L);
            Toast.makeText(this, "Se apagara en 30 min", Toast.LENGTH_SHORT).show();
        });
    }

    private void enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!bgAudioMode && !ytBgMode && PlaybackService.sharedPlayer != null && PlaybackService.sharedPlayer.isPlaying()) enterPip();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPip, Configuration cfg) {
        super.onPictureInPictureModeChanged(isInPip, cfg);
        findViewById(R.id.controlsPanel).setVisibility(isInPip ? View.GONE : View.VISIBLE);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isInPictureInPictureMode()) {
            playerView.setPlayer(null);
            if (bgAudioMode || ytBgMode || AppConfig.autoBg(this)) {
                PlaybackService.setVideoTrackEnabled(false);
            } else if (PlaybackService.sharedPlayer != null) {
                PlaybackService.sharedPlayer.pause();
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (PlaybackService.sharedPlayer != null && !bgAudioMode && !ytBgMode) {
            PlaybackService.setVideoTrackEnabled(true);
            playerView.setPlayer(PlaybackService.sharedPlayer);
        }
    }

    private void setupYtWebView() {
        WebSettings ws = ytWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setUserAgentString("Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(ytWebView, true);
        ytWebView.setWebChromeClient(new WebChromeClient());
        ytWebView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String u) {
                CookieManager.getInstance().flush();
            }
        });
    }

    private void loadYoutubeMobileWatch(String vid) {
        if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.pause();
        playerView.setVisibility(View.GONE);
        ytWebView.setVisibility(View.VISIBLE);
        String watchUrl = new Uri.Builder().scheme("https").authority("m." + "youtube.com").appendPath("watch").appendQueryParameter("v", vid).build().toString();
        ytWebView.loadUrl(watchUrl);
        txtStatus.setText("Respaldo Web: " + YoutubeResolver.lastError);
    }
}
