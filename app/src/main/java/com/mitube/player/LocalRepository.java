package com.mitube.player;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import org.json.*;
import java.util.*;
public class LocalRepository {
    public static List<MediaItemModel> scanLocal(Context ctx, boolean audioOnly) {
        List<MediaItemModel> list = new ArrayList<>();
        Uri uri = audioOnly ? MediaStore.Audio.Media.EXTERNAL_CONTENT_URI : MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] proj = audioOnly ? new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST}
                                  : new String[]{MediaStore.Video.Media._ID, MediaStore.Video.Media.TITLE, MediaStore.Video.Media.DURATION};
        try (Cursor c = ctx.getContentResolver().query(uri, proj, null, null, MediaStore.MediaColumns.DATE_ADDED + " DESC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    String title = c.getString(1);
                    String meta = audioOnly ? c.getString(2) : (c.getLong(2)/1000) + " seg";
                    Uri itemUri = ContentUris.withAppendedId(uri, id);
                    list.add(new MediaItemModel(String.valueOf(id), title != null ? title : "Archivo", meta != null ? meta : "Local", itemUri.toString(), "", true, audioOnly));
                }
            }
        } catch (Exception ignored) {}
        return list;
    }
    public static void toggleFav(Context ctx, MediaItemModel m) {
        try {
            JSONArray arr = new JSONArray(AppConfig.prefs(ctx).getString("favs", "[]"));
            JSONArray next = new JSONArray();
            boolean removed = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (o.optString("url").equals(m.streamUrl)) { removed = true; continue; }
                next.put(o);
            }
            if (!removed) {
                JSONObject o = new JSONObject();
                o.put("id", m.id); o.put("title", m.title); o.put("sub", m.subtitle);
                o.put("url", m.streamUrl); o.put("thumb", m.thumbUrl);
                o.put("local", m.isLocal); o.put("audio", m.isAudioOnly);
                next.put(o);
            }
            AppConfig.prefs(ctx).edit().putString("favs", next.toString()).apply();
        } catch (Exception ignored) {}
    }
    public static List<MediaItemModel> getFavs(Context ctx) {
        List<MediaItemModel> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(AppConfig.prefs(ctx).getString("favs", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new MediaItemModel(o.optString("id"), o.optString("title"), o.optString("sub"), o.optString("url"), o.optString("thumb"), o.optBoolean("local"), o.optBoolean("audio")));
            }
        } catch (Exception ignored) {}
        return list;
    }
}
