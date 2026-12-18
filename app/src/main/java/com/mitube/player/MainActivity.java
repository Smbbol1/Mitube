package com.mitube.player;

import android.Manifest;
import android.content.Intent;
import android.os.*;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends AppCompatActivity {
    private MediaAdapter adapter;
    private ProgressBar progress;
    private View miniBar;
    private TextView txtMini;
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final List<MediaItemModel> currentList = new ArrayList<>();
    private long lastBack = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            Intent i = new Intent(this, CrashActivity.class);
            i.putExtra("error", android.util.Log.getStackTraceString(e));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            android.os.Process.killProcess(android.os.Process.myPid());
        });
        setContentView(R.layout.activity_main);
        progress = findViewById(R.id.progressBar);
        miniBar = findViewById(R.id.miniPlayerBar);
        txtMini = findViewById(R.id.txtMiniTitle);
        RecyclerView rv = findViewById(R.id.recyclerMedia);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MediaAdapter(new MediaAdapter.Listener() {
            @Override public void onClick(MediaItemModel m) { openPlayer(m); }
            @Override public void onFav(MediaItemModel m) {
                LocalRepository.toggleFav(MainActivity.this, m);
                Toast.makeText(MainActivity.this, "Guardado en Listas", Toast.LENGTH_SHORT).show();
            }
        });
        rv.setAdapter(adapter);
        requestMediaPerms();
        setupUi();
        handleIncomingIntent(getIntent());
    }

    private void showList(List<MediaItemModel> list) {
        currentList.clear();
        if (list != null) currentList.addAll(list);
        adapter.submit(currentList);
    }

    private void setupUi() {
        EditText edt = findViewById(R.id.edtSearch);
        edt.setOnEditorActionListener((v, act, ev) -> {
            if (act == EditorInfo.IME_ACTION_SEARCH) {
                searchOnline(edt.getText().toString().trim());
                return true;
            }
            return false;
        });
        findViewById(R.id.btnSettings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.tabYt).setOnClickListener(v -> searchOnline(edt.getText().toString().trim().isEmpty() ? "musica sin copyright" : edt.getText().toString().trim()));
        findViewById(R.id.tabVid).setOnClickListener(v -> loadLocal(false));
        findViewById(R.id.tabMus).setOnClickListener(v -> loadLocal(true));
        findViewById(R.id.tabFav).setOnClickListener(v -> showList(LocalRepository.getFavs(this)));
        findViewById(R.id.btnMiniPlay).setOnClickListener(v -> {
            if (PlaybackService.sharedPlayer != null) {
                if (PlaybackService.sharedPlayer.isPlaying()) PlaybackService.sharedPlayer.pause();
                else PlaybackService.sharedPlayer.play();
            }
        });
        miniBar.setOnClickListener(v -> startActivity(new Intent(this, PlayerActivity.class)));
    }

    private void searchOnline(String q) {
        if (q.startsWith("http")) {
            MediaItemModel direct = new MediaItemModel("url", q, "Enlace directo", q, "", false, false);
            showList(Collections.singletonList(direct));
            openPlayer(direct);
            return;
        }
        progress.setVisibility(View.VISIBLE);
        pool.execute(() -> {
            List<MediaItemModel> res = YoutubeResolver.search(q);
            runOnUiThread(() -> {
                progress.setVisibility(View.GONE);
                showList(res);
                if (res.isEmpty() && !YoutubeResolver.lastError.isEmpty()) Toast.makeText(this, YoutubeResolver.lastError, Toast.LENGTH_LONG).show();
            });
        });
    }

    private void loadLocal(boolean audioOnly) {
        progress.setVisibility(View.VISIBLE);
        pool.execute(() -> {
            List<MediaItemModel> res = LocalRepository.scanLocal(this, audioOnly);
            runOnUiThread(() -> {
                progress.setVisibility(View.GONE);
                showList(res);
                if (res.isEmpty() && !YoutubeResolver.lastError.isEmpty()) Toast.makeText(this, YoutubeResolver.lastError, Toast.LENGTH_LONG).show();
            });
        });
    }

    private void openPlayer(MediaItemModel m) {
        PlaybackService.setQueue(currentList, m);
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("title", m.title);
        i.putExtra("url", m.streamUrl);
        i.putExtra("audio", m.isAudioOnly);
        startActivity(i);
    }

    private void handleIncomingIntent(Intent i) {
        if (i != null && i.getDataString() != null) {
            MediaItemModel ext = new MediaItemModel("ext", i.getDataString(), "Externo", i.getDataString(), "", false, false);
            showList(Collections.singletonList(ext));
            openPlayer(ext);
        } else {
            searchOnline("");
        }
    }

    private void requestMediaPerms() {
        List<String> p = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33) {
            p.add(Manifest.permission.READ_MEDIA_VIDEO);
            p.add(Manifest.permission.READ_MEDIA_AUDIO);
            p.add(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            p.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        ActivityCompat.requestPermissions(this, p.toArray(new String[0]), 10);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (PlaybackService.sharedPlayer != null && PlaybackService.sharedPlayer.getMediaItemCount() > 0) {
            miniBar.setVisibility(View.VISIBLE);
            txtMini.setText("En reproduccion (Toca para abrir)");
        }
    }

    @Override
    public void onBackPressed() {
        if (AppConfig.confirmExit(this) && System.currentTimeMillis() - lastBack > 2000) {
            lastBack = System.currentTimeMillis();
            Toast.makeText(this, "Presiona atras de nuevo para salir", Toast.LENGTH_SHORT).show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }
}
