package com.mitube.player;
import android.content.*;
import android.graphics.Bitmap;
import android.util.LruCache;
public class AppConfig {
    public static final LruCache<String, Bitmap> THUMB_CACHE = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap v) { return v.getByteCount(); }
    };
    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("mitube_prefs", Context.MODE_PRIVATE);
    }
    public static boolean audioFocus(Context c) { return prefs(c).getBoolean("audio_focus", true); }
    public static boolean autoBg(Context c) { return prefs(c).getBoolean("auto_bg", true); }
    public static boolean loadThumbs(Context c) { return prefs(c).getBoolean("load_thumbs", true); }
    public static boolean dataSaver(Context c) { return prefs(c).getBoolean("data_saver", false); }
    public static boolean confirmExit(Context c) { return prefs(c).getBoolean("confirm_exit", true); }
    public static void logError(Context c, String tag, String msg, Throwable t) { try { String st = t != null ? android.util.Log.getStackTraceString(t) : ""; String ts = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date()); String entry = "[" + ts + "] [" + tag + "] " + msg + (st.isEmpty() ? "" : "\n" + st) + "\n---\n"; String prev = prefs(c).getString("audit_log", ""); String combined = entry + prev; if (combined.length() > 14000) combined = combined.substring(0, 14000); prefs(c).edit().putString("audit_log", combined).apply(); } catch (Exception ignored) {} }
    public static String getAuditReport(Context c) { String net = "DESCONOCIDA"; try { android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE); android.net.NetworkInfo ni = cm != null ? cm.getActiveNetworkInfo() : null; net = (ni != null && ni.isConnected()) ? ni.getTypeName() : "SIN_RED"; } catch (Exception ignored) {} String head = "=== MITUBE AUDITOR FORENSE ===\nDispositivo: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + " (SDK " + android.os.Build.VERSION.SDK_INT + ")\nRed activa: " + net + "\n\n"; String logs = prefs(c).getString("audit_log", ""); return head + (logs.isEmpty() ? "Sin errores registrados." : logs); }
    public static void clearAudit(Context c) { prefs(c).edit().remove("audit_log").apply(); }
    public static void initAuditor(Context c) { final Context app = c.getApplicationContext(); Thread.setDefaultUncaughtExceptionHandler((t, e) -> { logError(app, "CRASH", e.getMessage(), e); Intent i = new Intent(app, CrashActivity.class).putExtra("error", getAuditReport(app)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); app.startActivity(i); android.os.Process.killProcess(android.os.Process.myPid()); }); }
}
