package com.paysound.app;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.text.DateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PaymentListenerService extends NotificationListenerService {

    private static final String GPAY    = "com.google.android.apps.nbu.paisa.user";
    private static final String PHONEPE = "com.phonepe.app";
    private static final String PAYTM   = "net.one97.paytm";
    // SMS apps: bank "credited" messages arrive here (no SMS permission needed)
    private static final java.util.Set<String> SMS_APPS = new java.util.HashSet<>(java.util.Arrays.asList(
            "com.google.android.apps.messaging", "com.samsung.android.messaging",
            "com.android.mms", "com.oneplus.mms", "com.miui.mms", "com.android.messaging"));

    // ₹500, ₹ 1,250.50, Rs. 500, INR 500
    private static final Pattern AMOUNT = Pattern.compile(
            "(?:₹|rs\\.?|inr)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE);

    // incoming-money words
    private static final Pattern INCOMING = Pattern.compile(
            "received|paid you|sent you|credited|got ₹|has paid|ലഭിച്ചു|ലഭിച്ചിരിക്കുന്നു",
            Pattern.CASE_INSENSITIVE);

    // outgoing / not-a-payment words to ignore
    private static final Pattern IGNORE = Pattern.compile(
            "you paid|you sent|debited|otp|request|requested|reminder|cashback|reward|offer|failed|declined|bill|due",
            Pattern.CASE_INSENSITIVE);

    private final Map<String, Long> recent = new HashMap<>();

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (!Prefs.enabled(this)) return;
        String pkg = sbn.getPackageName();
        String app;
        if (GPAY.equals(pkg)) app = "Google Pay";
        else if (Prefs.others(this) && PHONEPE.equals(pkg)) app = "PhonePe";
        else if (Prefs.others(this) && PAYTM.equals(pkg)) app = "Paytm";
        else if (Prefs.bank(this) && SMS_APPS.contains(pkg)) app = "Bank";
        else return;

        Notification n = sbn.getNotification();
        if (n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle e = n.extras;
        String title = str(e.getCharSequence(Notification.EXTRA_TITLE));
        String body  = str(e.getCharSequence(Notification.EXTRA_TEXT));
        String big   = str(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
        String all = (title + " " + body + " " + big).trim();
        if (all.isEmpty()) return;

        if (IGNORE.matcher(all).find()) return;
        if (!INCOMING.matcher(all).find()) return;
        // for SMS, only bank-style credit alerts (avoid friends' chats mentioning money)
        if (app.equals("Bank") && !all.toLowerCase(Locale.ROOT).matches("(?s).*(credited|a/c|acct|account).*")) return;

        Matcher m = AMOUNT.matcher(all);
        if (!m.find()) return;
        String amount = m.group(1);

        // same payment often re-posts its notification; speak it only once
        // GPay alert + bank SMS for the same payment: amount-only key, 2 min window
        String key = amount.replace(",", "");
        long now = System.currentTimeMillis();
        Long prev = recent.get(key);
        if (prev != null && now - prev < 120_000) return;
        recent.put(key, now);
        if (recent.size() > 50) recent.clear();

        Announcer.get(this).announce(amount, app);
        String time = DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault()).format(new Date());
        Prefs.setLast(this, "അവസാനം കേട്ടത്: ₹" + amount + " (" + app + ") – " + time);
    }

    private static String str(CharSequence c) { return c == null ? "" : c.toString(); }
}
