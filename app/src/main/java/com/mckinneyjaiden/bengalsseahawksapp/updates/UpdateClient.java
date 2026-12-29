package com.mckinneyjaiden.bengalsseahawksapp.updates;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import androidx.core.content.pm.PackageInfoCompat;

import com.mckinneyjaiden.bengalsseahawksapp.BuildConfig;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import javax.net.ssl.HttpsURLConnection;

final class UpdateClient {
    private static HttpsURLConnection open(String url) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(20000);
        connection.setUseCaches(false);
        connection.setRequestProperty("User-Agent", "BengalsSeahawksNews/" + BuildConfig.VERSION_NAME);
        return connection;
    }

    static void cleanCache(Context context) {
        File[] files = new File(context.getCacheDir(), "updates").listFiles();
        if (files == null) return;
        long stale = System.currentTimeMillis() - java.util.concurrent.TimeUnit.DAYS.toMillis(1);
        for (File file : files) {
            String name = file.getName();
            if (name.endsWith(".part.apk") && file.lastModified() < stale) file.delete();
            if (name.matches("[1-9][0-9]{0,8}-[a-f0-9]{64}[.]apk")
                    && Integer.parseInt(name.substring(0, name.indexOf('-'))) <= BuildConfig.VERSION_CODE) {
                file.delete();
            }
        }
    }

    static Release latest() throws IOException, JSONException {
        HttpsURLConnection connection = open("https://api.github.com/repos/" + Release.REPO + "/releases/latest");
        try {
            int status = connection.getResponseCode();
            if (status == 404) return null;
            if (status != 200) throw new IOException("Release check failed");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            copy(connection, bytes, 512 * 1024);
            return Release.parse(bytes.toString(StandardCharsets.UTF_8.name()), BuildConfig.VERSION_CODE);
        } finally {
            connection.disconnect();
        }
    }

    private static void copy(HttpsURLConnection connection, OutputStream out, int limit) throws IOException {
        try (InputStream input = connection.getInputStream()) {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) != -1) {
                limit -= count;
                if (limit < 0 || Thread.currentThread().isInterrupted()) throw new IOException("Interrupted");
                out.write(buffer, 0, count);
            }
        }
    }

    static File download(Context context, Release release) throws IOException, PackageManager.NameNotFoundException,
            NoSuchAlgorithmException {
        File dir = new File(context.getCacheDir(), "updates");
        if (!dir.mkdirs() && !dir.isDirectory()) throw new IOException("No cache");
        File apk = new File(dir, release.code + "-" + release.digest + ".apk");
        if (apk.exists() && valid(context, release, apk)) return apk;
        File temp = File.createTempFile("update", ".part.apk", dir);
        HttpsURLConnection connection = open(release.url);
        try {
            if (connection.getResponseCode() != 200) throw new IOException("Download failed");
            try (FileOutputStream output = new FileOutputStream(temp)) {
                copy(connection, output, release.size);
            }
            if (!valid(context, release, temp) || !temp.renameTo(apk)) throw new IOException("Invalid APK");
            return apk;
        } finally {
            connection.disconnect();
            temp.delete();
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean valid(Context context, Release release, File apk) throws IOException,
            PackageManager.NameNotFoundException, NoSuchAlgorithmException {
        if (apk.length() != release.size) return false;
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new java.io.FileInputStream(apk)) {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder actual = new StringBuilder();
        for (byte b : digest.digest()) actual.append(String.format(java.util.Locale.ROOT, "%02x", b));
        if (!release.digest.contentEquals(actual)) return false;
        PackageManager pm = context.getPackageManager();
        PackageInfo installed = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNATURES);
        PackageInfo candidate = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES);
        return candidate != null && candidate.applicationInfo != null
                && release.matches(installed.packageName, candidate.packageName,
                PackageInfoCompat.getLongVersionCode(candidate), installed.signatures, candidate.signatures,
                (candidate.applicationInfo.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0);
    }
}
