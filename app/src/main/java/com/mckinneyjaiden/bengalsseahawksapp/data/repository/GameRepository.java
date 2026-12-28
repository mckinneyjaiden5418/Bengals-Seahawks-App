package com.mckinneyjaiden.bengalsseahawksapp.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.GameDatabase;
import com.mckinneyjaiden.bengalsseahawksapp.model.GameDay;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.HttpsURLConnection;

public final class GameRepository {
    public interface Listener {
        void show(GameDay board, boolean loading, boolean failed);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Context context;
    private final Team team;
    private volatile int generation;

    public GameRepository(Context context, Team team) {
        this.context = context.getApplicationContext();
        this.team = team;
    }

    public void stop() { generation++; }

    public void load(String host, String code, Listener listener) {
        int request = ++generation;
        IO.execute(() -> {
            if (generation != request) return;
            GameDay board = new GameDay(team);
            try {
                GameDatabase.Snapshot row = GameDatabase.open(context).load(board.team);
                if (row != null) board = board.merge(row.body, System.currentTimeMillis());
            } catch (Exception ignored) {
                // A damaged cache should not disable the network view.
            }
            boolean configured = GameDay.validHost(host) && !code.isEmpty();
            deliver(request, listener, board, configured, false);
            if (!configured || request != generation) return;
            try {
                board = board.merge(download(host, code, board.team), System.currentTimeMillis());
                GameDatabase.Snapshot row = new GameDatabase.Snapshot();
                row.team = board.team;
                row.body = board.encode();
                GameDatabase.open(context).save(row);
                deliver(request, listener, board, false, false);
            } catch (Exception unavailable) {
                deliver(request, listener, board, false, true);
            }
        });
    }

    private void deliver(int request, Listener listener, GameDay board, boolean loading, boolean failed) {
        main.post(() -> {
            if (request == generation) listener.show(board, loading, failed);
        });
    }

    private static String download(String host, String code, String team) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(
                "https://" + host + "/v1/" + team).openConnection();
        try {
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(30000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Authorization", "Bearer " + code);
            if (connection.getResponseCode() != 200) throw new IOException("Worker unavailable");
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                while ((n = input.read(buffer)) != -1) {
                    if (bytes.size() + n > 131072) throw new IOException("Oversized board");
                    bytes.write(buffer, 0, n);
                }
                return bytes.toString(StandardCharsets.UTF_8.name());
            }
        } finally {
            connection.disconnect();
        }
    }
}
