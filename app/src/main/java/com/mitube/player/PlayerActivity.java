package com.mitube.player;
import android.content.ComponentName;
import androidx.media3.common.MediaMetadata;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.*;
import android.util.Rational;
import android.view.View;
import android.webkit.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.*;
import androidx.media3.ui.PlayerView;
import java.util.concurrent.Executors;
public class PlayerActivity extends AppCompatActivity {
    private PlayerView playerView;
    private WebView ytWebView;
    private TextView txtStatus;
    private boolean bgAudioMode = false;
    private float speed = 1.0f;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable sleepTask;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); AppConfig.initAuditor(this);
        setContentView(R.layout.activity_player);
        playerView = findViewById(R.id.playerView);
        ytWebView = findViewById(R.id.ytWebView);
        setupYtWebView();
        txtStatus = findViewById(R.id.txtPlayerStatus);
        TextView txtTitle = findViewById(R.id.txtPlayerTitle);
        final String mediaTitle = getIntent().getStringExtra("title") != null ? getIntent().getStringExtra("title") : "Mitube";
        String title = mediaTitle;
        String url = getIntent().getStringExtra("url");
        boolean audioOnly = getIntent().getBooleanExtra("audio", false);
        txtTitle.setText(title != null ? title : "Reproduciendo");
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 99);
        androidx.core.content.ContextCompat.startForegroundService(this, new Intent(this, PlaybackService.class));
        new MediaController.Builder(this, new SessionToken(this, new ComponentName(this, PlaybackService.class))).buildAsync();
        handler.postDelayed(() -> initPlayback(url, audioOnly), 250);
        setupButtons(); txtStatus.setOnClickListener(v -> startActivity(new Intent(this, CrashActivity.class).putExtra("error", AppConfig.getAuditReport(this))));
    }
    private void initPlayback(String url, boolean audioOnly) {
        if (PlaybackService.sharedPlayer == null || url == null) return;
        playerView.setPlayer(PlaybackService.sharedPlayer);
        bgAudioMode = audioOnly;
        PlaybackService.setVideoTrackEnabled(!audioOnly);
        txtStatus.setText(audioOnly ? "Modo Solo Audio (Ahorro Bateria)" : "Cargando flujo...");
        Executors.newSingleThreadExecutor().execute(() -> {
            String tempUrl = url; if (url.startsWith("yt://")) { String vid = url.substring(5); runOnUiThread(() -> loadYoutubeEmbed(vid)); return; }
        final String finalUrl = tempUrl;
            runOnUiThread(() -> {
                if (finalUrl == null || finalUrl.isEmpty()) { AppConfig.logError(this, "YOUTUBE", "VideoID=" + url + " | " + YoutubeResolver.lastError, null); txtStatus.setText("Error (Toca para ver informe): " + YoutubeResolver.lastError); return; }
                final String t = getIntent().getStringExtra("title");
                PlaybackService.applyDynamicUserAgent(YoutubeResolver.lastUserAgent);
PlaybackService.applyDynamicUserAgent(YoutubeResolver.lastUserAgent);
PlaybackService.sharedPlayer.setMediaItem(new MediaItem.Builder().setUri(Uri.parse(finalUrl)).setMediaMetadata(new MediaMetadata.Builder().setTitle(t != null && !t.isEmpty() ? t : "Mitube").setArtist("Mitube Player").build()).build());
                PlaybackService.sharedPlayer.addListener(new Player.Listener() { @Override public void onPlayerError(PlaybackException err) { AppConfig.logError(PlayerActivity.this, "EXOPLAYER", err.getErrorCodeName() + ": " + err.getMessage() + "\nCliente resuelto: " + YoutubeResolver.lastClientUsed + "\nUser-Agent activo: " + YoutubeResolver.lastUserAgent + "\nTraza previa:\n" + YoutubeResolver.lastError, err); txtStatus.setText("Error ExoPlayer (Toca para informe)"); } }); PlaybackService.sharedPlayer.prepare();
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
        findViewById(R.id.btnYtLogin).setOnClickListener(v -> { playerView.setVisibility(View.GONE); ytWebView.setVisibility(View.VISIBLE); ytWebView.loadUrl("https://m."+"youtube.com"); txtStatus.setText("Inicia sesion y vuelve a abrir tu video"); });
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
            if (bgAudioMode || AppConfig.autoBg(this)) PlaybackService.setVideoTrackEnabled(false);
            else if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.pause();
        }
    }
    @Override protected void onStart() {
        super.onStart();
        if (PlaybackService.sharedPlayer != null && !bgAudioMode) { PlaybackService.setVideoTrackEnabled(true); playerView.setPlayer(PlaybackService.sharedPlayer); }
    }

    private void setupYtWebView() { WebSettings ws = ytWebView.getSettings(); ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true); ws.setMediaPlaybackRequiresUserGesture(false); CookieManager cm = CookieManager.getInstance(); cm.setAcceptCookie(true); cm.setAcceptThirdPartyCookies(ytWebView, true); ytWebView.setWebChromeClient(new WebChromeClient()); ytWebView.setWebViewClient(new WebViewClient() { @Override public void onPageFinished(WebView v, String u) { CookieManager.getInstance().flush(); } }); }
    private void loadYoutubeEmbed(String vid) { if (PlaybackService.sharedPlayer != null) PlaybackService.sharedPlayer.pause(); playerView.setVisibility(View.GONE); ytWebView.setVisibility(View.VISIBLE); ytWebView.loadUrl(new Uri.Builder().scheme("https").authority("www."+"youtube.com").appendPath("embed").appendPath(vid).appendQueryParameter("autoplay","1").appendQueryParameter("playsinline","1").build().toString()); txtStatus.setText("Reproductor YouTube Web"); }
}
