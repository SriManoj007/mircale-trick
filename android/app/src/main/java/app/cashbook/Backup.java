package app.cashbook;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Copies the latest saved book to one file the person picked, normally in Google Drive.
 * The page writes its state to latest.json on every change; an hourly job copies it over
 * when it has changed. Drive keeps the file's earlier versions, so older copies stay reachable.
 */
final class Backup {
    static final int JOB_ID = 1001;
    static final long HOUR = 60L * 60 * 1000;

    private Backup() { }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("backup", Context.MODE_PRIVATE); }

    static File snapshot(Context c) { return new File(c.getFilesDir(), "latest.json"); }

    static boolean isOn(Context c) { return prefs(c).getString("uri", null) != null; }

    static synchronized void saveSnapshot(Context c, String json) throws Exception {
        File tmp = new File(c.getFilesDir(), "latest.json.tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(json.getBytes(StandardCharsets.UTF_8));
            o.getFD().sync();
        }
        if (!tmp.renameTo(snapshot(c))) throw new Exception("Could not save the snapshot");
    }

    static void setTarget(Context c, Uri uri) {
        String auth = uri.getAuthority() == null ? "" : uri.getAuthority();
        prefs(c).edit().clear()
                .putString("uri", uri.toString())
                .putString("name", displayName(c, uri))
                .putBoolean("drive", auth.startsWith("com.google.android.apps.docs"))
                .apply();
        schedule(c);
    }

    static void stop(Context c) {
        String u = prefs(c).getString("uri", null);
        if (u != null) {
            try {
                c.getContentResolver().releasePersistableUriPermission(Uri.parse(u),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception ignored) { }
        }
        prefs(c).edit().clear().apply();
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js != null) js.cancel(JOB_ID);
    }

    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null) return;
        js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, BackupJob.class))
                .setPeriodic(HOUR, 15 * 60 * 1000L)
                .setPersisted(true)
                .build());
    }

    static String status(Context c) {
        SharedPreferences p = prefs(c);
        JSONObject o = new JSONObject();
        try {
            o.put("on", p.getString("uri", null) != null);
            o.put("name", p.getString("name", ""));
            o.put("drive", p.getBoolean("drive", false));
            o.put("last", p.getLong("last", 0));
            o.put("checked", p.getLong("checked", 0));
            o.put("error", p.getString("error", ""));
        } catch (Exception ignored) { }
        return o.toString();
    }

    /** Copies the book if it changed (or always, when forced). Returns null on success, else a reason. */
    static synchronized String run(Context c, boolean force) {
        SharedPreferences p = prefs(c);
        String u = p.getString("uri", null);
        if (u == null) return "Backup is turned off.";
        long now = System.currentTimeMillis();
        File f = snapshot(c);
        if (!f.exists()) {                     // nothing recorded yet
            p.edit().putLong("checked", now).apply();
            return null;
        }
        String err;
        try {
            byte[] data = readAll(f);
            String hash = sha256(data);
            if (!force && hash.equals(p.getString("hash", "")) && p.getString("error", null) == null) {
                p.edit().putLong("checked", now).apply();
                return null;
            }
            Uri uri = Uri.parse(u);
            boolean truncated = true;
            OutputStream o = null;
            try { o = c.getContentResolver().openOutputStream(uri, "wt"); } catch (IllegalArgumentException | UnsupportedOperationException ignored) { }
            if (o == null) { o = c.getContentResolver().openOutputStream(uri, "w"); truncated = false; }
            if (o == null) throw new FileNotFoundException();
            int prev = p.getInt("len", 0);
            try (OutputStream out = o) {
                out.write(data);
                // Without truncation, blank out leftover bytes; JSON ignores trailing spaces.
                if (!truncated && prev > data.length) {
                    byte[] pad = new byte[prev - data.length];
                    Arrays.fill(pad, (byte) ' ');
                    out.write(pad);
                }
            }
            p.edit().putString("hash", hash).putLong("last", now).putLong("checked", now)
                    .putInt("len", truncated ? data.length : Math.max(prev, data.length)).remove("error").apply();
            return null;
        } catch (SecurityException e) {
            err = "The app lost permission to the backup file. Tap Change file and choose it again.";
        } catch (FileNotFoundException e) {
            err = "The backup file could not be found. It may have been deleted. Tap Change file to choose a new one.";
        } catch (Exception e) {
            err = "The backup could not be written. It will try again next hour.";
        }
        p.edit().putString("error", err).putLong("checked", now).apply();
        return err;
    }

    private static String displayName(Context c, Uri uri) {
        try (Cursor cur = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (Exception ignored) { }
        return "MyCashbook-backup.json";
    }

    private static byte[] readAll(File f) throws Exception {
        try (InputStream in = new FileInputStream(f); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static String sha256(byte[] data) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
