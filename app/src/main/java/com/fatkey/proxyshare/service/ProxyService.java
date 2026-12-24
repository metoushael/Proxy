package com.fatkey.proxyshare.service;

import android.app.*;
import android.content.Intent;
import android.os.*;
import android.widget.Toast;
import androidx.core.app.NotificationCompat;
import com.fatkey.proxyshare.R;
import com.fatkey.proxyshare.proxy.ProxyServer;
import com.fatkey.proxyshare.ui.MainActivity;
import com.fatkey.proxyshare.util.Credentials;
import java.io.IOException;

public class ProxyService extends Service {
    public static final int PORT = 8080;
    private static final String STOP = "com.fatkey.proxyshare.STOP";
    private static final String CHANNEL = "proxy_ch";

    private ProxyServer server;
    private final IBinder binder = new LocalBinder();

    public class LocalBinder extends Binder {
        public ProxyService getService() { return ProxyService.this; }
    }

    @Override public IBinder onBind(Intent intent) { return binder; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) {
            stopProxy();
            return START_NOT_STICKY;
        }
        startForeground(1, notification());
        if (!isRunning()) {
            server = new ProxyServer(PORT, Credentials.header(this));
            try {
                server.start();
            } catch (IOException e) {
                Toast.makeText(this, R.string.port_busy, Toast.LENGTH_LONG).show();
                stopProxy();
                return START_NOT_STICKY;
            }
        }
        return START_STICKY;
    }

    public void stopProxy() {
        if (server != null) { server.stop(); server = null; }
        stopForeground(true);
        stopSelf();
    }

    public boolean isRunning() { return server != null && server.isRunning(); }

    public int deviceCount() { return server == null ? 0 : server.deviceCount(); }

    @Override public void onDestroy() {
        if (server != null) server.stop();
        super.onDestroy();
    }

    private Notification notification() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel(CHANNEL, "ProxyShare", NotificationManager.IMPORTANCE_LOW));
        }
        int f = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        return new NotificationCompat.Builder(this, CHANNEL)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notif_active))
                .setSmallIcon(android.R.drawable.ic_menu_share)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), f))
                .addAction(0, getString(R.string.stop),
                        PendingIntent.getService(this, 0, new Intent(this, ProxyService.class).setAction(STOP), f))
                .setOngoing(true)
                .build();
    }
}
