package com.mitube.player;
import org.json.*;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;
public class YoutubeResolver {
    public static volatile String lastError = "";
    public static volatile String lastUserAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    public static volatile String lastClientUsed = "NONE";
    public static volatile String lastCookie = "";
    public static volatile String lastReferer = "";
    private static volatile ServerSocket activeProxy;
    public static String startLocalProxy(final String targetUrl, final String ua, final String cookie, final String referer) {
        try {
            if (activeProxy != null && !activeProxy.isClosed()) { try { activeProxy.close(); } catch (Exception ignored) {} }
            final ServerSocket ss = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
            activeProxy = ss;
            int port = ss.getLocalPort();
            Thread t = new Thread(() -> {
                while (!ss.isClosed()) {
                    try {
                        final Socket client = ss.accept();
                        new Thread(() -> {
                            try (Socket c = client; InputStream cin = c.getInputStream(); OutputStream cout = c.getOutputStream()) {
                                BufferedReader br = new BufferedReader(new InputStreamReader(cin, StandardCharsets.UTF_8));
                                String line = br.readLine();
                                if (line == null) return;
                                String range = null; String h;
                                while ((h = br.readLine()) != null && !h.isEmpty()) {
                                    if (h.toLowerCase(Locale.ROOT).startsWith("range:")) range = h.substring(6).trim();
                                }
                                HttpURLConnection conn = (HttpURLConnection) new URL(targetUrl).openConnection();
                                conn.setRequestMethod("GET");
                                conn.setRequestProperty("User-Agent", ua);
                                if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
                                if (referer != null && !referer.isEmpty()) { conn.setRequestProperty("Referer", referer); conn.setRequestProperty("Origin", "https://youtube.com"); }
                                if (range != null) conn.setRequestProperty("Range", range);
                                conn.setConnectTimeout(10000); conn.setReadTimeout(15000);
                                int code = conn.getResponseCode();
                                if (code >= 400) {
                                    lastError += "\n[PROXY_HTTP_" + code + "] client=" + lastClientUsed;
                                    cout.write(("HTTP/1.1 " + code + " Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                                    return;
                                }
                                String ct = conn.getContentType() != null ? conn.getContentType() : "video/mp4";
                                String cr = conn.getHeaderField("Content-Range");
                                String cl = conn.getHeaderField("Content-Length");
                                StringBuilder respH = new StringBuilder();
                                respH.append("HTTP/1.1 ").append(code).append(code == 206 ? " Partial Content\r\n" : " OK\r\n");
                                respH.append("Content-Type: ").append(ct).append("\r\n");
                                respH.append("Accept-Ranges: bytes\r\n");
                                if (cr != null) respH.append("Content-Range: ").append(cr).append("\r\n");
                                if (cl != null) respH.append("Content-Length: ").append(cl).append("\r\n");
                                respH.append("Connection: close\r\n\r\n");
                                cout.write(respH.toString().getBytes(StandardCharsets.UTF_8));
                                InputStream uin = conn.getInputStream();
                                byte[] buf = new byte[16384]; int n;
                                while ((n = uin.read(buf)) != -1) cout.write(buf, 0, n);
                                cout.flush(); uin.close(); conn.disconnect();
                            } catch (Exception ignored) {}
                        }).start();
                    } catch (Exception ignored) {}
                }
            });
            t.setDaemon(true); t.start();
            return "http://127.0.0.1:" + port + "/stream.mp4";
        } catch (Exception e) {
            lastError += "\n[PROXY_ERR] " + e.getMessage();
            return targetUrl;
        }
    }
    private static volatile ServerSocket activeProxy;
    public static String startLocalProxy(final String targetUrl, final String ua, final String cookie, final String referer) {
        try {
            if (activeProxy != null && !activeProxy.isClosed()) { try { activeProxy.close(); } catch (Exception ignored) {} }
            final ServerSocket ss = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
            activeProxy = ss;
            int port = ss.getLocalPort();
            Thread t = new Thread(() -> {
                while (!ss.isClosed()) {
                    try {
                        final Socket client = ss.accept();
                        new Thread(() -> {
                            try (Socket c = client; InputStream cin = c.getInputStream(); OutputStream cout = c.getOutputStream()) {
                                BufferedReader br = new BufferedReader(new InputStreamReader(cin, StandardCharsets.UTF_8));
                                String line = br.readLine();
                                if (line == null) return;
                                String range = null; String h;
                                while ((h = br.readLine()) != null && !h.isEmpty()) {
                                    if (h.toLowerCase(Locale.ROOT).startsWith("range:")) range = h.substring(6).trim();
                                }
                                HttpURLConnection conn = (HttpURLConnection) new URL(targetUrl).openConnection();
                                conn.setRequestMethod("GET");
                                conn.setRequestProperty("User-Agent", ua);
                                if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
                                if (referer != null && !referer.isEmpty()) { conn.setRequestProperty("Referer", referer); conn.setRequestProperty("Origin", "https://youtube.com"); }
                                if (range != null) conn.setRequestProperty("Range", range);
                                conn.setConnectTimeout(10000); conn.setReadTimeout(15000);
                                int code = conn.getResponseCode();
                                if (code >= 400) {
                                    lastError += "\n[PROXY_HTTP_" + code + "] client=" + lastClientUsed;
                                    cout.write(("HTTP/1.1 " + code + " Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                                    return;
                                }
                                String ct = conn.getContentType() != null ? conn.getContentType() : "video/mp4";
                                String cr = conn.getHeaderField("Content-Range");
                                String cl = conn.getHeaderField("Content-Length");
                                StringBuilder respH = new StringBuilder();
                                respH.append("HTTP/1.1 ").append(code).append(code == 206 ? " Partial Content\r\n" : " OK\r\n");
                                respH.append("Content-Type: ").append(ct).append("\r\n");
                                respH.append("Accept-Ranges: bytes\r\n");
                                if (cr != null) respH.append("Content-Range: ").append(cr).append("\r\n");
                                if (cl != null) respH.append("Content-Length: ").append(cl).append("\r\n");
                                respH.append("Connection: close\r\n\r\n");
                                cout.write(respH.toString().getBytes(StandardCharsets.UTF_8));
                                InputStream uin = conn.getInputStream();
                                byte[] buf = new byte[16384]; int n;
                                while ((n = uin.read(buf)) != -1) cout.write(buf, 0, n);
                                cout.flush(); uin.close(); conn.disconnect();
                            } catch (Exception ignored) {}
                        }).start();
                    } catch (Exception ignored) {}
                }
            });
            t.setDaemon(true); t.start();
            return new android.net.Uri.Builder().scheme("http").encodedAuthority("127.0.0.1:" + port).appendPath("stream.mp4").build().toString();
        } catch (Exception e) {
            lastError += "\n[PROXY_ERR] " + e.getMessage();
            return targetUrl;
        }
    }
    private static int checkStreamStatus(String u, String ua) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setRequestMethod("GET"); c.setRequestProperty("User-Agent", ua);
            c.setRequestProperty("Range", "bytes=0-1"); c.setConnectTimeout(5000); c.setReadTimeout(5000);
            int code = c.getResponseCode(); c.disconnect(); return code;
        } catch (Exception e) { return -1; }
    }
    private static String postJson(String u, String body, String ua, String cid) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setRequestMethod("POST"); c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        c.setRequestProperty("User-Agent", ua);
        c.setRequestProperty("Origin", "https://youtube.com");
        c.setRequestProperty("X-YouTube-Client-Name", cid);
        c.setConnectTimeout(9000); c.setReadTimeout(9000);
        try (OutputStream os = c.getOutputStream()) { os.write(body.getBytes(StandardCharsets.UTF_8)); }
        int code = c.getResponseCode();
        InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(); String l;
        while ((l = br.readLine()) != null) sb.append(l);
        br.close(); String resp = sb.toString();
        if (code >= 400) throw new IOException("HTTP_" + code + " body=" + resp.substring(0, Math.min(200, resp.length())));
        return resp;
    }
    private static String postJson(String u, String body, String ua) throws Exception { return postJson(u, body, ua, "1"); }
    public static List<MediaItemModel> search(String query) {
        List<MediaItemModel> out = new ArrayList<>(); lastError = "";
        try {
            String q = (query == null || query.trim().isEmpty()) ? "musica tendencias" : query.trim();
            String body = new JSONObject().put("context", new JSONObject().put("client", new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20260120.01.00").put("hl", "es"))).put("query", q).toString();
            String raw = postJson(new android.net.Uri.Builder().scheme("https").authority("www."+"youtube.com").appendPath("youtubei").appendPath("v1").appendPath("search").appendQueryParameter("prettyPrint","false").build().toString(), body, "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36", "1");
            findVideos(new JSONObject(raw), out, new HashSet<>());
            if (out.isEmpty()) lastError = "Sin resultados para: " + q;
        } catch (Exception e) { lastError = "Error busqueda: " + e.getMessage(); }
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
                    out.add(new MediaItemModel(id, title.isEmpty() ? id : title, sub, "yt://" + id, new android.net.Uri.Builder().scheme("https").authority("i." + "ytimg.com").appendPath("vi").appendPath(id).appendPath("hqdefault.jpg").build().toString(), false, false));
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
        StringBuilder err = new StringBuilder(); String vd = "";
        try {
            JSONObject vcl = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20260301.01.00");
            JSONObject vres = new JSONObject(postJson(new android.net.Uri.Builder().scheme("https").authority("www."+"youtube.com").appendPath("youtubei").appendPath("v1").appendPath("visitor_id").appendQueryParameter("prettyPrint","false").build().toString(), new JSONObject().put("context", new JSONObject().put("client", vcl)).toString(), "Mozilla/5.0", "1"));
            JSONObject rc = vres.optJSONObject("responseContext");
            if (rc != null) vd = rc.optString("visitorData", "");
            err.append("[VISITOR:").append(vd.isEmpty() ? "VACIO" : "OK").append("]\n");
        } catch (Exception ve) { err.append("[VISITOR_ERR:").append(ve.getMessage()).append("]\n"); }
        String api = new android.net.Uri.Builder().scheme("https").authority("www."+"youtube.com").appendPath("youtubei").appendPath("v1").appendPath("player").appendQueryParameter("prettyPrint","false").build().toString();
        String[][] cls = {
            {"A:ANDROID_VR", "ANDROID_VR", "1.71.26", "com.google.android.apps.youtube.vr.oculus/1.71.26 (Linux; U; Android 14; eureka-user Build/UP1A.231005.007.A1) gzip", "28"},
            {"B:TESTSUITE", "ANDROID_TESTSUITE", "1.9", "com.google.android.youtube/1.9 (Linux; U; Android 11; GB) gzip", "30"},
            {"C:IOS", "IOS", "20.10.4", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)", "5"},
            {"D:TV_EMBED", "TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0", "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version", "85"}
        };
        for (String[] c : cls) {
            String raw = "";
            try {
                JSONObject cl = new JSONObject().put("clientName", c[1]).put("clientVersion", c[2]).put("hl", "es").put("gl", "BO");
                if (!vd.isEmpty()) cl.put("visitorData", vd);
                if (c[1].equals("ANDROID_VR")) cl.put("deviceMake", "Oculus").put("deviceModel", "Quest 3").put("osName", "Android").put("osVersion", "14").put("androidSdkVersion", 34);
                else if (c[1].equals("ANDROID_TESTSUITE")) cl.put("androidSdkVersion", 30);
                JSONObject ctx = new JSONObject().put("client", cl);
                if (c[1].contains("EMBEDDED")) ctx.put("thirdParty", new JSONObject().put("embedUrl", "https://youtube.com"));
                JSONObject body = new JSONObject().put("context", ctx).put("videoId", videoId).put("contentCheckOk", true).put("racyCheckOk", true);
                raw = postJson(api, body.toString(), c[3], c[4]);
                JSONObject root = new JSONObject(raw);
                JSONObject ps = root.optJSONObject("playabilityStatus");
                String status = ps != null ? ps.optString("status", "NULL") : "NO_PS";
                String reason = ps != null ? ps.optString("reason", "") : "";
                if (!"OK".equals(status)) {
                    err.append("• ").append(c[0]).append(" -> status=").append(status).append(reason.isEmpty() ? "" : " | reason=" + reason).append("\n");
                    continue;
                }
                JSONObject sd = root.optJSONObject("streamingData");
                if (sd == null) { err.append("• ").append(c[0]).append(" -> status=OK pero streamingData=NULL\n"); continue; }
                JSONArray fmts = sd.optJSONArray("formats"); JSONArray af2 = sd.optJSONArray("adaptiveFormats");
                int cF = fmts != null ? fmts.length() : 0; int cA = af2 != null ? af2.length() : 0; int cipherCount = 0;
                if (!audioOnly && fmts != null) {
                    for (int k = fmts.length() - 1; k >= 0; k--) {
                        JSONObject f = fmts.optJSONObject(k);
                        if (f != null && f.optString("mimeType").startsWith("video/mp4")) {
                            if (!f.optString("url").isEmpty()) { String cand = f.optString("url"); int st = checkStreamStatus(cand, c[3]); if (st == 200 || st == 206) { lastUserAgent = c[3]; lastClientUsed = c[0]; lastCookie = ""; lastReferer = ""; return startLocalProxy(cand, c[3], "", ""); } err.append("• ").append(c[0]).append(" -> URL rechazada por CDN HTTP_").append(st).append("\n"); break; }
                            if (!f.optString("signatureCipher").isEmpty()) cipherCount++;
                        }
                    }
                }
                if (af2 != null) {
                    for (int k = 0; k < af2.length(); k++) {
                        JSONObject f = af2.optJSONObject(k);
                        if (f != null && f.optString("mimeType").startsWith("audio/")) {
                            if (!f.optString("url").isEmpty()) { String cand = f.optString("url"); int st = checkStreamStatus(cand, c[3]); if (st == 200 || st == 206) { lastUserAgent = c[3]; lastClientUsed = c[0]; lastCookie = ""; lastReferer = ""; return startLocalProxy(cand, c[3], "", ""); } err.append("• ").append(c[0]).append(" -> URL rechazada por CDN HTTP_").append(st).append("\n"); break; }
                            if (!f.optString("signatureCipher").isEmpty()) cipherCount++;
                        }
                    }
                }
                err.append("• ").append(c[0]).append(" -> status=OK pero SIN URL DIRECTA (formats=").append(cF).append(", adaptive=").append(cA).append(", cifrados=").append(cipherCount).append(")\n");
            } catch (Exception e) {
                String snip = raw.isEmpty() ? "" : " | resp=" + raw.substring(0, Math.min(140, raw.length())).replace("\n", " ");
                err.append("• ").append(c[0]).append(" -> EXC: ").append(e.getClass().getSimpleName()).append(": ").append(e.getMessage()).append(snip).append("\n");
            }
        }
        lastError = err.toString(); return "";
    }
    public static String resolveViaWebView(android.content.Context ctx, String videoId) {
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final String[] found = {""}; final StringBuilder wvLog = new StringBuilder();
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            try {
                android.webkit.WebView wv = new android.webkit.WebView(ctx.getApplicationContext());
                wv.getSettings().setJavaScriptEnabled(true); wv.getSettings().setDomStorageEnabled(true);
                wv.getSettings().setMediaPlaybackRequiresUserGesture(false);
                wv.getSettings().setUserAgentString("Mozilla/5.0 (Linux; Android 14; SM-T225) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36");
                wv.setWebViewClient(new android.webkit.WebViewClient() {
                    @Override public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebView v, android.webkit.WebResourceRequest req) {
                        String u = req.getUrl().toString();
                        if (u.contains("https://googlevideo.com") && found[0].isEmpty()) { found[0] = u.replaceAll("&range=[^&]*", ""); lastUserAgent = "Mozilla/5.0 (Linux; Android 14; SM-T225) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"; lastClientUsed = "E:WEBVIEW_FALLBACK"; String ck = android.webkit.CookieManager.getInstance().getCookie(u); lastCookie = ck != null ? ck : ""; lastReferer = "https://youtube.com"; latch.countDown(); }
                        return super.shouldInterceptRequest(v, req);
                    }
                    @Override public void onReceivedError(android.webkit.WebView v, android.webkit.WebResourceRequest req, android.webkit.WebResourceError err) {
                        if (req.isForMainFrame()) wvLog.append("mainErr=").append(err.getDescription()).append(";");
                    }
                    @Override public void onPageFinished(android.webkit.WebView v, String url) {
                        v.evaluateJavascript("(function(){var b=document.querySelector('button.ytp-large-play-button');if(b)b.click();return document.title+'|'+(document.body?document.body.innerText.substring(0,80):'');})()", val -> wvLog.append("page=").append(val).append(";"));
                    }
                });
                wv.loadUrl(new android.net.Uri.Builder().scheme("https").authority("www."+"youtube.com").appendPath("embed").appendPath(videoId).appendQueryParameter("autoplay","1").appendQueryParameter("playsinline","1").build().toString());
            } catch (Exception e) { wvLog.append("exc=").append(e.getMessage()).append(";"); latch.countDown(); }
        });
        try { latch.await(12, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception ignored) {}
        if (found[0].isEmpty()) lastError += "• E:WEBVIEW_FALLBACK -> sin googlevideo (" + (wvLog.length() == 0 ? "timeout_12s" : wvLog.toString()) + ")\n";
        return found[0].isEmpty() ? "" : startLocalProxy(found[0], lastUserAgent, lastCookie, lastReferer);
    }
}
