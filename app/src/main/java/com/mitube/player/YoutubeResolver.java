package com.mitube.player;

import android.net.Uri;
import org.json.*;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;
import org.schabi.newpipe.extractor.localization.ContentCountry;
import org.schabi.newpipe.extractor.localization.Localization;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class YoutubeResolver {
    public static volatile String lastError = "";
    public static volatile String lastUserAgent = "com.google.android.youtube/19.44.38 (Linux; U; Android 14; es_ES) gzip";
    public static volatile String lastClientUsed = "NEWPIPE_EXTRACTOR";
    public static volatile String lastCookie = "";
    public static volatile String lastReferer = "";
    private static volatile ServerSocket activeProxy;
    private static volatile boolean initialized = false;

    private static synchronized void ensureInitialized() {
        if (initialized) return;
        NewPipe.init(new SimpleHttpDownloader(), new Localization("es", "ES"), new ContentCountry("ES"));
        initialized = true;
    }

    private static class SimpleHttpDownloader extends Downloader {
        @Override
        public Response execute(Request request) throws IOException, ReCaptchaException {
            HttpURLConnection conn = (HttpURLConnection) new URL(request.url()).openConnection();
            conn.setRequestMethod(request.httpMethod());
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);

            boolean hasUa = false;
            Map<String, List<String>> headers = request.headers();
            if (headers != null) {
                for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        if ("user-agent".equalsIgnoreCase(entry.getKey())) hasUa = true;
                        for (String val : entry.getValue()) {
                            conn.addRequestProperty(entry.getKey(), val);
                        }
                    }
                }
            }
            if (!hasUa) {
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:135.0) Gecko/20100101 Firefox/135.0");
            }

            byte[] dataToSend = request.dataToSend();
            if (dataToSend != null && dataToSend.length > 0) {
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(dataToSend);
                }
            }

            int responseCode = conn.getResponseCode();
            String responseMessage = conn.getResponseMessage();
            Map<String, List<String>> responseHeaders = conn.getHeaderFields();

            InputStream is = responseCode < 400 ? conn.getInputStream() : conn.getErrorStream();
            String responseBody = "";
            if (is != null) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int len;
                while ((len = is.read(buffer)) != -1) {
                    baos.write(buffer, 0, len);
                }
                is.close();
                responseBody = baos.toString(StandardCharsets.UTF_8.name());
            }
            String latestUrl = conn.getURL() != null ? conn.getURL().toString() : request.url();
            conn.disconnect();

            if (responseCode == 429) {
                throw new ReCaptchaException("reCaptcha Challenge requested", latestUrl);
            }
            return new Response(responseCode, responseMessage, responseHeaders, responseBody, latestUrl);
        }
    }

    private static String pickMatchingUserAgent(String streamUrl) {
        if (streamUrl.contains("c=IOS")) {
            return "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X)";
        }
        if (streamUrl.contains("c=WEB") || streamUrl.contains("c=MWEB") || streamUrl.contains("c=TVHTML5")) {
            return "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:135.0) Gecko/20100101 Firefox/135.0";
        }
        return "com.google.android.youtube/19.44.38 (Linux; U; Android 14; es_ES) gzip";
    }

    public static String startLocalProxy(final String targetUrl, final String ua, final String cookie, final String referer) {
        try {
            if (activeProxy != null && !activeProxy.isClosed()) {
                try { activeProxy.close(); } catch (Exception ignored) {}
            }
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
                                String range = null;
                                String h;
                                while ((h = br.readLine()) != null && !h.isEmpty()) {
                                    if (h.toLowerCase(Locale.ROOT).startsWith("range:")) range = h.substring(6).trim();
                                }
                                HttpURLConnection conn = (HttpURLConnection) new URL(targetUrl).openConnection();
                                conn.setRequestMethod("GET");
                                conn.setRequestProperty("User-Agent", ua);
                                if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
                                if (referer != null && !referer.isEmpty()) {
                                    conn.setRequestProperty("Referer", referer);
                                    conn.setRequestProperty("Origin", "https://youtube.com");
                                }
                                if (range != null) conn.setRequestProperty("Range", range);
                                conn.setConnectTimeout(10000);
                                conn.setReadTimeout(15000);
                                int code = conn.getResponseCode();
                                if (code >= 400) {
                                    lastError += "\n[PROXY_HTTP_" + code + "] client=" + lastClientUsed;
                                    cout.write(("HTTP/1.1 " + code + " Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                                    return;
                                }
                                String ct = conn.getContentType() != null ? conn.getContentType() : "audio/mp4";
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
                                byte[] buf = new byte[16384];
                                int n;
                                while ((n = uin.read(buf)) != -1) cout.write(buf, 0, n);
                                cout.flush();
                                uin.close();
                                conn.disconnect();
                            } catch (Exception ignored) {}
                        }).start();
                    } catch (Exception ignored) {}
                }
            });
            t.setDaemon(true);
            t.start();
            return new Uri.Builder().scheme("http").encodedAuthority("127.0.0.1:" + port).appendPath("stream.mp4").build().toString();
        } catch (Exception e) {
            lastError += "\n[PROXY_ERR] " + e.getMessage();
            return targetUrl;
        }
    }

    private static String postJson(String u, String body, String ua) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        c.setRequestProperty("User-Agent", ua);
        c.setRequestProperty("Origin", "https://youtube.com");
        c.setRequestProperty("X-YouTube-Client-Name", "1");
        c.setConnectTimeout(9000);
        c.setReadTimeout(9000);
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String l;
        while ((l = br.readLine()) != null) sb.append(l);
        br.close();
        String resp = sb.toString();
        if (code >= 400) throw new IOException("HTTP_" + code + " body=" + resp.substring(0, Math.min(200, resp.length())));
        return resp;
    }

    public static List<MediaItemModel> search(String query) {
        List<MediaItemModel> out = new ArrayList<>();
        lastError = "";
        try {
            String q = (query == null || query.trim().isEmpty()) ? "musica tendencias" : query.trim();
            String body = new JSONObject().put("context", new JSONObject().put("client", new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20260120.01.00").put("hl", "es"))).put("query", q).toString();
            String raw = postJson(new Uri.Builder().scheme("https").authority("www." + "youtube.com").appendPath("youtubei").appendPath("v1").appendPath("search").appendQueryParameter("prettyPrint", "false").build().toString(), body, "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
            findVideos(new JSONObject(raw), out, new HashSet<>());
            if (out.isEmpty()) lastError = "Sin resultados para: " + q;
        } catch (Exception e) {
            lastError = "Error busqueda: " + e.getMessage();
        }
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
                    out.add(new MediaItemModel(id, title.isEmpty() ? id : title, sub, "yt://" + id, new Uri.Builder().scheme("https").authority("i." + "ytimg.com").appendPath("vi").appendPath(id).appendPath("hqdefault.jpg").build().toString(), false, false));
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
        lastError = "";
        try {
            ensureInitialized();
            String watchUrl = new Uri.Builder().scheme("https").authority("www." + "youtube.com").appendPath("watch").appendQueryParameter("v", videoId).build().toString();
            StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl);

            String chosenUrl = "";
            if (!audioOnly && info.getVideoStreams() != null && !info.getVideoStreams().isEmpty()) {
                VideoStream bestVid = null;
                for (VideoStream vs : info.getVideoStreams()) {
                    if (vs.getContent() != null && !vs.getContent().isEmpty() && !vs.isVideoOnly()) {
                        if (bestVid == null) bestVid = vs;
                        else if (!dataSaver && vs.getResolution() != null && vs.getResolution().contains("720")) bestVid = vs;
                    }
                }
                if (bestVid != null) {
                    chosenUrl = bestVid.getContent();
                    lastClientUsed = "NEWPIPE_VIDEO_" + bestVid.getResolution();
                }
            }

            if (chosenUrl.isEmpty() && audioOnly && info.getAudioStreams() != null && !info.getAudioStreams().isEmpty()) {
                AudioStream bestAudio = null;
                for (AudioStream as : info.getAudioStreams()) {
                    if (as.getContent() != null && !as.getContent().isEmpty()) {
                        boolean isM4a = as.getFormat() != null && "M4A".equalsIgnoreCase(as.getFormat().name());
                        if (bestAudio == null) {
                            bestAudio = as;
                        } else {
                            boolean bestIsM4a = bestAudio.getFormat() != null && "M4A".equalsIgnoreCase(bestAudio.getFormat().name());
                            if (isM4a && !bestIsM4a) bestAudio = as;
                            else if (isM4a == bestIsM4a && as.getAverageBitrate() > bestAudio.getAverageBitrate()) bestAudio = as;
                        }
                    }
                }
                if (bestAudio != null) {
                    chosenUrl = bestAudio.getContent();
                    lastClientUsed = "NEWPIPE_AUDIO_" + bestAudio.getAverageBitrate() + "kbps";
                }
            }

            if (chosenUrl.isEmpty() && info.getHlsUrl() != null && !info.getHlsUrl().isEmpty()) {
                chosenUrl = info.getHlsUrl();
                lastClientUsed = "NEWPIPE_HLS";
                lastUserAgent = pickMatchingUserAgent(chosenUrl);
                return chosenUrl;
            }

            if (!chosenUrl.isEmpty()) {
                lastUserAgent = pickMatchingUserAgent(chosenUrl);
                lastCookie = "";
                lastReferer = chosenUrl.contains("c=WEB") ? "https://youtube.com" : "";
                return startLocalProxy(chosenUrl, lastUserAgent, lastCookie, lastReferer);
            }
            lastError = "NewPipe no encontro flujos disponibles para " + videoId;
            return "";
        } catch (Throwable t) {
            lastError = "NewPipeErr: " + t.getClass().getSimpleName() + ": " + t.getMessage();
            return "";
        }
    }
}
