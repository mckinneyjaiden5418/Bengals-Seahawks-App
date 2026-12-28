package com.mckinneyjaiden.bengalsseahawksapp;

import com.mckinneyjaiden.bengalsseahawksapp.updates.UpdateDialog;
import com.mckinneyjaiden.bengalsseahawksapp.updates.UpdateWorker;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.snackbar.Snackbar;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.alerts.AlertDialogFragment;
import com.mckinneyjaiden.bengalsseahawksapp.alerts.NewsAlerts;
import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleLinks;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;
import com.mckinneyjaiden.bengalsseahawksapp.ui.ArticleAdapter;
import com.mckinneyjaiden.bengalsseahawksapp.ui.ArticleReader;
import com.mckinneyjaiden.bengalsseahawksapp.ui.NewsViewModel;
import com.mckinneyjaiden.bengalsseahawksapp.ui.SourceControls;


public class MainActivity extends AppCompatActivity implements ArticleAdapter.Listener {
    private SourceControls sourceControls;
    private SharedPreferences appearance;
    private ArticleAdapter adapter;
    private NewsViewModel viewModel;
    private ProgressBar loading;
    private ImageButton refreshButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appearance = getSharedPreferences("appearance", MODE_PRIVATE);
        getDelegate().setLocalNightMode(appearance.getInt("night", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        applySystemBarInsets();

        viewModel = new ViewModelProvider(this).get(NewsViewModel.class);
        loading = findViewById(R.id.loading);
        refreshButton = findViewById(R.id.refresh_button);

        findViewById(R.id.appearance_button).setOnClickListener(v -> showAppearance());
        RecyclerView articleList = findViewById(R.id.article_list);
        adapter = new ArticleAdapter(this, articleList, savedInstanceState);
        articleList.setAdapter(adapter);
        com.mckinneyjaiden.bengalsseahawksapp.ui.PullRefreshLayout pull = findViewById(R.id.pull_refresh);
        pull.setRefreshAction(viewModel::refresh);

        MaterialButtonToggleGroup filters = findViewById(R.id.team_filters);
        if (savedInstanceState != null && savedInstanceState.containsKey("activeFeed")) {
            viewModel.selectFilter(NewsViewModel.Filter.valueOf(savedInstanceState.getString("activeFeed")));
        } else if (Team.SEAHAWKS.name().equals(getIntent().getStringExtra(NewsAlerts.EXTRA_TEAM))) {
            viewModel.selectFilter(NewsViewModel.Filter.SEAHAWKS);
        }
        findViewById(R.id.game_day).setOnClickListener(v -> {
            Team team = viewModel.getFilter().getValue() == NewsViewModel.Filter.SEAHAWKS
                    ? Team.SEAHAWKS : Team.BENGALS;
            startActivity(new android.content.Intent(this,
                    com.mckinneyjaiden.bengalsseahawksapp.ui.GameDayActivity.class)
                    .putExtra("team", team.name()));
        });
        findViewById(R.id.alerts).setOnClickListener(v -> {
            Team team = viewModel.getFilter().getValue() == NewsViewModel.Filter.SEAHAWKS
                    ? Team.SEAHAWKS : Team.BENGALS;
            AlertDialogFragment.forTeam(team).show(getSupportFragmentManager(), "alerts");
        });
        NewsViewModel.Filter current = viewModel.getFilter().getValue();
        filters.check(current == NewsViewModel.Filter.SEAHAWKS ? R.id.filter_seahawks
                : current == NewsViewModel.Filter.SAVED ? R.id.filter_saved : R.id.filter_bengals);
        viewModel.getFilter().observe(this, selected -> {
            styleHeader(selected);
            pull.setFeedEnabled(selected != NewsViewModel.Filter.SAVED);
        });
        filters.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            NewsViewModel.Filter filter;
            if (checkedId == R.id.filter_seahawks) {
                filter = NewsViewModel.Filter.SEAHAWKS;
            } else if (checkedId == R.id.filter_saved) {
                filter = NewsViewModel.Filter.SAVED;
            } else {
                filter = NewsViewModel.Filter.BENGALS;
            }
            if (filter != viewModel.getFilter().getValue()) adapter.clearPosition();
            viewModel.selectFilter(filter);
        });
        refreshButton.setOnClickListener(view -> viewModel.refresh());

        sourceControls = new SourceControls(this, viewModel, adapter);
        sourceControls.restore(savedInstanceState);
        viewModel.getRefreshing().observe(this, refreshing -> {
            boolean active = Boolean.TRUE.equals(refreshing);
            loading.setVisibility(active ? View.VISIBLE : View.GONE);
            refreshButton.setEnabled(!active);
            pull.setBusy(active);
        });
        viewModel.getMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Snackbar.make(findViewById(R.id.main), message, Snackbar.LENGTH_LONG).show();
                viewModel.clearMessage();
            }
        });
        viewModel.refreshOnce();
        UpdateWorker.schedule(this);
        if (savedInstanceState == null && UpdateWorker.ACTION.equals(getIntent().getAction())) {
            showUpdates();
        }
    }

    @Override
    public void onOpen(ArticleEntity article, boolean external) {
        ArticleLinks.Result result = ArticleReader.open(this, article.url, external);
        if (result == ArticleLinks.Result.INVALID) showMessage(getString(R.string.invalid_article_link));
        if (result == ArticleLinks.Result.UNAVAILABLE) showMessage(getString(R.string.browser_unavailable));
    }

    @Override
    public void onToggleBookmark(ArticleEntity article) {
        viewModel.toggleBookmark(article);
    }

    private void applySystemBarInsets() {
        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle outState) {
        outState.putString("activeFeed", viewModel.getFilter().getValue().name());
        adapter.savePosition(outState);
        sourceControls.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        adapter.refreshBadges(findViewById(R.id.article_list));
    }

    @Override
    protected void onDestroy() {
        sourceControls.close();
        super.onDestroy();
    }

    private void showUpdates() {
        new UpdateDialog().show(getSupportFragmentManager(), "updates");
    }

    private void showAppearance() {
        RadioGroup modes = new RadioGroup(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        modes.setPadding(pad, 0, pad, 0);
        int[] values = {AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
                AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES};
        int[] labels = {R.string.system, R.string.light, R.string.dark};
        for (int i = 0; i < labels.length; i++) {
            RadioButton button = new RadioButton(this);
            button.setId(View.generateViewId());
            button.setText(labels[i]);
            button.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
            modes.addView(button);
            if (values[i] == getDelegate().getLocalNightMode()) modes.check(button.getId());
        }
        CheckBox colors = new CheckBox(this);
        colors.setText(R.string.team_colors);
        colors.setChecked(appearance.getBoolean("colors", true));
        modes.addView(colors);
        MaterialButton updates = new MaterialButton(this);
        updates.setText(R.string.check_updates);
        modes.addView(updates);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(modes);
        AlertDialog settings = new AlertDialog.Builder(this).setTitle(R.string.appearance).setView(scroll)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.apply, (dialog, which) -> {
                    int index = modes.indexOfChild(modes.findViewById(modes.getCheckedRadioButtonId()));
                    int night = values[index];
                    appearance.edit().putInt("night", night).putBoolean("colors", colors.isChecked()).apply();
                    styleHeader(viewModel.getFilter().getValue());
                    getDelegate().setLocalNightMode(night);
                }).show();
        updates.setOnClickListener(v -> {
            settings.dismiss();
            showUpdates();
        });
    }

    private void styleHeader(NewsViewModel.Filter selected) {
        boolean saved = selected == NewsViewModel.Filter.SAVED;
        boolean cin = selected == NewsViewModel.Filter.BENGALS;
        boolean team = !saved && appearance.getBoolean("colors", true);
        int background = team ? (cin ? 0xff121212 : 0xff002244) : getColor(R.color.card_background);
        int foreground = team ? Color.WHITE : getColor(R.color.ink);
        int accent = team ? (cin ? 0xffff682f : 0xff83dc37) : foreground;
        int ink = !team ? background : (cin ? Color.BLACK : 0xff002244);
        boolean dark = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int detail = !team ? foreground : dark ? accent : (cin ? 0xffac3500 : 0xff005479);
        adapter.setAccent(detail);
        findViewById(R.id.masthead).setBackgroundColor(background);
        findViewById(R.id.team_filters).setBackgroundColor(background);
        TextView city = findViewById(R.id.city);
        city.setText(saved ? R.string.library : cin ? R.string.city_cin : R.string.city_sea);
        city.setTextColor(accent);
        TextView title = findViewById(R.id.app_title);
        title.setText(saved ? R.string.saved : cin ? R.string.bengals : R.string.seahawks);
        title.setTextColor(foreground);
        ImageView logo = findViewById(R.id.team_logo);
        Glide.with(this).clear(logo);
        logo.setVisibility(saved ? View.GONE : View.VISIBLE);
        if (!saved) {
            Glide.with(this).load("https://a.espncdn.com/i/teamlogos/nfl/500/"
                    + (cin ? "cin" : "sea") + ".png").into(logo);
        }
        refreshButton.setColorFilter(foreground);
        ((ImageButton) findViewById(R.id.appearance_button)).setColorFilter(foreground);
        loading.setIndeterminateTintList(ColorStateList.valueOf(detail));
        int active = saved ? R.id.filter_saved : cin ? R.id.filter_bengals : R.id.filter_seahawks;
        for (int id : new int[]{R.id.filter_bengals, R.id.filter_seahawks, R.id.filter_saved}) {
            MaterialButton tab = findViewById(id);
            tab.setBackgroundTintList(ColorStateList.valueOf(id == active ? accent : background));
            tab.setTextColor(id == active ? ink : foreground);
        }
    }

    private void showMessage(String message) {
        Snackbar.make(findViewById(R.id.main), message, Snackbar.LENGTH_LONG).show();
    }
}
