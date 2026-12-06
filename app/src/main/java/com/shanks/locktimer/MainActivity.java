package com.shanks.locktimer;

import android.Manifest;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricManager;
import android.net.Uri;
import android.provider.Settings;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {

    private DevicePolicyManager dpm;
    private ComponentName admin;

    private Button adminBtn, startBtn, stopBtn, updateBtn;
    private String updateUrl;
    private EditText minutesInput;
    private LinearLayout quickRow;
    private TextView status;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dpm = getSystemService(DevicePolicyManager.class);
        admin = new ComponentName(this, AdminReceiver.class);
        buildUi();

        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        handler.post(tick);
        checkForUpdate();
    }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(tick); }

    private void buildUi() {
        int pad = dp(24);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad * 2, pad, pad);

        TextView title = new TextView(this);
        title.setText("Lock Timer");
        title.setTextSize(28);
        root.addView(title);

        TextView version = new TextView(this);
        version.setText("Version " + Updater.currentVersion(this));
        root.addView(version);

        updateBtn = new Button(this);
        updateBtn.setVisibility(View.GONE);
        updateBtn.setOnClickListener(v -> installUpdate());
        root.addView(updateBtn);

        adminBtn = new Button(this);
        adminBtn.setText("Step 1: Allow this app to lock the screen");
        adminBtn.setOnClickListener(v -> {
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Needed so the phone can lock itself when the timer ends.");
            startActivity(i);
        });
        root.addView(adminBtn);

        TextView label = new TextView(this);
        label.setText("\nLock the phone after (minutes):");
        label.setTextSize(18);
        root.addView(label);

        minutesInput = new EditText(this);
        minutesInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        minutesInput.setText("30");
        minutesInput.setTextSize(24);
        root.addView(minutesInput);

        quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int m : new int[]{15, 30, 45, 60}) {
            Button b = new Button(this);
            b.setText(String.valueOf(m));
            b.setOnClickListener(v -> minutesInput.setText(String.valueOf(m)));
            quickRow.addView(b, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
        root.addView(quickRow);

        startBtn = new Button(this);
        startBtn.setText("Start");
        startBtn.setTextSize(20);
        startBtn.setOnClickListener(v -> startTimer());
        root.addView(startBtn);

        status = new TextView(this);
        status.setTextSize(22);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, pad, 0, pad);
        root.addView(status);

        stopBtn = new Button(this);
        stopBtn.setText("Stop timer (needs your PIN)");
        stopBtn.setOnClickListener(v -> confirmThenStop());
        root.addView(stopBtn);

        setContentView(root);
    }

    private void refresh() {
        boolean isAdmin = dpm.isAdminActive(admin);
        adminBtn.setVisibility(isAdmin ? View.GONE : View.VISIBLE);

        long end = TimerStore.getEnd(this);
        long left = end - System.currentTimeMillis();
        boolean running = end > 0 && left > 0;
        if (end > 0 && !running) TimerStore.clear(this);

        minutesInput.setEnabled(!running);
        quickRow.setVisibility(running ? View.GONE : View.VISIBLE);
        startBtn.setVisibility(running ? View.GONE : View.VISIBLE);
        startBtn.setEnabled(isAdmin);
        stopBtn.setVisibility(running ? View.VISIBLE : View.GONE);

        if (running) {
            long s = left / 1000;
            status.setText(String.format(Locale.US, "Phone locks in %d:%02d", s / 60, s % 60));
        } else {
            status.setText(isAdmin ? "No timer running" : "Do Step 1 first");
        }
    }

    private void startTimer() {
        int minutes;
        try {
            minutes = Integer.parseInt(minutesInput.getText().toString().trim());
        } catch (NumberFormatException e) {
            minutes = 0;
        }
        if (minutes < 1 || minutes > 600) {
            Toast.makeText(this, "Enter 1 to 600 minutes", Toast.LENGTH_SHORT).show();
            return;
        }
        TimerStore.schedule(this, System.currentTimeMillis() + minutes * 60_000L);
        Toast.makeText(this, "Timer started: " + minutes + " min", Toast.LENGTH_SHORT).show();
        refresh();
        moveTaskToBack(true); // go to home screen so the phone is ready to hand over
    }

    /** Stopping needs the phone PIN (or your fingerprint) so the child can't cancel it. */
    private void confirmThenStop() {
        BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                .setTitle("Stop the timer?")
                .setSubtitle("Confirm with your phone PIN")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG
                        | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();
        prompt.authenticate(new CancellationSignal(), getMainExecutor(),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                        TimerStore.cancel(MainActivity.this);
                        Toast.makeText(MainActivity.this, "Timer stopped", Toast.LENGTH_SHORT).show();
                        refresh();
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence msg) {
                        Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void checkForUpdate() {
        Updater.check(this, (latest, url) -> {
            if (latest > Updater.currentVersion(this) && url != null) {
                updateUrl = url;
                updateBtn.setText("Update available (version " + latest + ") - tap to install");
                updateBtn.setEnabled(true);
                updateBtn.setVisibility(View.VISIBLE);
            } else {
                updateBtn.setVisibility(View.GONE);
            }
        });
    }

    private void installUpdate() {
        if (updateUrl == null) return;
        if (!getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "Turn on 'Allow from this source', then come back",
                    Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        updateBtn.setEnabled(false);
        updateBtn.setText("Downloading update...");
        Updater.install(this, updateUrl, msg -> {
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            updateBtn.setEnabled(true);
            updateBtn.setText("Retry update");
        });
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
