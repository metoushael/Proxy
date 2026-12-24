package com.fatkey.proxyshare.ui;

import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.fatkey.proxyshare.R;
import com.fatkey.proxyshare.service.ProxyService;
import com.fatkey.proxyshare.util.Credentials;
import com.fatkey.proxyshare.util.WifiUtils;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.materialswitch.MaterialSwitch;

public class MainActivity extends AppCompatActivity {
    private ProxyService service;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status, devices, address, credentials;
    private Button toggle;
    private MaterialSwitch auth;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            service = ((ProxyService.LocalBinder) b).getService();
            refresh();
        }
        @Override public void onServiceDisconnected(ComponentName n) { service = null; }
    };

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        setTheme(R.style.Theme_ProxyShare);
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        status = findViewById(R.id.status);
        devices = findViewById(R.id.devices);
        address = findViewById(R.id.address);
        credentials = findViewById(R.id.credentials);
        toggle = findViewById(R.id.toggle);
        auth = findViewById(R.id.auth);

        auth.setChecked(Credentials.enabled(this));
        auth.setOnCheckedChangeListener((v, on) -> { Credentials.setEnabled(this, on); refresh(); });

        toggle.setOnClickListener(v -> {
            if (service != null && service.isRunning()) service.stopProxy();
            else requestThenStart();
            handler.postDelayed(this::refresh, 200);
        });

        findViewById(R.id.copy).setOnClickListener(v -> {
            String ip = WifiUtils.localIp();
            if (ip == null) return;
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("proxy", ip + ":" + ProxyService.PORT));
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
        });

        ((MaterialToolbar) findViewById(R.id.toolbar)).setOnMenuItemClickListener(this::onMenu);
    }

    // Android 17 : réseau local. Android 13 : notifications.
    private static final String LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK";

    private void requestThenStart() {
        List<String> missing = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 37 && !granted(LOCAL_NETWORK)) missing.add(LOCAL_NETWORK);
        if (Build.VERSION.SDK_INT >= 33 && !granted("android.permission.POST_NOTIFICATIONS"))
            missing.add("android.permission.POST_NOTIFICATIONS");
        if (missing.isEmpty()) startProxy();
        else requestPermissions(missing.toArray(new String[0]), 1);
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void startProxy() {
        ContextCompat.startForegroundService(this, new Intent(this, ProxyService.class));
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != 1 || permissions.length == 0) return;
        if (Build.VERSION.SDK_INT >= 37 && !granted(LOCAL_NETWORK))
            Toast.makeText(this, R.string.network_denied, Toast.LENGTH_LONG).show();
        else startProxy();
    }

    private boolean onMenu(MenuItem item) {
        Intent i;
        if (item.getItemId() == R.id.contact) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/243808313601"));
        } else {
            i = Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, getString(R.string.share_text)), getString(R.string.share));
        }
        try { startActivity(i); } catch (ActivityNotFoundException ignored) { }
        return true;
    }

    private void refresh() {
        boolean on = service != null && service.isRunning();
        String ip = WifiUtils.localIp();
        status.setText(on ? R.string.online : R.string.offline);
        devices.setText(getString(R.string.devices, on ? service.deviceCount() : 0));
        toggle.setText(on ? R.string.stop : R.string.start);
        address.setText(ip == null ? getString(R.string.no_network) : ip + ":" + ProxyService.PORT);
        credentials.setText(Credentials.enabled(this)
                ? getString(R.string.credentials, Credentials.USER, Credentials.password(this))
                : getString(R.string.open_warning));
        auth.setEnabled(!on);
    }

    @Override protected void onStart() {
        super.onStart();
        bindService(new Intent(this, ProxyService.class), connection, BIND_AUTO_CREATE);
        handler.post(ticker);
    }

    @Override protected void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
        unbindService(connection);
        service = null;
    }
}
