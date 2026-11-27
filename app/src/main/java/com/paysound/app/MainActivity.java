package com.paysound.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView status, lastHeard;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        status = findViewById(R.id.status);
        lastHeard = findViewById(R.id.lastHeard);

        Announcer.get(this); // warm up the voice engine

        Button access = findViewById(R.id.btnAccess);
        access.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        Button test = findViewById(R.id.btnTest);
        test.setOnClickListener(v -> Announcer.get(this).announce("500", "Google Pay"));

        Button battery = findViewById(R.id.btnBattery);
        battery.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception ex) {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            }
        });

        bind(R.id.swEnabled, "enabled", Prefs.enabled(this));
        bind(R.id.swMalayalam, "malayalam", Prefs.malayalam(this));
        bind(R.id.swOthers, "others", Prefs.others(this));
        bind(R.id.swBank, "bank", Prefs.bank(this));
    }

    private void bind(int id, String key, boolean value) {
        Switch s = findViewById(id);
        s.setChecked(value);
        s.setOnCheckedChangeListener((btn, on) -> Prefs.set(this, key, on));
    }

    @Override protected void onResume() {
        super.onResume();
        boolean ok = hasAccess();
        status.setText(ok ? "✓ റെഡി – പണം വന്നാൽ ശബ്ദം കേൾക്കും"
                          : "✗ Notification access ഓൺ അല്ല");
        status.setBackgroundColor(ok ? 0xFFDFF5E3 : 0xFFFDE2E2);
        status.setTextColor(ok ? 0xFF1E7B34 : 0xFFB3261E);

        String last = Prefs.last(this);
        lastHeard.setText(last.isEmpty() ? "ഇതുവരെ ഒരു പേയ്മെന്റും കേട്ടിട്ടില്ല" : last);

        if (Build.VERSION.SDK_INT >= 23) {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            Button battery = findViewById(R.id.btnBattery);
            if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName()))
                battery.setText("✓ Battery restriction ഒഴിവാക്കി");
        }
    }

    private boolean hasAccess() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (TextUtils.isEmpty(flat)) return false;
        ComponentName me = new ComponentName(this, PaymentListenerService.class);
        for (String s : flat.split(":")) {
            ComponentName c = ComponentName.unflattenFromString(s);
            if (me.equals(c)) return true;
        }
        return false;
    }
}
