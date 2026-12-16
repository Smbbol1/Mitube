package com.mitube.player;
import android.content.Intent;
import androidx.annotation.Nullable;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.session.*;
public class PlaybackService extends MediaSessionService {
    public static ExoPlayer sharedPlayer;
    public static DefaultTrackSelector trackSelector;
    private MediaSession mediaSession;
    @Override public void onCreate() {
        super.onCreate();
        trackSelector = new DefaultTrackSelector(this);
        DefaultLoadControl lc = new DefaultLoadControl.Builder().setBufferDurationsMs(15000, 30000, 1500, 3000).build();
        AudioAttributes attrs = new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build();
        sharedPlayer = new ExoPlayer.Builder(this).setTrackSelector(trackSelector).setLoadControl(lc).build();
        sharedPlayer.setAudioAttributes(attrs, AppConfig.audioFocus(this));
        sharedPlayer.setHandleAudioBecomingNoisy(true);
        sharedPlayer.setWakeMode(C.WAKE_MODE_NETWORK);
        mediaSession = new MediaSession.Builder(this, sharedPlayer).build();
    }
    public static void setVideoTrackEnabled(boolean enabled) {
        if (trackSelector != null) {
            trackSelector.setParameters(trackSelector.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled));
        }
    }
    @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo info) { return mediaSession; }
    @Override public void onTaskRemoved(Intent rootIntent) {
        if (sharedPlayer != null && !sharedPlayer.getPlayWhenReady()) stopSelf();
    }
    @Override public void onDestroy() {
        if (mediaSession != null) { mediaSession.release(); mediaSession = null; }
        if (sharedPlayer != null) { sharedPlayer.release(); sharedPlayer = null; }
        super.onDestroy();
    }
}
