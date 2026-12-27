package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.ImageView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.DrawableImageViewTarget;
import android.graphics.drawable.Drawable;
import java.util.Objects;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.model.BreakingNews;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.text.DateFormat;
import java.util.Date;

public class ArticleAdapter extends ListAdapter<ArticleEntity, ArticleAdapter.ArticleViewHolder> {
    public interface Listener {
        void onOpen(ArticleEntity article);
        void onToggleBookmark(ArticleEntity article);
    }

    private static final DiffUtil.ItemCallback<ArticleEntity> DIFF =
            new DiffUtil.ItemCallback<ArticleEntity>() {
                @Override
                public boolean areItemsTheSame(@NonNull ArticleEntity oldItem,
                                               @NonNull ArticleEntity newItem) {
                    return oldItem.id.equals(newItem.id);
                }

                @Override
                public boolean areContentsTheSame(@NonNull ArticleEntity oldItem,
                                                  @NonNull ArticleEntity newItem) {
                    return Objects.equals(oldItem.imageUrl, newItem.imageUrl)
                            && oldItem.title.equals(newItem.title)
                            && oldItem.source.equals(newItem.source)
                            && oldItem.publishedAt == newItem.publishedAt
                            && oldItem.bookmarked == newItem.bookmarked;
                }
            };

    private final Listener listener;
    private int accent;

    public void setAccent(int color) {
        if (accent == color) return;
        accent = color;
        notifyItemRangeChanged(0, getItemCount());
    }

    @Override
    public void onViewRecycled(@NonNull ArticleViewHolder holder) {
        holder.badge.removeCallbacks(holder.expire);
        Glide.with(holder.photo.getContext().getApplicationContext()).clear(holder.photo);
        super.onViewRecycled(holder);
    }

    public ArticleAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ArticleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_article, parent, false);
        return new ArticleViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ArticleViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    // Delayed callbacks use uptime, so recheck wall time after sleep or view caching.
    public void refreshBadges(RecyclerView list) {
        for (int i = 0; i < list.getChildCount(); i++) {
            refreshBadge((ArticleViewHolder) list.getChildViewHolder(list.getChildAt(i)));
        }
    }

    @Override public void onViewAttachedToWindow(@NonNull ArticleViewHolder holder) {
        refreshBadge(holder);
    }

    private void refreshBadge(ArticleViewHolder holder) {
        int position = holder.getBindingAdapterPosition();
        if (position != RecyclerView.NO_POSITION) holder.showBadge(getItem(position));
    }

    class ArticleViewHolder extends RecyclerView.ViewHolder {
        private final View badge;
        private final Runnable expire;
        private final ImageView photo;
        private final TextView publisher;
        private final TextView title;
        private final TextView metadata;
        private final ImageButton bookmark;

        ArticleViewHolder(@NonNull View itemView) {
            super(itemView);
            badge = itemView.findViewById(R.id.breaking_badge);
            expire = () -> badge.setVisibility(View.GONE);
            photo = itemView.findViewById(R.id.lead_photo);
            publisher = itemView.findViewById(R.id.publisher);
            title = itemView.findViewById(R.id.article_title);
            metadata = itemView.findViewById(R.id.article_metadata);
            bookmark = itemView.findViewById(R.id.bookmark_button);
        }

        void showBadge(ArticleEntity article) {
            badge.removeCallbacks(expire);
            long now = System.currentTimeMillis();
            boolean breaking = BreakingNews.matches(article, now);
            badge.setVisibility(breaking ? View.VISIBLE : View.GONE);
            if (breaking) badge.postDelayed(expire, article.publishedAt + BreakingNews.WINDOW - now);
        }

        void bind(ArticleEntity article) {
            Glide.with(itemView).clear(photo);
            photo.setVisibility(View.GONE);
            if (article.imageUrl != null) {
                Glide.with(itemView).load(article.imageUrl).override(960, 540)
                        .dontTransform()
                        .downsample(com.bumptech.glide.load.resource.bitmap.DownsampleStrategy.CENTER_INSIDE)
                        .dontAnimate().into(new DrawableImageViewTarget(photo) {
                            @Override
                            protected void setResource(Drawable drawable) {
                                if (drawable != null && drawable.getIntrinsicWidth() < 128) {
                                    drawable = null;
                                }
                                super.setResource(drawable);
                                photo.setVisibility(drawable == null ? View.GONE : View.VISIBLE);
                            }
                        });
            }
            showBadge(article);
            title.setText(article.headline());
            publisher.setText(article.source);
            publisher.setTextColor(accent);
            String date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(new Date(article.publishedAt));
            metadata.setText(date);
            bookmark.setColorFilter(article.bookmarked ? accent
                    : itemView.getContext().getColor(R.color.ink_muted));
            bookmark.setImageResource(article.bookmarked ? R.drawable.ic_marked : R.drawable.ic_mark);
            bookmark.setContentDescription(itemView.getContext().getString(
                    article.bookmarked ? R.string.remove_bookmark : R.string.add_bookmark));
            bookmark.setOnClickListener(view -> listener.onToggleBookmark(article));
            itemView.setOnClickListener(view -> listener.onOpen(article));
        }
    }
}
