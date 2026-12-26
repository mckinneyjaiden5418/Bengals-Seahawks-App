package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.snackbar.Snackbar;
import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.Sources;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SourceControls {
    private final AppCompatActivity activity;
    private final SharedPreferences prefs;
    private final NewsViewModel model;
    private final ArticleAdapter adapter;
    private final TextView sources;

    public SourceControls(AppCompatActivity activity, NewsViewModel model, ArticleAdapter adapter) {
        this.activity = activity;
        this.model = model;
        this.adapter = adapter;
        prefs = activity.getSharedPreferences("sources", 0);
        sources = activity.findViewById(R.id.sources);
        sources.setOnClickListener(v -> publishers(team()));
        activity.findViewById(R.id.rumors).setOnClickListener(v -> rumors(team()));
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
        adapter.submitList(rows == null ? null : visible);
        TextView empty = activity.findViewById(R.id.empty_message);
        empty.setText(saved ? R.string.empty_saved
                : trusted ? R.string.filtered_empty : R.string.empty_feed);
        empty.setVisibility(rows != null && visible.isEmpty() ? View.VISIBLE : View.GONE);
        activity.findViewById(R.id.article_list).setVisibility(visible.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void publishers(Team team) {
        Set<String> selected = choices(team);
        String[] domains = Sources.choices(team, selected, model.getArticles().getValue())
                .toArray(new String[0]);
        boolean[] checked = new boolean[domains.length];
        for (int i = 0; i < domains.length; i++) checked[i] = selected.contains(domains[i]);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.trusted_title, team.getDisplayName()))
                .setMultiChoiceItems(domains, checked, (d, i, on) -> {
                    if (on) selected.add(domains[i]); else selected.remove(domains[i]);
                    ((AlertDialog) d).getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!selected.isEmpty());
                })
                .setPositiveButton(R.string.only_trusted, (d, w) -> {
                    prefs.edit().putBoolean("only_" + team, true)
                            .putStringSet("domains_" + team, selected).apply();
                    render();
                })
                .setNeutralButton(R.string.show_all, (d, w) -> {
                    prefs.edit().putBoolean("only_" + team, false).apply();
                    render();
                })
                .setNegativeButton(android.R.string.cancel, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!selected.isEmpty());
    }

    private void rumors(Team team) {
        String[] handles = Sources.reporters(team);
        String key = "reporters_" + team;
        Set<String> selected = new HashSet<>(prefs.getStringSet(key, new HashSet<>(Arrays.asList(handles))));
        ScrollView scroll = new ScrollView(activity);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        list.setPadding(pad, pad / 2, pad, 0);
        scroll.addView(list);
        TextView note = new TextView(activity);
        note.setText(R.string.rumor_note);
        list.addView(note);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.rumor_title, team.getDisplayName()))
                .setView(scroll)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.open_x, (d, w) -> {
                    prefs.edit().putStringSet(key, selected).apply();
                    Uri search = Uri.parse("https://x.com/search").buildUpon()
                            .appendQueryParameter("q", Sources.query(team, selected))
                            .appendQueryParameter("f", "live").build();
                    try {
                        activity.startActivity(new Intent(Intent.ACTION_VIEW, search));
                    } catch (ActivityNotFoundException e) {
                        Snackbar.make(sources, R.string.x_unavailable, Snackbar.LENGTH_LONG).show();
                    }
                }).create();
        for (String handle : handles) {
            CheckBox box = new CheckBox(activity);
            box.setText("@" + handle);
            box.setMinHeight(Math.round(48 * activity.getResources().getDisplayMetrics().density));
            box.setChecked(selected.contains(handle));
            box.setOnCheckedChangeListener((v, on) -> {
                if (on) selected.add(handle); else selected.remove(handle);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!Sources.query(team, selected).isEmpty());
            });
            list.addView(box);
        }
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!Sources.query(team, selected).isEmpty());
    }
}
