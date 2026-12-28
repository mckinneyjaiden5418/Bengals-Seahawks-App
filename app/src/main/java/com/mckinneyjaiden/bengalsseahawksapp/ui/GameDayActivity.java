package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.data.repository.GameRepository;
import com.mckinneyjaiden.bengalsseahawksapp.model.GameDay;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.util.TimeZone;

public final class GameDayActivity extends AppCompatActivity {
    private final Handler timer = new Handler(Looper.getMainLooper());
    private GameRepository repository;
    private GameDay board;
    private SharedPreferences settings;
    private TextView status, games, standings, injuries;
    private MaterialButton refresh;
    private boolean failed;
    private AlertDialog setup;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!failed && configured() && board.due(System.currentTimeMillis())) load();
            else render(board, false, failed);
        }
    };

    @Override protected void onCreate(Bundle state) {
        getDelegate().setLocalNightMode(getSharedPreferences("appearance", MODE_PRIVATE)
                .getInt("night", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
        super.onCreate(state);
        Team team = Team.valueOf(getIntent().getStringExtra("team"));
        repository = new GameRepository(this, team);
        settings = getSharedPreferences("game_connection", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        scroll.setId(R.id.game_scroll);
        scroll.setBackgroundColor(getColor(R.color.app_background));
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        LinearLayout content = column();
        scroll.addView(content);
        text(content, team.getDisplayName() + " · Game day", 24);
        text(content, "Statpad · Times shown locally unless marked ET. Scores may lag.", 14);
        LinearLayout actions = new LinearLayout(this);
        content.addView(actions);
        button(actions, "Back", v -> finish());
        refresh = button(actions, "Refresh", v -> load());
        button(actions, "Setup", v -> configure());
        status = text(content, "", 15);
        games = section(content, "Schedule & scores");
        standings = section(content, team == Team.BENGALS ? "AFC North" : "NFC West");
        injuries = section(content, "Injury report");
        setContentView(scroll);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        layout.setPadding(pad, pad, pad, pad);
        return layout;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(LinearLayout layout, String title, int size) {
        TextView view = new TextView(this);
        view.setText(title);
        view.setTextSize(size);
        view.setTextColor(getColor(R.color.ink));
        view.setPadding(0, dp(8), 0, dp(8));
        layout.addView(view);
        return view;
    }

    private TextView section(LinearLayout layout, String title) {
        TextView heading = text(layout, title, 21);
        ViewCompat.setAccessibilityHeading(heading, true);
        TextView body = text(layout, "Loading…", 16);
        body.setBackgroundColor(getColor(R.color.card_background));
        int pad = dp(14);
        body.setPadding(pad, pad, pad, pad);
        return body;
    }

    private MaterialButton button(LinearLayout layout, String title, View.OnClickListener action) {
        MaterialButton button = new MaterialButton(this);
        button.setText(title);
        button.setPadding(dp(4), dp(8), dp(4), dp(8));
        button.setMinHeight(dp(48));
        button.setOnClickListener(action);
        layout.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        return button;
    }

    private boolean configured() { return settings.contains("host"); }

    private void configure() {
        LinearLayout form = column();
        text(form, "Enter your Cloudflare Worker hostname and private app code. Keep the Statpad key on the Worker.", 16);
        EditText host = new EditText(this);
        host.setHint("name.account.workers.dev");
        host.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        host.setText(settings.getString("host", ""));
        form.addView(host);
        EditText code = new EditText(this);
        code.setHint("App code");
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        code.setSaveEnabled(false);
        form.addView(code);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        setup = new AlertDialog.Builder(this).setTitle("Connect game day").setView(scroll)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton("Disconnect", (d,w) -> { settings.edit().clear().apply(); load(); })
                .setPositiveButton("Connect", null).show();
        setup.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String domain = host.getText().toString().trim();
            String token = code.getText().toString().trim();
            if (!GameDay.validHost(domain)) host.setError("Enter only the workers.dev hostname");
            else if (!token.matches("[a-f0-9]{32}")) code.setError("Enter your 32-character app code");
            else {
                settings.edit().putString("host", domain).putString("code", token).apply();
                setup.dismiss();
                load();
            }
        });
    }

    private void load() {
        timer.removeCallbacks(tick);
        refresh.setEnabled(false);
        repository.load(settings.getString("host", ""), settings.getString("code", ""), this::render);
    }

    private void render(GameDay result, boolean loading, boolean error) {
        board = result;
        failed = error;
        refresh.setEnabled(!loading && configured());
        status.setText(!configured() ? "Tap Setup to connect your game-day Worker."
                : loading ? "Checking for updates…" : error ? "Refresh failed. Check your connection and setup."
                : "Times below show the last successful check for each section.");
        long now = System.currentTimeMillis();
        TimeZone zone = TimeZone.getDefault();
        games.setText(board.display("games", now, error || !configured(), zone));
        standings.setText(board.display("standings", now, error || !configured(), zone));
        injuries.setText(board.display("injuries", now, error || !configured(), zone));
        timer.removeCallbacks(tick);
        if (!loading && configured()) timer.postDelayed(tick, GameDay.INTERVAL);
    }

    @Override protected void onStart() { super.onStart(); load(); }

    @Override protected void onStop() {
        timer.removeCallbacks(tick);
        repository.stop();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (setup != null) setup.dismiss();
        super.onDestroy();
    }
}
