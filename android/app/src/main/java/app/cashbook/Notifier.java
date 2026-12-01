package app.cashbook;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.Locale;

/** Phone notifications: payment reminders scheduled by the page, and low-balance alerts. */
final class Notifier {
    private static final String CHANNEL = "alerts";

    private Notifier() { }

    static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Payments and balances", NotificationManager.IMPORTANCE_DEFAULT));
        }
    }

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    static void show(Context c, int id, String title, String text) {
        if (!allowed(c)) return;
        ensureChannel(c);
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(id, n);
    }

    static String inr(double v) {
        NumberFormat f = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));
        f.setMaximumFractionDigits(v % 1 == 0 ? 0 : 2);
        return f.format(v);
    }

    /* ---- reminders: the page sends the list; alarms fire them ---- */

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("reminders", Context.MODE_PRIVATE); }

    static void setReminders(Context c, String json) {
        prefs(c).edit().putString("list", json).apply();
        schedule(c);
    }

    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        SharedPreferences p = prefs(c);
        int old = p.getInt("n", 0);
        for (int i = 0; i < old; i++) am.cancel(pending(c, i, null, null));
        JSONArray arr;
        try { arr = new JSONArray(p.getString("list", "[]")); } catch (Exception e) { arr = new JSONArray(); }
        long now = System.currentTimeMillis();
        int n = 0;
        for (int i = 0; i < arr.length() && n < 60; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || o.optLong("at") <= now) continue;
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, o.optLong("at"), pending(c, n++, o.optString("title"), o.optString("text")));
        }
        p.edit().putInt("n", n).apply();
    }

    private static PendingIntent pending(Context c, int i, String title, String text) {
        Intent it = new Intent(c, ReminderReceiver.class).setAction("app.cashbook.REMIND." + i);
        if (title != null) it.putExtra("title", title).putExtra("text", text);
        return PendingIntent.getBroadcast(c, 100 + i, it, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
