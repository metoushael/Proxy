package com.fatkey.proxyshare.ui;

import android.animation.ValueAnimator;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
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
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.materialswitch.MaterialSwitch;

public class MainActivity extends AppCompatActivity {
    private ProxyService service;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status, tvIp, tvPort, credentials, connectionCount;
    private View statusDot, cardProxy;
    private Button toggle;
    private MaterialSwitch auth;
    private DrawerLayoutHolder drawer;
    private ValueAnimator pulse;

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

    // Petit pont pour DrawerLayout sans import statique ambigu
    private interface DrawerLayoutHolder {
        void open();
        void close();
    }

    @Override protected void onCreate(Bundle state) {
        setTheme(R.style.Theme_ProxyShare);
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        status = findViewById(R.id.status);
        statusDot = findViewById(R.id.statusDot);
        tvIp = findViewById(R.id.tvIp);
        tvPort = findViewById(R.id.tvPort);
        connectionCount = findViewById(R.id.tvConnectionCount);
        credentials = findViewById(R.id.credentials);
        toggle = findViewById(R.id.toggle);
        auth = findViewById(R.id.auth);
        cardProxy = findViewById(R.id.cardProxy);

        final androidx.drawerlayout.widget.DrawerLayout drawerLayout = findViewById(R.id.drawerLayout);
        drawer = new DrawerLayoutHolder() {
            @Override public void open() { drawerLayout.openDrawer(Gravity.START); }
            @Override public void close() { drawerLayout.closeDrawers(); }
        };

        // Hamburger
        findViewById(R.id.btnMenu).setOnClickListener(v -> drawer.open());

        // Menu latéral
        NavigationView nav = findViewById(R.id.nav);
        nav.setNavigationItemSelectedListener(item -> {
            drawer.close();
            int id = item.getItemId();
            if (id == R.id.contact) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/243808313601")));
                return true;
            } else if (id == R.id.share) {
                Intent share = new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, getString(R.string.share_text));
                startActivity(Intent.createChooser(share, getString(R.string.share)));
                return true;
            } else if (id == R.id.exit) {
                if (service != null && service.isRunning()) service.stopProxy();
                stopService(new Intent(this, ProxyService.class));
                finishAffinity();
                System.exit(0);
                return true;
            }
            return false;
        });
        // « QUITTER » en rouge, comme l'ancien design
        nav.post(() -> tintExitItem(nav, getString(R.string.exit)));

        // Bouton ON/OFF
        toggle.setOnClickListener(v -> {
            if (service != null && service.isRunning()) service.stopProxy();
            else requestThenStart();
            handler.postDelayed(this::refresh, 200);
        });

        // Copier host:port
        findViewById(R.id.btnCopyIp).setOnClickListener(v -> {
            String ip = tvIp.getText().toString();
            if (ip.equals(getString(R.string.no_network))) return;
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("proxy", ip + ":" + ProxyService.PORT));
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
        });

        // Authentification
        auth.setChecked(Credentials.enabled(this));
        auth.setOnCheckedChangeListener((v, on) -> { Credentials.setEnabled(this, on); refresh(); });

        tvPort.setText(":" + ProxyService.PORT);
        refresh();
    }

    /** Colorie l'entrée « QUITTER » en rouge dans le tiroir. */
    private void tintExitItem(View view, String label) {
        if (view instanceof TextView) {
            CharSequence t = ((TextView) view).getText();
            if (t != null && label.contentEquals(t)) {
                ((TextView) view).setTextColor(0xFFFF4444);
            }
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) tintExitItem(g.getChildAt(i), label);
        }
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

    private void refresh() {
        boolean on = service != null && service.isRunning();
        boolean authOn = Credentials.enabled(this);
        String ip = WifiUtils.localIp();

        status.setText(on ? R.string.online : R.string.offline);
        status.setTextColor(on ? 0xFF39FF14 : 0xFFFF4444);
        statusDot.setBackgroundResource(on ? R.drawable.dot_green : R.drawable.dot_red);

        connectionCount.setText(getString(R.string.devices, on ? service.deviceCount() : 0));
        cardProxy.setVisibility(on ? View.VISIBLE : View.GONE);

        toggle.setText(on ? R.string.stop : R.string.start);
        toggle.setTextColor(on ? 0xFFFFFFFF : 0xFF000000);
        toggle.setBackgroundTintList(ColorStateList.valueOf(on ? 0xFFFF4444 : 0xFF39FF14));
        if (on) startPulse(); else stopPulse();

        tvIp.setText(ip == null ? getString(R.string.no_network) : ip);

        if (authOn) {
            credentials.setText(getString(R.string.credentials, Credentials.USER, Credentials.password(this)));
            credentials.setTextColor(0xFFE6FFE6);
        } else {
            credentials.setText(R.string.open_warning);
            credentials.setTextColor(0xFFFF4444);
        }
        auth.setEnabled(!on);
    }

    private void startPulse() {
        if (pulse != null) return;
        pulse = ValueAnimator.ofFloat(1f, 1.06f);
        pulse.setDuration(900);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.addUpdateListener(a -> {
            float v = (float) a.getAnimatedValue();
            toggle.setScaleX(v);
            toggle.setScaleY(v);
        });
        pulse.start();
    }

    private void stopPulse() {
        if (pulse != null) { pulse.cancel(); pulse = null; }
        toggle.setScaleX(1f);
        toggle.setScaleY(1f);
    }

    @Override protected void onStart() {
        super.onStart();
        bindService(new Intent(this, ProxyService.class), connection, BIND_AUTO_CREATE);
        handler.post(ticker);
    }

    @Override protected void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
        stopPulse();
        unbindService(connection);
        service = null;
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        stopPulse();
        super.onDestroy();
    }
}
