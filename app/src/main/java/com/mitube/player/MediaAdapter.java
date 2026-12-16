package com.mitube.player;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import androidx.recyclerview.widget.RecyclerView;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;
public class MediaAdapter extends RecyclerView.Adapter<MediaAdapter.VH> {
    public interface Listener { void onClick(MediaItemModel item); void onFav(MediaItemModel item); }
    private final List<MediaItemModel> items = new ArrayList<>();
    private final Listener listener;
    private final ExecutorService imgPool = Executors.newFixedThreadPool(2);
    public MediaAdapter(Listener l) { this.listener = l; }
    public void submit(List<MediaItemModel> list) { items.clear(); items.addAll(list); notifyDataSetChanged(); }
    @Override public VH onCreateViewHolder(ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_media, p, false));
    }
    @Override public void onBindViewHolder(VH h, int pos) {
        MediaItemModel m = items.get(pos);
        h.title.setText(m.title);
        h.sub.setText(m.subtitle);
        h.img.setImageBitmap(null);
        h.img.setTag(m.thumbUrl);
        if (AppConfig.loadThumbs(h.img.getContext()) && m.thumbUrl != null && m.thumbUrl.startsWith("http")) {
            Bitmap cached = AppConfig.THUMB_CACHE.get(m.thumbUrl);
            if (cached != null) h.img.setImageBitmap(cached);
            else imgPool.execute(() -> {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(m.thumbUrl).openConnection();
                    c.setConnectTimeout(4000); c.setReadTimeout(4000);
                    InputStream is = c.getInputStream();
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    is.close();
                    if (bmp != null) {
                        AppConfig.THUMB_CACHE.put(m.thumbUrl, bmp);
                        h.img.post(() -> { if (m.thumbUrl.equals(h.img.getTag())) h.img.setImageBitmap(bmp); });
                    }
                } catch (Exception ignored) {}
            });
        }
        h.itemView.setOnClickListener(v -> listener.onClick(m));
        h.fav.setOnClickListener(v -> listener.onFav(m));
    }
    @Override public int getItemCount() { return items.size(); }
    static class VH extends RecyclerView.ViewHolder {
        ImageView img; TextView title, sub; ImageButton fav;
        VH(View v) { super(v); img=v.findViewById(R.id.imgThumb); title=v.findViewById(R.id.txtTitle); sub=v.findViewById(R.id.txtSub); fav=v.findViewById(R.id.btnFav); }
    }
}
