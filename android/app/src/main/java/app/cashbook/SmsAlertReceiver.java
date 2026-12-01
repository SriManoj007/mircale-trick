package app.cashbook;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runs even when the app is closed: if a bank SMS reports an available balance below the alert
 * set for that account (matched by the last digits of the account number), notify once.
 * Only the system can deliver SMS_RECEIVED here (the receiver requires BROADCAST_SMS).
 */
public class SmsAlertReceiver extends BroadcastReceiver {
    private static final Pattern BAL = Pattern.compile(
            "(?i)(?:avl|avail(?:able)?|clear|a/c)\\.?\\s*bal(?:ance)?\\b[^₹]{0,40}?(?:INR|Rs\\.?|₹)\\s*([\\d,]+(?:\\.\\d{1,2})?)");
    private static final Pattern ACC = Pattern.compile(
            "(?i)(?:a/c|acct?|account|card)[\\s.:]*(?:(?:no\\.?|number|ending(?: in| with)?)[\\s.:]*)?[x*]+(\\d{3,6})\\b");

    @Override
    public void onReceive(Context c, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        String rules = c.getSharedPreferences("lowrules", Context.MODE_PRIVATE).getString("list", "[]");
        if (rules.length() < 3) return;
        StringBuilder body = new StringBuilder();
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null) return;
        for (SmsMessage m : parts) if (m != null && m.getMessageBody() != null) body.append(m.getMessageBody());
        String s = body.toString();
        Matcher bm = BAL.matcher(s), am = ACC.matcher(s);
        if (!bm.find() || !am.find()) return;
        try {
            double bal = Double.parseDouble(bm.group(1).replace(",", ""));
            String digits = am.group(1), last = digits.substring(Math.max(0, digits.length() - 4));
            JSONArray arr = new JSONArray(rules);
            SharedPreferences st = c.getSharedPreferences("lowstate", Context.MODE_PRIVATE);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.getJSONObject(i);
                String rl = r.getString("last");
                if (!(rl.endsWith(last) || last.endsWith(rl))) continue;
                double low = r.getDouble("low");
                String key = "below_" + rl;
                if (bal < low) {
                    if (!st.getBoolean(key, false)) {
                        st.edit().putBoolean(key, true).apply();
                        Notifier.show(c, ("low" + rl).hashCode(), "Low balance",
                                r.getString("name") + " is down to " + Notifier.inr(bal) + ", below your " + Notifier.inr(low) + " alert.");
                    }
                } else if (st.getBoolean(key, false)) {
                    st.edit().remove(key).apply();
                }
            }
        } catch (Exception ignored) { }
    }
}
