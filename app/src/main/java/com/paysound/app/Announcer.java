package com.paysound.app;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;

import java.util.ArrayDeque;
import java.util.Locale;

/** Speaks "₹X received" aloud. Keeps one TextToSpeech engine alive. */
final class Announcer implements TextToSpeech.OnInitListener {
    private static Announcer instance;
    private final Context ctx;
    private final TextToSpeech tts;
    private boolean ready = false;
    private boolean mlAvailable = false;
    private final ArrayDeque<String[]> pending = new ArrayDeque<>();

    static synchronized Announcer get(Context c) {
        if (instance == null) instance = new Announcer(c.getApplicationContext());
        return instance;
    }

    private Announcer(Context c) {
        ctx = c;
        tts = new TextToSpeech(c, this);
    }

    @Override public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS) return;
        tts.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)            // plays even if media volume is low
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        int r = tts.isLanguageAvailable(new Locale("ml", "IN"));
        mlAvailable = r >= TextToSpeech.LANG_AVAILABLE;
        ready = true;
        while (!pending.isEmpty()) { String[] s = pending.poll(); speak(s[0], s[1]); }
    }

    /** amount like "500" or "1,250.50"; app like "Google Pay". */
    void announce(String amount, String app) {
        if (!ready) { pending.add(new String[]{amount, app}); return; }
        speak(amount, app);
    }

    private void speak(String amount, String app) {
        // push alarm volume to max for the announcement, restore it afterwards
        final AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        if (am != null) try {
            final int before = am.getStreamVolume(AudioManager.STREAM_ALARM);
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                try { am.setStreamVolume(AudioManager.STREAM_ALARM, before, 0); } catch (Exception ignored) { }
            }, 9000);
        } catch (Exception ignored) { } // e.g. Do Not Disturb blocks volume changes
        try {
            ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_ALARM, 90);
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 350);
        } catch (Exception ignored) { }

        String clean = amount.replace(",", "");
        String text;
        if (Prefs.malayalam(ctx) && mlAvailable) {
            tts.setLanguage(new Locale("ml", "IN"));
            String appMl = app.equals("Google Pay") ? "ഗൂഗിൾ പേയിൽ"
                         : app.equals("PhonePe") ? "ഫോൺ പേയിൽ"
                         : app.equals("Bank") ? "ബാങ്ക് അക്കൗണ്ടിൽ" : app + "-ൽ";
            text = appMl + " " + clean + " രൂപ കയറി";
        } else {
            tts.setLanguage(new Locale("en", "IN"));
            text = clean + " rupees received " + (app.equals("Bank") ? "in your bank account" : "on " + app);
        }
        tts.setSpeechRate(0.95f);
        tts.speak(text, TextToSpeech.QUEUE_ADD, new Bundle(), "pay" + System.currentTimeMillis());
    }
}
