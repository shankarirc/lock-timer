package com.shanks.locktimer;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Checks GitHub for a newer build and installs it. */
final class Updater {
    private static final String LATEST =
            "https://api.github.com/repos/shankarirc/lock-timer/releases/latest";

    interface CheckResult { void done(int latestVersion, String apkUrl); }
    interface InstallError { void failed(String message); }

    private Updater() {}

    static int currentVersion(Activity a) {
        try {
            return (int) a.getPackageManager()
                    .getPackageInfo(a.getPackageName(), 0).getLongVersionCode();
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    /** Calls back on the UI thread with -1 if the check failed. */
    static void check(Activity a, CheckResult cb) {
        new Thread(() -> {
            int latest = -1;
            String apk = null;
            try {
                HttpURLConnection c = open(LATEST);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                JSONObject j = new JSONObject(new String(readAll(c.getInputStream()), "UTF-8"));
                latest = Integer.parseInt(j.getString("tag_name").replace("build-", ""));
                JSONArray assets = j.getJSONArray("assets");
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject as = assets.getJSONObject(i);
                    if (as.getString("name").endsWith(".apk")) {
                        apk = as.getString("browser_download_url");
                    }
                }
                if (apk == null) latest = -1;
            } catch (Exception e) {
                latest = -1;
            }
            final int l = latest;
            final String u = apk;
            a.runOnUiThread(() -> cb.done(l, u));
        }).start();
    }

    /** Downloads the APK and hands it to Android's installer (you tap Install once). */
    static void install(Activity a, String apkUrl, InstallError err) {
        new Thread(() -> {
            try {
                PackageInstaller pi = a.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                        PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                int id = pi.createSession(params);
                try (PackageInstaller.Session s = pi.openSession(id)) {
                    HttpURLConnection c = open(apkUrl);
                    try (InputStream in = c.getInputStream();
                         OutputStream out = s.openWrite("LockTimer.apk", 0, -1)) {
                        byte[] buf = new byte[65536];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        s.fsync(out);
                    }
                    Intent done = new Intent(a, InstallReceiver.class);
                    PendingIntent p = PendingIntent.getBroadcast(a, 3, done,
                            PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                    s.commit(p.getIntentSender());
                }
            } catch (Exception e) {
                a.runOnUiThread(() -> err.failed("Update failed: " + e.getMessage()));
            }
        }).start();
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        return c;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        try (InputStream i = in; ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = i.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }
}
