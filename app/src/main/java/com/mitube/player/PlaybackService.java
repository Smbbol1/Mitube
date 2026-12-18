package com.mitube.player;

import android.app.*;
import android.content.*;
import android.os.*;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.session.*;
import java.util.*;

public class PlaybackService extends MediaSessionService {
    public static ExoPlayer sharedPlayer;
    public static androidx.media3.datasource.DefaultHttpDataSource.Factory httpFactory;
    public static DefaultTrackSelector trackSelector;
    public static final List<MediaItemModel> queue = new ArrayList<>();
    public static volatile int currentIndex = -1;

    private MediaSession mediaSession;
    private static final String CH_ID = "mitube_playback";

    public static void setQueue(List<MediaItemModel> items, MediaItemModel selected) {
        queue.clear();
        if (items != null) queue.addAll(items);
        currentIndex = -1;
        if (selected != null) {
            for (int i = 0; i < queue.size(); i++) {
                if (Objects.equals(queue.get(i).streamUrl, selected.streamUrl)) {
                    currentIndex = i;
                    break;
                }
            }
        }
    }

    public static MediaItemModel getNextItem() {
        if (queue.isEmpty() || currentIndex < 0 || currentIndex + 1 >= queue.size()) return null;
        currentIndex++;
        return queue.get(currentIndex);
    }

    public static void applyDynamicUserAgent(String ua) {
        if (httpFactory != null) {
            if (ua != null && !ua.isEmpty()) httpFactory.setUserAgent(ua);
            Map<String, String> h = new HashMap<>();
            if (!YoutubeResolver.lastCookie.isEmpty()) h.put("Cookie", YoutubeResolver.lastCookie);
            if (!YoutubeResolver.lastReferer.isEmpty()) {
                h.put("Referer", YoutubeResolver.lastReferer);
                h.put("Origin", "https://youtube.com");
            }
            httpFactory.setDefaultRequestProperties(h);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH_ID, "Controles Mitube", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
        trackSelector = new DefaultTrackSelector(this);
        DefaultLoadControl lc = new DefaultLoadControl.Builder().setBufferDurationsMs(15000, 30000, 1500, 3000).build();
        AudioAttributes attrs = new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build();
        httpFactory = new androidx.media3.datasource.DefaultHttpDataSource.Factory().setUserAgent(YoutubeResolver.lastUserAgent).setAllowCrossProtocolRedirects(true);
        sharedPlayer = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(new androidx.media3.datasource.DefaultDataSource.Factory(this, httpFactory)))
                .setTrackSelector(trackSelector)
                .setLoadControl(lc)
                .build();
        sharedPlayer.setAudioAttributes(attrs, true);
        sharedPlayer.setHandleAudioBecomingNoisy(true);
        sharedPlayer.setWakeMode(C.WAKE_MODE_NETWORK);
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, PlayerActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        mediaSession = new MediaSession.Builder(this, sharedPlayer).setSessionActivity(pi).build();
        Notification n = new NotificationCompat.Builder(this, CH_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(pi)
                .setStyle(new MediaStyleNotificationHelper.MediaStyle(mediaSession).setShowActionsInCompactView(0, 1, 2))
                .setOngoing(true)
                .build();
        startForeground(101, n);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);
        return START_STICKY;
    }

    public static void setVideoTrackEnabled(boolean enabled) {
        if (trackSelector != null) {
            trackSelector.setParameters(trackSelector.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled));
        }
    }

    @Nullable
    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo info) {
        return mediaSession;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (sharedPlayer != null && !sharedPlayer.getPlayWhenReady()) stopSelf();
    }

    @Override
    public void onDestroy() {
        if (mediaSession != null) { mediaSession.release(); mediaSession = null; }
        if (sharedPlayer != null) { sharedPlayer.release(); sharedPlayer = null; }
        super.onDestroy();
    }
}
