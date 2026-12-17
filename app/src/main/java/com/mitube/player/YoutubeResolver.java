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
        String vd = "";
        try {
            JSONObject vcl = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20260301.01.00");
            JSONObject vres = new JSONObject(postJson("https://youtube.com", new JSONObject().put("context", new JSONObject().put("client", vcl)).toString(), "Mozilla/5.0"));
            JSONObject rc = vres.optJSONObject("responseContext");
            if (rc != null) vd = rc.optString("visitorData", "");
        } catch (Exception ignored) {}
        String api = "https://youtube.com";
        String[][] cls = {
            {
        StringBuilder err = new StringBuilder();
        String vd = "";
        try {
            JSONObject vcl = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20260301.01.00");
            JSONObject vres = new JSONObject(postJson("https://youtube.com", new JSONObject().put("context", new JSONObject().put("client", vcl)).toString(), "Mozilla/5.0"));
            JSONObject rc = vres.optJSONObject("responseContext");
            if (rc != null) vd = rc.optString("visitorData", "");
        } catch (Exception ignored) {}
        String api = "https://youtube.com";
        String[][] cls = {
            {"A:ANDROID_VR", "ANDROID_VR", "1.71.26", "com.google.android.apps.youtube.vr.oculus/1.71.26 (Linux; U; Android 14; eureka-user Build/UP1A.231005.007.A1) gzip"},
            {"B:TESTSUITE", "ANDROID_TESTSUITE", "1.9", "com.google.android.youtube/1.9 (Linux; U; Android 11; GB) gzip"},
            {"C:IOS", "IOS", "20.10.4", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)"},
            {"D:TV_EMBED", "TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0", "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"}
        };
        for (String[] c : cls) {
            try {
                JSONObject cl = new JSONObject().put("clientName", c[1]).put("clientVersion", c[2]).put("hl", "es").put("gl", "BO");
                if (!vd.isEmpty()) cl.put("visitorData", vd);
                if (c[1].equals("ANDROID_VR")) cl.put("deviceMake", "Oculus").put("deviceModel", "Quest 3").put("osName", "Android").put("osVersion", "14").put("androidSdkVersion", 34);
                else if (c[1].equals("ANDROID_TESTSUITE")) cl.put("androidSdkVersion", 30);
                JSONObject ctx = new JSONObject().put("client", cl);
                if (c[1].contains("EMBEDDED")) ctx.put("thirdParty", new JSONObject().put("embedUrl", "https://youtube.com"));
                JSONObject body = new JSONObject().put("context", ctx).put("videoId", videoId).put("contentCheckOk", true).put("racyCheckOk", true);
                JSONObject root = new JSONObject(postJson(api, body.toString(), c[3]));
                JSONObject ps = root.optJSONObject("playabilityStatus");
                if (ps != null && !"OK".equals(ps.optString("status"))) { err.append(c[0]).append("=").append(ps.optString("status")).append(";"); continue; }
                JSONObject sd = root.optJSONObject("streamingData");
                if (sd != null) {
                    if (!audioOnly) {
                        JSONArray fmts = sd.optJSONArray("formats");
                        if (fmts != null) for (int k = fmts.length() - 1; k >= 0; k--) {
                            JSONObject f = fmts.optJSONObject(k);
                            if (f != null && f.optString("mimeType").startsWith("video/mp4") && !f.optString("url").isEmpty()) return f.optString("url");
                        }
                    }
                    JSONArray af2 = sd.optJSONArray("adaptiveFormats");
                    if (af2 != null) for (int k = 0; k < af2.length(); k++) {
                        JSONObject f = af2.optJSONObject(k);
                        if (f != null && f.optString("mimeType").startsWith("audio/") && !f.optString("url").isEmpty()) return f.optString("url");
                    }
                }
                err.append(c[0]).append(":no_url;");
            } catch (Exception e) { err.append(c[0]).append(":").append(e.getClass().getSimpleName()).append(";"); }
        }
        lastError = err.toString();
        return "";
    }
            {"B:TESTSUITE", "ANDROID_TESTSUITE", "1.9", "com.google.android.youtube/1.9 (Linux; U; Android 11; GB) gzip"},
            {"C:IOS", "IOS", "20.10.4", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)"},
            {"D:TV_EMBED", "TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0", "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"}
        };
        for (String[] c : cls) {
            try {
                JSONObject cl = new JSONObject().put("clientName", c[1]).put("clientVersion", c[2]).put("hl", "es").put("gl", "BO");
                if (!vd.isEmpty()) cl.put("visitorData", vd);
                if (c[1].equals("ANDROID_VR")) cl.put("deviceMake", "Oculus").put("deviceModel", "Quest 3").put("osName", "Android").put("osVersion", "14").put("androidSdkVersion", 34);
                else if (c[1].equals("ANDROID_TESTSUITE")) cl.put("androidSdkVersion", 30);
                JSONObject ctx = new JSONObject().put("client", cl);
                if (c[1].contains("EMBEDDED")) ctx.put("thirdParty", new JSONObject().put("embedUrl", "https://youtube.com"));
                JSONObject body = new JSONObject().put("context", ctx).put("videoId", videoId).put("contentCheckOk", true).put("racyCheckOk", true);
                JSONObject root = new JSONObject(postJson(api, body.toString(), c[3]));
                JSONObject ps = root.optJSONObject("playabilityStatus");
                if (ps != null && !"OK".equals(ps.optString("status"))) { err.append(c[0]).append("=").append(ps.optString("status")).append(";"); continue; }
                JSONObject sd = root.optJSONObject("streamingData");
                if (sd != null) {
                    if (!audioOnly) {
                        JSONArray fmts = sd.optJSONArray("formats");
                        if (fmts != null) for (int k = fmts.length() - 1; k >= 0; k--) {
                            JSONObject f = fmts.optJSONObject(k);
                            if (f != null && f.optString("mimeType").startsWith("video/mp4") && !f.optString("url").isEmpty()) return f.optString("url");
                        }
                    }
                    JSONArray af2 = sd.optJSONArray("adaptiveFormats");
                    if (af2 != null) for (int k = 0; k < af2.length(); k++) {
                        JSONObject f = af2.optJSONObject(k);
                        if (f != null && f.optString("mimeType").startsWith("audio/") && !f.optString("url").isEmpty()) return f.optString("url");
                    }
                }
                err.append(c[0]).append(":no_url;");
            } catch (Exception e) { err.append(c[0]).append(":").append(e.getClass().getSimpleName()).append(";"); }
        }
        lastError = err.toString();
        return "";
    }
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final String[] found = {""};
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            try {
                android.webkit.WebView wv = new android.webkit.WebView(ctx.getApplicationContext());
                wv.getSettings().setJavaScriptEnabled(true);
                wv.getSettings().setDomStorageEnabled(true);
                wv.getSettings().setMediaPlaybackRequiresUserGesture(false);
                wv.setWebViewClient(new android.webkit.WebViewClient() {
                    @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v, android.webkit.WebResourceRequest req) {
                        String u = req.getUrl().toString();
                        if (u.contains("googlevideo.com/videoplayback") && found[0].isEmpty()) {
                            found[0] = u.replaceAll("&range=[^&]*", "");
                            latch.countDown();
                        }
                        return super.shouldInterceptRequest(v, req);
                    }
                    @Override public void onPageFinished(android.webkit.WebView v, String url) {
                        v.evaluateJavascript("document.querySelector('button.ytp-large-play-button')?.click();", null);
                    }
                });
                wv.loadUrl("https://www.youtube.com/embed/" + videoId + "?autoplay=1&playsinline=1");
            } catch (Exception e) { lastError += "D:WV=" + e.getMessage(); latch.countDown(); }
        });
        try { latch.await(12, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception ignored) {}
        return found[0];
    }
}
