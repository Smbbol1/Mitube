package com.mitube.player;
import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
public class CrashActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_crash);
        String err = getIntent().getStringExtra("error");
        if (err == null) err = "Error desconocido";
        ((TextView) findViewById(R.id.tvErrorDetail)).setText(err);
        final String copyText = err;
        findViewById(R.id.btnCopyError).setOnClickListener(v -> {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("error", copyText));
            Toast.makeText(this, "Copiado", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnRestartApp).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        });
    }
}
