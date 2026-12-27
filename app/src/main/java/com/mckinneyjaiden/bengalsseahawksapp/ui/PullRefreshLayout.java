package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.mckinneyjaiden.bengalsseahawksapp.R;

/** Intercept only downward drags begun at the top, including empty team feeds. */
public final class PullRefreshLayout extends FrameLayout {
    private final int slop;
    private final float threshold;
    private View list;
    private View empty;
    private TextView label;
    private Runnable refresh;
    private boolean enabled;
    private boolean busy;
    private boolean tracking;
    private boolean dragging;
    private float x;
    private float y;

    public PullRefreshLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        threshold = 88 * getResources().getDisplayMetrics().density;
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        list = findViewById(R.id.article_list);
        empty = findViewById(R.id.empty_message);
        label = findViewById(R.id.pull_label);
    }

    public void setRefreshAction(Runnable action) { refresh = action; }

    public void setBusy(boolean active) {
        busy = active;
        if (busy) reset();
    }

    public void setFeedEnabled(boolean active) {
        enabled = active;
        reset();
    }

    private void reset() {
        tracking = dragging = false;
        label.setVisibility(GONE);
        list.setTranslationY(0);
        empty.setTranslationY(0);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            reset();
            x = event.getX();
            y = event.getY();
            tracking = enabled && !busy && (!list.isShown() || !list.canScrollVertically(-1));
        } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            move(event);
        } else {
            reset();
        }
        return dragging;
    }

    private void move(MotionEvent event) {
        if (!tracking) return;
        float dy = event.getY() - y;
        if (!dragging && (dy < -slop || Math.abs(event.getX() - x) > Math.max(slop, dy))) {
            tracking = false;
            return;
        }
        if (dy > slop) dragging = true;
        if (!dragging) return;
        float offset = Math.max(0, Math.min(dy, threshold * 1.5f)) * 0.65f;
        list.setTranslationY(offset);
        empty.setTranslationY(offset);
        label.setVisibility(VISIBLE);
        label.setText(dy >= threshold ? R.string.release_refresh : R.string.pull_refresh_hint);
        label.setAlpha(Math.min(1f, offset / (threshold * 0.55f)));
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return tracking;
            case MotionEvent.ACTION_MOVE:
                move(event);
                break;
            case MotionEvent.ACTION_UP:
                boolean trigger = dragging && event.getY() - y >= threshold;
                reset();
                if (trigger && refresh != null) refresh.run();
                break;
            default:
                reset();
        }
        return true;
    }
}
