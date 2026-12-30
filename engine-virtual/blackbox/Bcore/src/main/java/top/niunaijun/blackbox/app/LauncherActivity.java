package top.niunaijun.blackbox.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.R;
import top.niunaijun.blackbox.utils.Slog;

/**
 * Non-blocking splash launcher for virtual guest apps.
 * Runs all Binder IPC off the main thread and auto-finishes on failure or timeout
 * so LiteCloner never freezes or triggers ANR.
 */
public class LauncherActivity extends Activity {
    public static final String TAG = "SplashScreen";

    public static final String KEY_INTENT = "launch_intent";
    public static final String KEY_PKG = "launch_pkg";
    public static final String KEY_USER_ID = "launch_user_id";

    private static final long LAUNCH_TIMEOUT_MS = 6000L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean pausedOnce = false;
    private boolean finishedLaunch = false;

    private final Runnable timeoutRunnable = () -> {
        if (!finishedLaunch && !isFinishing() && !isDestroyed()) {
            Slog.w(TAG, "Virtual launch timed out; finishing LauncherActivity cleanly");
            Toast.makeText(
                this,
                "App did not start in Virtual mode. Try Repackage mode instead.",
                Toast.LENGTH_LONG
            ).show();
            finish();
        }
    };

    public static void launch(Intent intent, int userId) {
        try {
            Intent splash = new Intent();
            splash.setClass(BlackBoxCore.getContext(), LauncherActivity.class);
            splash.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            splash.putExtra(KEY_INTENT, intent);
            splash.putExtra(KEY_PKG, intent.getPackage());
            splash.putExtra(KEY_USER_ID, userId);
            BlackBoxCore.getContext().startActivity(splash);
        } catch (Exception e) {
            Slog.e(TAG, "Error in LauncherActivity.launch()", e);
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent intent = getIntent();
        if (intent == null) {
            finish();
            return;
        }

        Intent launchIntent = intent.getParcelableExtra(KEY_INTENT);
        String packageName = intent.getStringExtra(KEY_PKG);
        int userId = intent.getIntExtra(KEY_USER_ID, 0);

        if (launchIntent == null || packageName == null) {
            finish();
            return;
        }

        setContentView(R.layout.activity_launcher);
        ImageView iconView = findViewById(R.id.iv_icon);
        TextView nameView = findViewById(R.id.tv_app_name);
        if (nameView != null) {
            nameView.setText(packageName);
        }

        mainHandler.postDelayed(timeoutRunnable, LAUNCH_TIMEOUT_MS);

        // Load metadata and start the guest app completely off the main thread
        new Thread(() -> {
            Drawable drawable = null;
            String appName = packageName;
            try {
                PackageInfo pkgInfo = BlackBoxCore.getBPackageManager().getPackageInfo(packageName, 0, userId);
                if (pkgInfo != null && pkgInfo.applicationInfo != null) {
                    PackageManager pm = getPackageManager();
                    drawable = pm.getApplicationIcon(pkgInfo.applicationInfo);
                    CharSequence label = pm.getApplicationLabel(pkgInfo.applicationInfo);
                    if (label != null) appName = label.toString();
                }
            } catch (Exception e) {
                Slog.w(TAG, "Could not load icon/label for " + packageName + ": " + e.getMessage());
            }

            final Drawable finalDrawable = drawable;
            final String finalAppName = appName;
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (nameView != null) nameView.setText(finalAppName);
                if (iconView != null && finalDrawable != null) iconView.setImageDrawable(finalDrawable);
            });

            try {
                BlackBoxCore.getBActivityManager().startActivity(launchIntent, userId);
            } catch (Exception e) {
                Slog.e(TAG, "Error launching virtual app " + packageName, e);
                mainHandler.post(() -> {
                    finishedLaunch = true;
                    mainHandler.removeCallbacks(timeoutRunnable);
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(
                            this,
                            "Not supported in Virtual mode: " + finalAppName,
                            Toast.LENGTH_LONG
                        ).show();
                        finish();
                    }
                });
            }
        }, "LiteClonerVirtualLaunch").start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        pausedOnce = true;
        finishedLaunch = true;
        mainHandler.removeCallbacks(timeoutRunnable);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pausedOnce) {
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mainHandler.removeCallbacks(timeoutRunnable);
    }
}
