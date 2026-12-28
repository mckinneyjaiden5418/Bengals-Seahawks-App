package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleSearch;
import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleSearch.Topic;

/** Only the current search and any open draft survive activity recreation. */
final class SearchControls {
    private final AppCompatActivity activity;
    private final Runnable changed;
    private final MaterialButton button;
    private ArticleSearch applied = ArticleSearch.ALL;
    private boolean saved;
    private AlertDialog dialog;

    SearchControls(AppCompatActivity activity, Runnable changed) {
        this.activity = activity;
        this.changed = changed;
        button = activity.findViewById(R.id.search);
        button.setOnClickListener(v -> show(null));
        activity.findViewById(R.id.reset_search).setOnClickListener(v -> apply(ArticleSearch.ALL));
    }

    ArticleSearch current() {
        return applied;
    }

    void selectTab(boolean saved) {
        this.saved = saved;
        button.setText(saved ? activity.getString(R.string.search_saved) : "");
        button.setContentDescription(activity.getString(saved ? R.string.search_saved : R.string.search));
        button.setIconPadding(saved ? Math.round(8 * activity.getResources().getDisplayMetrics().density) : 0);
    }

    void resetTab() {
        close();
        applied = ArticleSearch.ALL;
        updateSummary();
    }

    private void apply(ArticleSearch search) {
        applied = search.active() ? search : ArticleSearch.ALL;
        updateSummary();
        changed.run();
    }

    private int label(Topic topic) {
        switch (topic) {
            case INJURIES: return R.string.injuries;
            case TRANSACTIONS: return R.string.transactions;
            case GAME: return R.string.game_coverage;
            case DRAFT: return R.string.draft_news;
            default: return R.string.all_topics;
        }
    }

    private void updateSummary() {
        activity.findViewById(R.id.search_bar).setVisibility(applied.active() ? View.VISIBLE : View.GONE);
        TextView summary = activity.findViewById(R.id.search_summary);
        String topic = activity.getString(label(applied.topic));
        summary.setText(applied.query.isEmpty() ? topic
                : activity.getString(R.string.search_summary, topic, applied.query));
    }

    private void show(Bundle draft) {
        if (dialog != null) return;
        View content = activity.getLayoutInflater().inflate(R.layout.dialog_search, null);
        TextView scope = content.findViewById(R.id.search_scope);
        scope.setText(saved ? R.string.search_saved_scope : R.string.search_scope);
        EditText query = content.findViewById(R.id.search_query);
        Topic selected = applied.topic;
        if (draft == null) {
            query.setText(applied.query);
            query.setSelection(query.length());
        } else {
            restoreDraft(query, draft);
            selected = Topic.valueOf(draft.getString("draftTopic"));
        }
        RadioGroup topics = content.findViewById(R.id.search_topics);
        for (Topic topic : Topic.values()) {
            RadioButton option = new RadioButton(activity);
            option.setId(View.generateViewId());
            option.setTag(topic);
            option.setText(label(topic));
            option.setMinHeight(Math.round(48 * activity.getResources().getDisplayMetrics().density));
            topics.addView(option);
            if (topic == selected) topics.check(option.getId());
        }
        dialog = new AlertDialog.Builder(activity)
                .setTitle(saved ? R.string.search_saved : R.string.search)
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.reset_search, (d, w) -> apply(ArticleSearch.ALL))
                .setPositiveButton(R.string.apply, (d, w) -> apply(new ArticleSearch(
                        query.getText().toString(), selectedTopic(topics))))
                .setOnDismissListener(d -> { if (dialog == d) dialog = null; })
                .show();
        query.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            return true;
        });
    }

    private Topic selectedTopic(RadioGroup topics) {
        return (Topic) topics.findViewById(topics.getCheckedRadioButtonId()).getTag();
    }

    // Do not normalize an unfinished query. A trailing space may separate the next word.
    static void saveDraft(EditText query, Bundle out) {
        out.putString("draftQuery", query.getText().toString());
        out.putInt("start", Math.max(0, query.getSelectionStart()));
        out.putInt("end", Math.max(0, query.getSelectionEnd()));
    }

    static void restoreDraft(EditText query, Bundle draft) {
        query.setText(draft.getString("draftQuery"));
        query.setSelection(draft.getInt("start"), draft.getInt("end"));
    }

    void save(Bundle out) {
        out.putString("query", applied.query);
        out.putString("topic", applied.topic.name());
        if (dialog != null && dialog.isShowing()) {
            saveDraft(dialog.findViewById(R.id.search_query), out);
            out.putString("draftTopic", selectedTopic(dialog.findViewById(R.id.search_topics)).name());
        }
    }

    void restore(Bundle state) {
        if (state == null || !state.containsKey("topic")) return;
        applied = new ArticleSearch(state.getString("query"), Topic.valueOf(state.getString("topic")));
        updateSummary();
        if (state.containsKey("draftTopic")) {
            show(state);
        }
    }

    void close() {
        if (dialog != null) dialog.dismiss();
    }
}
