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
}
