package com.fatkey.proxyshare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.fatkey.proxyshare.R;

/**
 * Écran de démarrage : pluie Matrix, séquence de boot style terminal,
 * puis transition vers MainActivity. N'annonce aucun chiffrement —
 * ProxyShare ne chiffre rien, il partage la connexion via hotspot + proxy.
 */
public class SplashActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView tvLogo, tvBootLog;
    private MatrixRainView matrixView;

    // Séquence de boot style terminal (aucune mention de chiffrement)
    private final String[] bootLines = {
        "> INITIALIZING PROXY ENGINE...",
        "> SCANNING NETWORK INTERFACES...",
        "> BINDING SOCKET LAYER...",
        "> HOTSPOT BRIDGE READY...",
        "> SYSTEM READY."
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        tvLogo = findViewById(R.id.tvSplashLogo);
        tvBootLog = findViewById(R.id.tvBootLog);
        matrixView = findViewById(R.id.matrixRain);

        startLogoBlink();
        typeBootSequence(0);
    }

    private void startLogoBlink() {
        AlphaAnimation blink = new AlphaAnimation(1.0f, 0.3f);
        blink.setDuration(600);
        blink.setRepeatMode(Animation.REVERSE);
        blink.setRepeatCount(3);
        blink.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) { }
            @Override public void onAnimationRepeat(Animation a) { }
            @Override public void onAnimationEnd(Animation a) { tvLogo.setAlpha(1.0f); }
        });
        tvLogo.startAnimation(blink);
    }

    private void typeBootSequence(int index) {
        if (isFinishing() || isDestroyed()) return;
        if (index >= bootLines.length) {
            handler.postDelayed(this::fadeOutAndLaunch, 800);
            return;
        }
        typeText(tvBootLog, bootLines[index], 30, () ->
                handler.postDelayed(() -> typeBootSequence(index + 1), 200));
    }

    private void typeText(TextView tv, String text, int delayMs, Runnable onDone) {
        String existing = tv.getText().toString();
        int lastNewline = existing.lastIndexOf('\n');
        String prefix = lastNewline >= 0 ? existing.substring(0, lastNewline + 1) : "";

        final char[] chars = text.toCharArray();
        final int[] i = {0};

        Runnable r = new Runnable() {
            @Override public void run() {
                if (isFinishing() || isDestroyed()) return;
                if (i[0] < chars.length) {
                    tv.setText(prefix + text.substring(0, i[0] + 1));
                    i[0]++;
                    handler.postDelayed(this, delayMs);
                } else if (onDone != null) {
                    // saut de ligne après la ligne terminée
                    tv.setText(prefix + text + "\n");
                    onDone.run();
                }
            }
        };
        handler.post(r);
    }

    private void fadeOutAndLaunch() {
        if (isFinishing() || isDestroyed()) return;
        View root = findViewById(R.id.splashRoot);
        AlphaAnimation fadeOut = new AlphaAnimation(1f, 0f);
        fadeOut.setDuration(500);
        fadeOut.setFillAfter(true);
        fadeOut.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) { }
            @Override public void onAnimationRepeat(Animation a) { }
            @Override public void onAnimationEnd(Animation a) {
                if (isFinishing() || isDestroyed()) return;
                startActivity(new Intent(SplashActivity.this, MainActivity.class));
                finish();
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            }
        });
        root.startAnimation(fadeOut);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (matrixView != null) matrixView.stop();
    }
}
