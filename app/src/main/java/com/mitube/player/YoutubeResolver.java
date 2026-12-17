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
    public static String resolveStream(String videoId, boolean audioOnly, boolean dataSaver) { StringBuilder err = new StringBuilder(); String[][] cls = {{"ANDROID_VR","1.65.10","com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip","Oculus","Quest 3","Android","12L"},{"TVHTML5_SIMPLY_EMBEDDED_PLAYER","2.0","Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version","","","",""}}; for (String[] c : cls) { try { JSONObject cl = new JSONObject().put("clientName", c[0]).put("clientVersion", c[1]).put("hl", "es").put("gl", "BO"); if (!c[3].isEmpty()) cl.put("deviceMake", c[3]).put("deviceModel", c[4]).put("osName", c[5]).put("osVersion", c[6]).put("androidSdkVersion", 32); JSONObject ctx = new JSONObject().put("client", cl); if (c[0].contains("EMBEDDED")) ctx.put("thirdParty", new JSONObject().put("embedUrl", "https://youtube.com")); JSONObject body = new JSONObject().put("context", ctx).put("videoId", videoId).put("contentCheckOk", true).put("racyCheckOk", true); JSONObject root = new JSONObject(postJson("https://youtube.com/youtubei/v1/player?prettyPrint=false", body.toString(), c[2])); JSONObject ps = root.optJSONObject("playabilityStatus"); if (ps != null && !"OK".equals(ps.optString("status"))) { err.append(c[0]).append(": ").append(ps.optString("status")).append(" - ").append(ps.optString("reason")).append(" | "); continue; } JSONObject sd = root.optJSONObject("streamingData"); if (sd == null) { err.append(c[0]).append(": sin streamingData | "); continue; } if (audioOnly) { JSONArray af = sd.optJSONArray("adaptiveFormats"); if (af != null) for (int i = af.length()-1; i >= 0; i--) { JSONObject f = af.optJSONObject(i); if (f != null && f.optString("mimeType").startsWith("audio/") && !f.optString("url").isEmpty()) return f.getString("url"); } } String hls = sd.optString("hlsManifestUrl", ""); if (!hls.isEmpty()) return hls; JSONArray fmts = sd.optJSONArray("formats"); if (fmts != null) { String fb = ""; for (int i = 0; i < fmts.length(); i++) { JSONObject f = fmts.optJSONObject(i); if (f == null) continue; String u = f.optString("url", ""); if (!u.isEmpty()) { if (fb.isEmpty()) fb = u; if (dataSaver && f.optString("qualityLabel").contains("360")) return u; } } if (!fb.isEmpty()) return fb; } err.append(c[0]).append(": formatos sin url directa (cipher) | "); } catch (Exception e) { err.append(c[0]).append(": ").append(e.getClass().getSimpleName()).append(" - ").append(e.getMessage()).append(" | "); } } lastError = err.toString(); return ""; } }