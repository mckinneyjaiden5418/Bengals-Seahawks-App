package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.os.Bundle;
import android.text.format.DateUtils;
import com.mckinneyjaiden.bengalsseahawksapp.model.StoryTime;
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
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import com.mckinneyjaiden.bengalsseahawksapp.model.StoryGroups.Group;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.model.BreakingNews;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.text.DateFormat;
import java.util.Date;

public class ArticleAdapter extends ListAdapter<Group, ArticleAdapter.ArticleViewHolder> {
    public interface Listener {
        void onOpen(ArticleEntity article, boolean external);
        void onToggleBookmark(ArticleEntity article);
    }

    private static final DiffUtil.ItemCallback<Group> DIFF =
            new DiffUtil.ItemCallback<Group>() {
                @Override
                public boolean areItemsTheSame(@NonNull Group oldItem,
                                               @NonNull Group newItem) {
                    return oldItem.lead.id.equals(newItem.lead.id);
                }

                @Override
                public boolean areContentsTheSame(@NonNull Group oldItem,
                                                  @NonNull Group newItem) {
                    return oldItem.others.size() == newItem.others.size()
                            && sameArticle(oldItem.lead, newItem.lead);
                }

                private boolean sameArticle(ArticleEntity oldItem, ArticleEntity newItem) {
                    return Objects.equals(oldItem.imageUrl, newItem.imageUrl)
                            && oldItem.url.equals(newItem.url)
                            && oldItem.title.equals(newItem.title)
                            && oldItem.source.equals(newItem.source)
                            && oldItem.publishedAt == newItem.publishedAt
                            && oldItem.bookmarked == newItem.bookmarked;
                }
            };

    private final Listener listener;
    private final LinearLayoutManager layout;
    private Bundle pendingPosition;
    private int accent;
    private List<Group> groups = new ArrayList<>();
    private final Set<String> expanded = new HashSet<>();

    void showGroups(List<Group> next) {
        groups = next;
        Set<String> keepVisible = new HashSet<>(expanded);
        if (pendingPosition != null) {
            keepVisible.addAll(pendingPosition.getStringArrayList("expanded"));
            keepVisible.addAll(pendingPosition.getStringArrayList("visibleReports"));
        } else {
            keepVisible.addAll(visibleReports());
        }
        expanded.clear();
        expanded.addAll(FeedPosition.expandedLeads(next, keepVisible));
        if (next.isEmpty()) submitList(null);
        else rebuild();
    }

    private void rebuild() {
        List<Group> visible = new ArrayList<>();
        for (Group group : groups) {
            visible.add(group);
            if (expanded.contains(group.lead.id)) {
                for (ArticleEntity report : group.others) visible.add(new Group(report));
            }
        }
        submitList(visible, () -> {
            if (pendingPosition == null) return;
            int index = FeedPosition.index(visible, pendingPosition.getString("anchor"),
                    pendingPosition.getInt("index"));
            layout.scrollToPositionWithOffset(index, pendingPosition.getInt("offset"));
            pendingPosition = null;
        });
    }

    public void setAccent(int color) {
        if (accent == color) return;
        accent = color;
        notifyItemRangeChanged(0, getItemCount());
    }

    @Override
    public void onViewRecycled(@NonNull ArticleViewHolder holder) {
        holder.badge.removeCallbacks(holder.expire);
        holder.metadata.removeCallbacks(holder.tick);
        Glide.with(holder.photo.getContext().getApplicationContext()).clear(holder.photo);
        super.onViewRecycled(holder);
    }

    public ArticleAdapter(Listener listener, RecyclerView list, Bundle state) {
        super(DIFF);
        this.listener = listener;
        layout = (LinearLayoutManager) list.getLayoutManager();
        // Restore by article ID after Room and grouping finish, instead of by stale row number.
        list.setSaveEnabled(false);
        if (state != null) pendingPosition = state.getBundle("feedPosition");
    }

    public void clearPosition() {
        pendingPosition = null;
        expanded.clear();
    }

    private List<String> visibleReports() {
        List<String> ids = new ArrayList<>();
        int first = layout.findFirstVisibleItemPosition();
        int last = Math.min(layout.findLastVisibleItemPosition(), getItemCount() - 1);
        for (int i = first; i >= 0 && i <= last; i++) {
            // A collapsed lead should stay collapsed. Secondary rows have no children.
            if (getItem(i).others.isEmpty()) ids.add(getItem(i).lead.id);
        }
        return ids;
    }

    public void savePosition(Bundle state) {
        if (pendingPosition != null) {
            state.putBundle("feedPosition", pendingPosition);
            return;
        }
        int index = layout.findFirstVisibleItemPosition();
        if (index < 0 || index >= getItemCount()) return;
        View top = layout.findViewByPosition(index);
        if (top == null) return;
        Bundle position = new Bundle();
        position.putStringArrayList("expanded", new ArrayList<>(expanded));
        position.putStringArrayList("visibleReports", new ArrayList<>(visibleReports()));
        position.putString("anchor", getItem(index).lead.id);
        position.putInt("index", index);
        position.putInt("offset", layout.getDecoratedTop(top) - layout.getPaddingTop());
        state.putBundle("feedPosition", position);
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

    @Override public void onViewDetachedFromWindow(@NonNull ArticleViewHolder holder) {
        holder.metadata.removeCallbacks(holder.tick);
        holder.badge.removeCallbacks(holder.expire);
        super.onViewDetachedFromWindow(holder);
    }

    private void refreshBadge(ArticleViewHolder holder) {
        int position = holder.getBindingAdapterPosition();
        if (position != RecyclerView.NO_POSITION) {
            ArticleEntity article = getItem(position).lead;
            holder.showBadge(article);
            holder.showTime(article);
        }
    }

    class ArticleViewHolder extends RecyclerView.ViewHolder {
        private final View badge;
        private final Runnable expire;
        private final ImageView photo;
        private final TextView publisher;
        private final TextView title;
        private final TextView metadata;
        private final Runnable tick = () -> {
            int index = getBindingAdapterPosition();
            if (index != RecyclerView.NO_POSITION) showTime(getItem(index).lead);
        };
        private final ImageButton browser;
        private final ImageButton bookmark;
        private final TextView more;

        ArticleViewHolder(@NonNull View itemView) {
            super(itemView);
            badge = itemView.findViewById(R.id.breaking_badge);
            expire = () -> badge.setVisibility(View.GONE);
            photo = itemView.findViewById(R.id.lead_photo);
            publisher = itemView.findViewById(R.id.publisher);
            title = itemView.findViewById(R.id.article_title);
            metadata = itemView.findViewById(R.id.article_metadata);
            more = itemView.findViewById(R.id.more_reports);
            browser = itemView.findViewById(R.id.browser_button);
            bookmark = itemView.findViewById(R.id.bookmark_button);
        }

        void showTime(ArticleEntity article) {
            metadata.removeCallbacks(tick);
            long now = System.currentTimeMillis();
            String exact = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(new Date(article.publishedAt));
            CharSequence time;
            StoryTime mode = StoryTime.label(article.publishedAt, article.fetchedAt, now);
            if (mode == StoryTime.FETCHED) {
                time = itemView.getContext().getString(R.string.fetched_time, exact);
            } else if (mode == StoryTime.EXACT) {
                time = exact;
            } else {
                long minute = DateUtils.MINUTE_IN_MILLIS;
                time = mode == StoryTime.JUST_NOW ? itemView.getContext().getString(R.string.just_now)
                        : DateUtils.getRelativeTimeSpanString(article.publishedAt, now, minute);
                if (itemView.isAttachedToWindow()) metadata.postDelayed(tick, minute - (now - article.publishedAt) % minute);
            }
            metadata.setText(time);
            androidx.appcompat.widget.TooltipCompat.setTooltipText(itemView, exact);
        }

        void showBadge(ArticleEntity article) {
            badge.removeCallbacks(expire);
            long now = System.currentTimeMillis();
            boolean breaking = BreakingNews.matches(article, now);
            badge.setVisibility(breaking ? View.VISIBLE : View.GONE);
            if (breaking) badge.postDelayed(expire, article.publishedAt + BreakingNews.WINDOW - now);
        }

        private void showCount(ArticleEntity article, int count) {
            more.setText(expanded.contains(article.id) ? itemView.getContext().getString(R.string.hide_reports)
                    : itemView.getResources().getQuantityString(R.plurals.more_reports, count, count));
        }

        void bind(Group group) {
            ArticleEntity article = group.lead;
            int count = group.others.size();
            more.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
            more.setTextColor(accent);
            if (count > 0) {
                showCount(article, count);
                more.setOnClickListener(v -> {
                    if (getBindingAdapterPosition() == RecyclerView.NO_POSITION) return;
                    if (!expanded.add(article.id)) expanded.remove(article.id);
                    showCount(article, count);
                    rebuild();
                });
            }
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
            showTime(article);
            bookmark.setColorFilter(article.bookmarked ? accent
                    : itemView.getContext().getColor(R.color.ink_muted));
            bookmark.setImageResource(article.bookmarked ? R.drawable.ic_marked : R.drawable.ic_mark);
            bookmark.setContentDescription(itemView.getContext().getString(R.string.report_action,
                    itemView.getContext().getString(article.bookmarked ? R.string.remove_bookmark : R.string.add_bookmark),
                    article.source, article.headline()));
            bookmark.setOnClickListener(view -> listener.onToggleBookmark(article));
            browser.setColorFilter(accent);
            String description = itemView.getContext().getString(R.string.open_external,
                    article.source, article.headline());
            browser.setContentDescription(description);
            androidx.appcompat.widget.TooltipCompat.setTooltipText(browser, description);
            browser.setOnClickListener(view -> listener.onOpen(article, true));
            itemView.setOnClickListener(view -> listener.onOpen(article, false));
        }
    }
}
