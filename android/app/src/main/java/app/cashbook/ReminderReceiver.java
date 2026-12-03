package app.cashbook;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires a payment reminder the page scheduled. Not exported: only this app's alarms reach it. */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String title = i.getStringExtra("title"), text = i.getStringExtra("text");
        if (title != null) Notifier.show(c, ("r" + title).hashCode(), title, text == null ? "" : text);
    }
}
