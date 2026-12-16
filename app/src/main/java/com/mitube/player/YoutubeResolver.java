package com.mitube.player;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
public class YoutubeResolver {
    private static final String[] INSTANCES = {
        "https://kavin.rocks",
        "https://adminforge.de",
        "https://private.coffee",
        "https://nosebs.ru"
    };
    private static String httpGet(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        c.setConnectTimeout(6000); c.setReadTimeout(6000);
        BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()));
        StringBuilder sb = new StringBuilder(); String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close(); return sb.toString();
    }
    public static List<MediaItemModel> search(String query) {
        List<MediaItemModel> out = new ArrayList<>();
        for (String base : INSTANCES) {
            try {
                String q = URLEncoder.encode(query, "UTF-8");
                JSONObject root = new JSONObject(httpGet(base + "/search?q=" + q + "&filter=videos"));
                JSONArray items = root.getJSONArray("items");
                for (int i = 0; i < items.length(); i++) {
                    JSONObject it = items.getJSONObject(i);
                    String url = it.optString("url", "");
                    if (!url.contains("/watch?v=")) continue;
                    String vid = url.substring(url.indexOf("v=") + 2);
                    out.add(new MediaItemModel(vid, it.optString("title"), it.optString("uploaderName"), "yt://" + vid, it.optString("thumbnail"), false, false));
                }
                if (!out.isEmpty()) return out;
            } catch (Exception ignored) {}
        }
        return out;
    }
    public static String resolveStream(String videoId, boolean audioOnly, boolean dataSaver) {
        for (String base : INSTANCES) {
            try {
                JSONObject root = new JSONObject(httpGet(base + "/streams/" + videoId));
                if (audioOnly) {
                    JSONArray audios = root.optJSONArray("audioStreams");
                    if (audios != null && audios.length() > 0) return audios.getJSONObject(0).getString("url");
                }
                String hls = root.optString("hls", "");
                if (!hls.isEmpty() && !dataSaver) return hls;
                JSONArray videos = root.optJSONArray("videoStreams");
                if (videos != null) {
                    String fallback = "";
                    for (int i = 0; i < videos.length(); i++) {
                        JSONObject v = videos.getJSONObject(i);
                        if (v.optBoolean("videoOnly")) continue;
                        String u = v.optString("url", "");
                        if (u.isEmpty()) continue;
                        fallback = u;
                        if (dataSaver && v.optString("quality").contains("360")) return u;
                    }
                    if (!fallback.isEmpty()) return fallback;
                }
            } catch (Exception ignored) {}
        }
        return "";
    }
}
