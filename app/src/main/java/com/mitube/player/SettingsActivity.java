package com.mitube.player;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
public class SettingsActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_settings);
        bind(R.id.swAudioFocus, "audio_focus", true);
        bind(R.id.swAutoBg, "auto_bg", true);
        bind(R.id.swThumbs, "load_thumbs", true);
        bind(R.id.swDataSaver, "data_saver", false);
        bind(R.id.swConfirmExit, "confirm_exit", true);
        findViewById(R.id.btnClearCache).setOnClickListener(v -> {
            AppConfig.THUMB_CACHE.evictAll();
            Toast.makeText(this, "Cache liberada (Manten pulsado para Auditor)", Toast.LENGTH_SHORT).show();
        }); findViewById(R.id.btnClearCache).setOnLongClickListener(v -> { startActivity(new android.content.Intent(this, CrashActivity.class).putExtra("error", AppConfig.getAuditReport(this))); return true; });
    }
    private void bind(int id, String key, boolean def) {
        Switch sw = findViewById(id);
        sw.setChecked(AppConfig.prefs(this).getBoolean(key, def));
        sw.setOnCheckedChangeListener((v, chk) -> AppConfig.prefs(this).edit().putBoolean(key, chk).apply());
    }
}
