package com.mitube.player;
import org.json.*;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;
public class YoutubeResolver {
    public static volatile String lastError = "";
    private static String postJson(String u, String body, String ua) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setRequestMethod("POST"); c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        c.setRequestProperty("User-Agent", ua); c.setRequestProperty("Origin", "https://www."+"youtube.com"); c.setRequestProperty("X-YouTube-Client-Name", "1");
        c.setConnectTimeout(8000); c.setReadTimeout(8000);
        try (OutputStream os = c.getOutputStream()) { os.write(body.getBytes(StandardCharsets.UTF_8)); }
        InputStream is = c.getResponseCode() < 400 ? c.getInputStream() : c.getErrorStream();
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(); String l;
        while ((l = br.readLine()) != null) sb.append(l);
        br.close(); return sb.toString();
    }
    public static List<MediaItemModel> search(String query) {
        List<MediaItemModel> out = new ArrayList<>(); lastError = "";
        try {
            String q = (query == null || query.trim().isEmpty()) ? "musica tendencias" : query.trim();
            String body = new JSONObject().put("context", new JSONObject().put("client", new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20261201.01.00").put("hl", "es"))).put("query", q).toString();
            String raw = postJson("https://www."+"youtube.com"+"/youtubei/v1/search?prettyPrint=false", body, "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
            findVideos(new JSONObject(raw), out, new HashSet<>());
            if (out.isEmpty()) lastError = "Sin resultados para: " + q;
        } catch (Exception e) { lastError = "Error red: " + e.getMessage(); }
        return out;
    }
    private static void findVideos(Object node, List<MediaItemModel> out, Set<String> seen) {
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            if (o.has("videoRenderer")) {
                JSONObject v = o.optJSONObject("videoRenderer");
                String id = v.optString("videoId", "");
                if (!id.isEmpty() && seen.add(id)) {
                    String title = readText(v.optJSONObject("title"));
                    String ch = readText(v.optJSONObject("ownerText"));
                    String dur = readText(v.optJSONObject("lengthText"));
                    String sub = (ch.isEmpty() ? "YouTube" : ch) + (dur.isEmpty() ? "" : " - " + dur);
                    out.add(new MediaItemModel(id, title.isEmpty() ? id : title, sub, "yt://" + id, new android.net.Uri.Builder().scheme("https").authority("i."+"ytimg.com").appendPath("vi").appendPath(id).appendPath("hqdefault.jpg").build().toString(), false, false));
                }
            }
            Iterator<String> keys = o.keys();
            while (keys.hasNext()) findVideos(o.opt(keys.next()), out, seen);
        } else if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) findVideos(a.opt(i), out, seen);
        }
    }
    private static String readText(JSONObject o) {
        if (o == null) return "";
        if (o.has("simpleText")) return o.optString("simpleText", "");
        JSONArray runs = o.optJSONArray("runs");
        if (runs == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) sb.append(runs.optJSONObject(i).optString("text", ""));
        return sb.toString();
    }
    public static String resolveStream(String videoId, boolean audioOnly, boolean dataSaver) {
        StringBuilder err = new StringBuilder();
        String api = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false";
        String[][] cls = {
            {"A:ANDROID_VR", "ANDROID_VR", "1.65.10", "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip", "Oculus", "Quest 3", "Android", "12L"},
            {"B:IOS", "IOS", "19.45.4", "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1 like Mac OS X)", "Apple", "iPhone16,2", "iOS", "18.1"},
            {"C:TV_EMBED", "TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0", "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version", "", "", "", ""},
            {"D:TESTSUITE", "ANDROID_TESTSUITE", "1.9", "com.google.android.youtube/1.9 (Linux; U; Android 11) gzip", "", "", "", ""}
        };
        for (String[] c : cls) {
            try {
                JSONObject cl = new JSONObject().put("clientName", c[1]).put("clientVersion", c[2]).put("hl", "es").put("gl", "BO");
                if (!c[4].isEmpty()) cl.put("deviceMake", c[4]).put("deviceModel", c[5]).put("osName", c[6]).put("osVersion", c[7]);
                JSONObject ctx = new JSONObject().put("client", cl);
                if (c[1].contains("EMBEDDED")) ctx.put("thirdParty", new JSONObject().put("embedUrl", "https://www.youtube.com/"));
                JSONObject body = new JSONObject().put("context", ctx).put("videoId", videoId).put("contentCheckOk", true).put("racyCheckOk", true);
                JSONObject root = new JSONObject(postJson(api, body.toString(), c[3]));
                JSONObject ps = root.optJSONObject("playabilityStatus");
                if (ps != null && !"OK".equals(ps.optString("status"))) { err.append(c[0]).append("=").append(ps.optString("status")).append(";"); continue; }
                String u = pickYtStream(root.optJSONObject("streamingData"), audioOnly, dataSaver);
                if (!u.isEmpty()) return u;
                err.append(c[0]).append("=no_url;");
            } catch (Exception e) { err.append(c[0]).append("=").append(e.getClass().getSimpleName()).append(";"); }
        }
        String ef = resolveFallbacks(videoId, audioOnly, err);
        if (!ef.isEmpty()) return ef;
        lastError = err.toString();
        return "";
    }
    private static String pickYtStream(JSONObject sd, boolean audioOnly, boolean dataSaver) {
        if (sd == null) return "";
        if (audioOnly) {
            JSONArray af = sd.optJSONArray("adaptiveFormats");
            if (af != null) for (int i = af.length()-1; i >= 0; i--) { JSONObject f = af.optJSONObject(i); if (f != null && f.optString("mimeType").startsWith("audio/") && !f.optString("url").isEmpty()) return f.optString("url"); }
        }
        String hls = sd.optString("hlsManifestUrl", "");
        if (!hls.isEmpty()) return hls;
        JSONArray af2 = sd.optJSONArray("adaptiveFormats"); if (af2 != null) { for (int i = 0; i < af2.length(); i++) { JSONObject f = af2.optJSONObject(i); if (f != null && f.optString("mimeType").startsWith("video/mp4") && !f.optString("url").isEmpty()) return f.getString("url"); } } JSONArray fmts = sd.optJSONArray("formats");
        if (fmts != null) {
            String fb = "";
            for (int i = 0; i < fmts.length(); i++) { JSONObject f = fmts.optJSONObject(i); if (f == null) continue; String u = f.optString("url", ""); if (!u.isEmpty()) { if (fb.isEmpty()) fb = u; if (dataSaver && f.optString("qualityLabel").contains("360")) return u; } }
            return fb;
        }
        return "";
    }
    private static String resolveFallbacks(String id, boolean audioOnly, StringBuilder err) {
        String[] piped = {"pipedapi.kavin.rocks", "api.piped.private.coffee"};
        for (String host : piped) {
            try {
                JSONObject r = new JSONObject(httpGet("https://" + host + "/streams/" + id));
                if (!audioOnly && !r.optString("hls", "").isEmpty()) return r.optString("hls");
                JSONArray arr = r.optJSONArray(audioOnly ? "audioStreams" : "videoStreams");
                if (arr != null) for (int i = 0; i < arr.length(); i++) { String u = arr.getJSONObject(i).optString("url", ""); if (!u.isEmpty()) return u; }
                err.append("E:").append(host).append("=empty;");
            } catch (Exception e) { err.append("E:").append(host).append("=").append(e.getClass().getSimpleName()).append(";"); }
        }
        String[] inv = {"inv.nadeko.net", "iv.datura.network"};
        for (String host : inv) {
            try {
                JSONObject r = new JSONObject(httpGet("https://" + host + "/api/v1/videos/" + id));
                if (!audioOnly && !r.optString("hlsUrl", "").isEmpty()) return r.optString("hlsUrl");
                JSONArray arr = r.optJSONArray("formatStreams");
                if (arr != null && arr.length() > 0) { String u = arr.getJSONObject(0).optString("url", ""); if (!u.isEmpty()) return u; }
                err.append("F:").append(host).append("=empty;");
            } catch (Exception e) { err.append("F:").append(host).append("=").append(e.getClass().getSimpleName()).append(";"); }
        }
        return "";
    }
    private static String httpGet(String u) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; SM-T225) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"); c.setRequestProperty("Accept", "application/json");
        c.setConnectTimeout(6000); c.setReadTimeout(6000);
        java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream()));
        StringBuilder sb = new StringBuilder(); String l;
        while ((l = br.readLine()) != null) sb.append(l);
        br.close(); return sb.toString();
    }
}
