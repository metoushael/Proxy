package com.fatkey.proxyshare.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import java.util.Random;

/** Pluie de code « Matrix » pour l'écran de démarrage. */
public class MatrixRainView extends View {

    private Paint paintBright, paintDim;
    private int[] drops;
    private int cols, rows;
    private final int cellSize = 28;
    private float[][] opacity;
    private final Random rng = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running = false;

    // Caractères hacker : hex + symboles réseau
    private static final char[] CHARS = "0123456789ABCDEF/>|\\:;[]{}".toCharArray();

    public MatrixRainView(Context ctx) { super(ctx); init(); }
    public MatrixRainView(Context ctx, AttributeSet a) { super(ctx, a); init(); }
    public MatrixRainView(Context ctx, AttributeSet a, int d) { super(ctx, a, d); init(); }

    private void init() {
        paintBright = new Paint(Paint.ANTI_ALIAS_FLAG);
        paintBright.setColor(Color.parseColor("#00FF41"));
        paintBright.setTextSize(cellSize * 0.85f);
        paintBright.setTypeface(android.graphics.Typeface.MONOSPACE);

        paintDim = new Paint(paintBright);
        paintDim.setColor(Color.parseColor("#007A20"));
        paintDim.setAlpha(160);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        cols = w / cellSize + 1;
        rows = h / cellSize + 2;
        drops = new int[cols];
        opacity = new float[cols][rows + 5];
        for (int i = 0; i < cols; i++) {
            drops[i] = -(rng.nextInt(rows));
        }
        start();
    }

    public void start() {
        if (running) return;
        running = true;
        handler.postDelayed(tick, 55);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            for (int col = 0; col < cols; col++) {
                int row = drops[col];
                if (row >= 0 && row < rows + 5) {
                    for (int r2 = 0; r2 < rows + 5; r2++) {
                        opacity[col][r2] *= 0.88f;
                    }
                    if (row < rows + 5) opacity[col][row] = 1.0f;
                }
                drops[col]++;
                if (drops[col] > rows + 5) {
                    if (rng.nextFloat() > 0.7f) {
                        drops[col] = -(rng.nextInt(Math.max(1, rows / 2)));
                    }
                }
            }
            invalidate();
            if (running) handler.postDelayed(this, 55);
        }
    };

    @Override
    protected void onDraw(Canvas canvas) {
        if (drops == null) return;
        for (int col = 0; col < cols; col++) {
            for (int row = 0; row < rows; row++) {
                float op = opacity[col][row];
                if (op < 0.05f) continue;
                char c = CHARS[rng.nextInt(CHARS.length)];
                float x = col * cellSize;
                float y = (row + 1) * cellSize;
                // Tête = blanc brillant
                if (row == drops[col] - 1) {
                    paintBright.setAlpha(220);
                    paintBright.setColor(Color.parseColor("#CCFFCC"));
                    canvas.drawText(String.valueOf(c), x, y, paintBright);
                    paintBright.setColor(Color.parseColor("#00FF41"));
                } else if (op > 0.5f) {
                    paintBright.setAlpha((int) (op * 200));
                    canvas.drawText(String.valueOf(c), x, y, paintBright);
                } else {
                    paintDim.setAlpha((int) (op * 160));
                    canvas.drawText(String.valueOf(c), x, y, paintDim);
                }
            }
        }
    }
}
