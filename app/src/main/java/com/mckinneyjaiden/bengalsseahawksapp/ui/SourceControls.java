package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.Sources;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import com.mckinneyjaiden.bengalsseahawksapp.model.StoryGroups;

import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SourceControls {
    private final AppCompatActivity activity;
    private final SharedPreferences prefs;
    private final NewsViewModel model;
    private final ArticleAdapter adapter;
    private final TextView sources;
    private AlertDialog active;
    private Bundle pending;
    private final ExecutorService grouping = Executors.newSingleThreadExecutor();
    private Future<?> task;
    private int generation;

    public SourceControls(AppCompatActivity activity, NewsViewModel model, ArticleAdapter adapter) {
        this.activity = activity;
        this.model = model;
        this.adapter = adapter;
        prefs = activity.getSharedPreferences("sources", 0);
        sources = activity.findViewById(R.id.sources);
        sources.setOnClickListener(v -> publishers(team(), null));
        model.getFilter().observe(activity, filter ->
                activity.findViewById(R.id.source_bar).setVisibility(
                        filter == NewsViewModel.Filter.SAVED ? View.GONE : View.VISIBLE));
        model.getArticles().observe(activity, rows -> render());
    }

    private Team team() {
        return model.getFilter().getValue() == NewsViewModel.Filter.SEAHAWKS
                ? Team.SEAHAWKS : Team.BENGALS;
    }

    private Set<String> choices(Team team) {
        return new HashSet<>(prefs.getStringSet("domains_" + team, Sources.defaults(team)));
    }

    private void changeSources() {
        adapter.clearPosition();
        adapter.showGroups(Collections.emptyList());
        render();
    }

    private void render() {
        List<ArticleEntity> rows = model.getArticles().getValue();
        boolean saved = model.getFilter().getValue() == NewsViewModel.Filter.SAVED;
        Team team = team();
        boolean trusted = !saved && prefs.getBoolean("only_" + team, false);
        Set<String> allowed = choices(team);
        sources.setText(trusted ? activity.getString(R.string.trusted_count, allowed.size())
                : activity.getString(R.string.all_sources));
        List<ArticleEntity> visible = new ArrayList<>();
        if (rows != null) {
            for (ArticleEntity row : rows) {
                if (Sources.visible(row, saved, trusted, allowed)) visible.add(row);
            }
        }
        int request = ++generation;
        if (task != null) task.cancel(false);
        if (visible.isEmpty()) {
            adapter.showGroups(Collections.emptyList());
        } else {
            task = grouping.submit(() -> {
                List<StoryGroups.Group> groups = StoryGroups.group(visible, saved);
                activity.runOnUiThread(() -> {
                    if (request == generation) adapter.showGroups(groups);
                });
            });
        }
        TextView empty = activity.findViewById(R.id.empty_message);
        empty.setText(saved ? R.string.empty_saved
                : trusted ? R.string.filtered_empty : R.string.empty_feed);
        empty.setVisibility(rows != null && visible.isEmpty() ? View.VISIBLE : View.GONE);
        activity.findViewById(R.id.article_list).setVisibility(visible.isEmpty() ? View.GONE : View.VISIBLE);
    }

    public void saveState(Bundle out) {
        if (pending != null) out.putBundle("sourceDialog", new Bundle(pending));
    }

    public void restore(Bundle state) {
        Bundle draft = state == null ? null : state.getBundle("sourceDialog");
        if (draft == null) return;
        Team target = Team.valueOf(draft.getString("team"));
        publishers(target, draft);
    }

    public void close() {
        generation++;
        grouping.shutdownNow();
        if (active != null) active.dismiss();
    }

    private void track(AlertDialog dialog, Team team, String[] options, Set<String> selected) {
        active = dialog;
        pending = new Bundle();
        pending.putString("team", team.name());
        pending.putStringArray("options", options);
        pending.putStringArrayList("selected", new ArrayList<>(selected));
        dialog.setOnDismissListener(d -> {
            if (active == dialog) {
                active = null;
                pending = null;
            }
        });
    }

    private void publishers(Team team, Bundle draft) {
        Set<String> selected = draft == null ? choices(team)
                : new HashSet<>(draft.getStringArrayList("selected"));
        String[] domains = draft == null
                ? Sources.choices(team, selected, model.getArticles().getValue()).toArray(new String[0])
                : draft.getStringArray("options");
        boolean[] checked = new boolean[domains.length];
        for (int i = 0; i < domains.length; i++) checked[i] = selected.contains(domains[i]);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.trusted_title, team.getDisplayName()))
                .setMultiChoiceItems(domains, checked, (d, i, on) -> {
                    if (on) selected.add(domains[i]); else selected.remove(domains[i]);
                    pending.putStringArrayList("selected", new ArrayList<>(selected));
                    ((AlertDialog) d).getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!selected.isEmpty());
                })
                .setPositiveButton(R.string.only_trusted, (d, w) -> {
                    prefs.edit().putBoolean("only_" + team, true)
                            .putStringSet("domains_" + team, selected).apply();
                    changeSources();
                })
                .setNeutralButton(R.string.show_all, (d, w) -> {
                    prefs.edit().putBoolean("only_" + team, false).apply();
                    changeSources();
                })
                .setNegativeButton(android.R.string.cancel, null).show();
        track(dialog, team, domains, selected);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!selected.isEmpty());
    }
}
