package com.autopost.reels;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

final class UpdateManager {
    interface Callback {
        void status(String text, int percent);
        void done(UpdateManifest manifest);
    }

    static final class DownloadTask implements Runnable {
        private final Context app;
        private final UpdateManifest manifest;
        private final WeakReference<Callback> callback;
        private final AtomicBoolean cancelled = new AtomicBoolean();
        private volatile HttpURLConnection connection;
        private volatile File file;
        private volatile boolean sessionCommitted;
        private long lastProgressAt;
        private int lastProgress = -1;

        private DownloadTask(Context context, UpdateManifest manifest, Callback callback) {
            this.app = context.getApplicationContext();
            this.manifest = manifest;
            this.callback = new WeakReference<>(callback);
        }

        void cancel() {
            if (sessionCommitted) return;
            cancelled.set(true);
            HttpURLConnection active = connection;
            if (active != null) active.disconnect();
            File partial = file;
            if (partial != null) partial.delete();
        }

        boolean isCancelled() {
            return cancelled.get();
        }

        boolean isCommitted() {
            return sessionCommitted;
        }

        @Override
        public void run() {
            file = new File(app.getCacheDir(), "fbauto-update.apk");
            try {
                checkCancelled();
                HttpURLConnection response = openFollowing(manifest.url, this);
                long total = 0;
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = response.getInputStream(); FileOutputStream out = new FileOutputStream(file)) {
                    byte[] buffer = new byte[32 * 1024];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        checkCancelled();
                        total += read;
                        if (total > manifest.bytes) throw new IOException("Size mismatch.");
                        digest.update(buffer, 0, read);
                        out.write(buffer, 0, read);
                        reportProgress(total);
                    }
                    out.getFD().sync();
                } finally {
                    response.disconnect();
                    connection = null;
                }

                checkCancelled();
                String actualHash = hex(digest.digest());
                if (!UpdateRules.validLength(total, manifest.bytes) || !actualHash.equalsIgnoreCase(manifest.sha256)) {
                    throw new IOException("Update verification failed.");
                }
                if (!sameInstalledPackage(app, file, manifest.version)) {
                    throw new IOException("Update identity check failed.");
                }
                String blocked = blockReason(app);
                if (blocked != null) throw new IOException(blocked);
                install(app, file, this);
                sessionCommitted = true;
                sendStatus("Confirm the update in Android.", -1);
            } catch (Exception e) {
                sendStatus(e.getMessage() == null ? "Update failed." : e.getMessage(), -1);
            } finally {
                HttpURLConnection active = connection;
                if (active != null) active.disconnect();
                File finished = file;
                if (finished != null) finished.delete();
            }
        }

        private void checkCancelled() throws IOException {
            if (cancelled.get()) throw new IOException("Update canceled.");
        }

        private void reportProgress(long total) {
            long now = android.os.SystemClock.elapsedRealtime();
            int percent = (int) Math.min(100, total * 100 / manifest.bytes);
            if (percent == 100 || percent != lastProgress && now - lastProgressAt >= 150) {
                lastProgress = percent;
                lastProgressAt = now;
                sendStatus("Downloading update...", percent);
            }
        }

        private void sendStatus(String text, int percent) {
            Callback target = callback.get();
            if (target != null && !cancelled.get()) target.status(text, percent);
        }
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final long SITE_MAX_BYTES = 512 * 1024;
    private static final long INSTALL_GUARD_MS = 10 * 60 * 1000L;

    private UpdateManager() {
    }

    static void refresh(Context context, Callback callback) {
        Context app = context.getApplicationContext();
        WeakReference<Callback> target = new WeakReference<>(callback);
        IO.execute(() -> {
            String data = fetchSite();
            if (data != null) UpdateManifest.save(app, data);
            String usable = data == null ? UpdateManifest.cached(app) : data;
            UpdateManifest manifest = usable == null ? null : UpdateManifest.from(usable, "fb-auto");
            Callback listener = target.get();
            if (listener != null) listener.done(manifest);
        });
    }

    static DownloadTask downloadAndInstall(Context context, UpdateManifest manifest, Callback callback) {
        String blocked = blockReason(context);
        if (blocked != null) {
            callback.status(blocked, -1);
            return null;
        }
        if (manifest == null || !UpdateRules.allowedUrl(manifest.url)) {
            callback.status("No update is available.", -1);
            return null;
        }
        DownloadTask task = new DownloadTask(context, manifest, callback);
        IO.execute(task);
        return task;
    }

    static void openInstallPermissionSettings(android.app.Activity activity) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName())));
        }
    }

    static boolean needsInstallPermission(Context context) {
        return Build.VERSION.SDK_INT >= 26 && !context.getPackageManager().canRequestPackageInstalls();
    }

    static String blockReason(Context context) {
        Poster poster = Poster.get();
        if (poster != null && poster.isBusy()) return "A post is running. Try again when it finishes.";
        if (!Prefs.load(context).running) return null;
        if (Scheduler.dueAll(context, false) != null) return "A scheduled post is due now. Try again later.";
        java.util.Calendar next = Scheduler.nextAll(context, null, null);
        long now = System.currentTimeMillis();
        if (next != null && StartupGate.dueSoon(now, next.getTimeInMillis(), INSTALL_GUARD_MS)) {
            return "A scheduled post is due within 10 minutes. Try again later.";
        }
        return null;
    }

    private static String fetchSite() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL("https://adhub.digitalrandom.workers.dev/v1/site").openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(7000);
            connection.setInstanceFollowRedirects(false);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            try (InputStream input = connection.getInputStream()) {
                return readText(input, SITE_MAX_BYTES);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static HttpURLConnection openFollowing(String initial, DownloadTask task) throws IOException {
        if (!UpdateRules.allowedUrl(initial)) throw new IOException("Update URL is not allowed.");
        URL url = new URL(initial);
        for (int redirects = 0; redirects <= 5; redirects++) {
            task.checkCancelled();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            task.connection = connection;
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setInstanceFollowRedirects(false);
            int code = connection.getResponseCode();
            if (code == HttpURLConnection.HTTP_OK) return connection;
            if (code != 301 && code != 302 && code != 303 && code != 307 && code != 308) {
                connection.disconnect();
                throw new IOException("Download failed.");
            }
            String location = connection.getHeaderField("Location");
            connection.disconnect();
            task.connection = null;
            if (redirects == 5 || location == null) throw new IOException("Too many update redirects.");
            url = new URL(url, location);
            if (!UpdateRules.allowedRedirectUrl(url.toString())) throw new IOException("Update redirect is not allowed.");
        }
        throw new IOException("Too many update redirects.");
    }

    private static boolean sameInstalledPackage(Context context, File file, String wantedVersion) throws Exception {
        PackageManager pm = context.getPackageManager();
        PackageInfo installed;
        PackageInfo update;
        if (Build.VERSION.SDK_INT >= 28) {
            installed = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
            update = pm.getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
            if (update == null || installed.signingInfo == null || update.signingInfo == null
                    || !context.getPackageName().equals(update.packageName)
                    || !UpdateRules.validVersion(update.versionName)
                    || UpdateRules.compare(wantedVersion, update.versionName) != 0
                    || update.getLongVersionCode() <= installed.getLongVersionCode()) return false;
            return Arrays.equals(signatures(installed.signingInfo.getApkContentsSigners()),
                    signatures(update.signingInfo.getApkContentsSigners()));
        }
        installed = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNATURES);
        update = pm.getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNATURES);
        return update != null && context.getPackageName().equals(update.packageName)
                && UpdateRules.validVersion(update.versionName)
                && UpdateRules.compare(wantedVersion, update.versionName) == 0
                && update.versionCode > installed.versionCode
                && Arrays.equals(signatures(installed.signatures), signatures(update.signatures));
    }

    private static void install(Context context, File file, DownloadTask task) throws Exception {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        int id = installer.createSession(params);
        PackageInstaller.Session session = null;
        boolean committed = false;
        try {
            session = installer.openSession(id);
            try (InputStream input = new FileInputStream(file);
                 OutputStream output = session.openWrite("update.apk", 0, file.length())) {
                byte[] buffer = new byte[32 * 1024];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    task.checkCancelled();
                    output.write(buffer, 0, read);
                }
                session.fsync(output);
            }
            task.checkCancelled();
            String blocked = blockReason(context);
            if (blocked != null) throw new IOException(blocked);
            Intent result = new Intent(context, InstallStatusReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent status = PendingIntent.getBroadcast(context, id, result, flags);
            session.commit(status.getIntentSender());
            committed = true;
            task.sessionCommitted = true;
        } finally {
            if (!committed) {
                if (session != null) {
                    try {
                        session.abandon();
                    } catch (Exception ignored) {
                    }
                }
                try {
                    installer.abandonSession(id);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static String[] signatures(Signature[] signatures) throws Exception {
        String[] hashes = new String[signatures.length];
        for (int i = 0; i < signatures.length; i++) {
            hashes[i] = hex(MessageDigest.getInstance("SHA-256").digest(signatures[i].toByteArray()));
        }
        Arrays.sort(hashes);
        return hashes;
    }

    private static String hex(byte[] bytes) {
        StringBuilder value = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) value.append(String.format(Locale.ROOT, "%02x", b));
        return value.toString();
    }

    private static String readText(InputStream input, long maxBytes) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        long total = 0;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) throw new IOException("Site response too large.");
            output.write(buffer, 0, read);
        }
        return output.toString("UTF-8");
    }
}
