package com.mitube.player;
public class MediaItemModel {
    public String id;
    public String title;
    public String subtitle;
    public String streamUrl;
    public String thumbUrl;
    public boolean isLocal;
    public boolean isAudioOnly;

    public MediaItemModel(String id, String title, String subtitle, String streamUrl, String thumbUrl, boolean isLocal, boolean isAudioOnly) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.streamUrl = streamUrl;
        this.thumbUrl = thumbUrl;
        this.isLocal = isLocal;
        this.isAudioOnly = isAudioOnly;
    }
}
