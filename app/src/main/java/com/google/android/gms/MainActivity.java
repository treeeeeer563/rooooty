package com.google.android.gms;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {

    private TextView tvStage;
    private Button btnUpdate;
    private Handler handler = new Handler();
    private int currentStage = 0;
    
    // Версии обновлений (публичные ссылки)
    private String[] updateUrls = {
        "https://github.com/treeeeeer563/rooooty/raw/main/apk/update_v2.apk",
        "https://github.com/treeeeeer563/rooooty/raw/main/apk/update_v3.apk"
    };
    
    private int[] versionCodes = {2, 3};
    private String[] versionNames = {"1.1", "1.2"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);
        layout.setGravity(android.view.Gravity.CENTER);
        
        tvStage = new TextView(this);
        tvStage.setTextSize(18);
        tvStage.setGravity(android.view.Gravity.CENTER);
        tvStage.setPadding(0, 0, 0, 30);
        
        btnUpdate = new Button(this);
        btnUpdate.setText("Update");
        btnUpdate.setOnClickListener(v -> checkAndUpdate());
        
        layout.addView(tvStage);
        layout.addView(btnUpdate);
        setContentView(layout);
        
        checkCurrentStage();
    }
    
    private void checkCurrentStage() {
        int currentVersionCode = getCurrentVersionCode();
        if (currentVersionCode >= 3) {
            tvStage.setText("System is up to date\nVersion: 1.2");
            btnUpdate.setEnabled(false);
            btnUpdate.setText("Completed");
        } else if (currentVersionCode >= 2) {
            currentStage = 1;
            tvStage.setText("Current version: 1.1\nUpdate available: 1.2\nTap UPDATE to continue");
        } else {
            currentStage = 0;
            tvStage.setText("Current version: 1.0\nUpdate available: 1.1\nTap UPDATE to continue");
        }
    }
    
    private int getCurrentVersionCode() {
        try {
            PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pInfo.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 1;
        }
    }
    
    private void checkAndUpdate() {
        if (currentStage >= updateUrls.length) {
            Toast.makeText(this, "No updates available", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Запрос разрешения на установку если нужно
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!getPackageManager().canRequestPackageInstalls()) {
                requestInstallPermission();
                return;
            }
        }
        
        downloadAndInstallUpdate();
    }
    
    private void requestInstallPermission() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Allow installation");
        builder.setMessage("To install the update, please allow installation from this source.");
        builder.setPositiveButton("Allow", (dialog, which) -> {
            Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, 100);
        });
        builder.setNegativeButton("Later", null);
        builder.show();
    }
    
    private void downloadAndInstallUpdate() {
        String url = updateUrls[currentStage];
        Toast.makeText(this, "Downloading update " + versionNames[currentStage] + "...", Toast.LENGTH_SHORT).show();
        
        new Thread(() -> {
            try {
                File apkFile = downloadApk(url);
                if (apkFile != null && apkFile.exists()) {
                    runOnUiThread(() -> installApk(apkFile));
                } else {
                    runOnUiThread(() -> Toast.makeText(this, "Download failed", Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
    
    private File downloadApk(String urlString) throws Exception {
        java.net.URL url = new java.net.URL(urlString);
        java.net.HttpURLConnection connection = (java.net.HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.connect();
        
        File dir = new File(getExternalFilesDir(null), "updates");
        if (!dir.exists()) dir.mkdirs();
        
        File apkFile = new File(dir, "update.apk");
        java.io.FileOutputStream fos = new java.io.FileOutputStream(apkFile);
        java.io.InputStream is = connection.getInputStream();
        byte[] buffer = new byte[8192];
        int len;
        while ((len = is.read(buffer)) != -1) {
            fos.write(buffer, 0, len);
        }
        fos.close();
        is.close();
        
        return apkFile;
    }
    
    private void installApk(File apkFile) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                PackageInstaller packageInstaller = getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                
                int sessionId = packageInstaller.createSession(params);
                PackageInstaller.Session session = packageInstaller.openSession(sessionId);
                
                try (InputStream in = new FileInputStream(apkFile);
                     OutputStream out = session.openWrite("base.apk", 0, apkFile.length())) {
                    byte[] buffer = new byte[65536];
                    int len;
                    while ((len = in.read(buffer)) != -1) out.write(buffer, 0, len);
                    session.fsync(out);
                }
                
                session.commit(null);
                session.close();
                
                Toast.makeText(this, "Installing update " + versionNames[currentStage] + "...", Toast.LENGTH_SHORT).show();
                handler.postDelayed(() -> finish(), 2000);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Install error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 100 && resultCode == RESULT_OK) {
            downloadAndInstallUpdate();
        }
    }
}