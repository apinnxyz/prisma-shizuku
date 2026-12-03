package com.prismadroid.shizuku.splash;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Intro splash 5 detik, hanya saat pertama kali aplikasi dibuka.
 * Tanpa suara. Tanpa referensi R (logo diambil dari ikon aplikasi yang sudah ada),
 * jadi tidak menyentuh resource atau layout Shizuku.
 */
public class SplashActivity extends Activity {
    private static final long DURATION_MS = 5000L;
    private static final String PREFS = "prisma_splash";
    private static final String KEY_SHOWN = "shown";
    private static final String MAIN = "moe.shizuku.manager.MainActivity";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AnimatorSet animators;
    private boolean launched;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ClickSound.install(getApplication());
        IntegrityGuard.guard(this);

        SharedPreferences sp = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (sp.getBoolean(KEY_SHOWN, false)) {
            goMain();
            return;
        }

        final float d = getResources().getDisplayMetrics().density;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0B12"));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // Logo asli dari APK (ikon aplikasi), tidak diganti.
        ImageView logo = new ImageView(this);
        try {
            Drawable icon = getPackageManager().getApplicationIcon(getPackageName());
            logo.setImageDrawable(icon);
        } catch (Exception ignored) { }
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int size = (int) (180 * d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.bottomMargin = (int) (32 * d);
        col.addView(logo, lp);
        logo.setCameraDistance(12000 * d);   // perspektif 3D lembut
        logo.setAlpha(0f);
        logo.setScaleX(0.6f);
        logo.setScaleY(0.6f);

        TextView text = new TextView(this);
        text.setText("Welcome to Prisma Shizuku");
        text.setTextColor(Color.WHITE);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        text.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        text.setLetterSpacing(0.08f);
        text.setShadowLayer(12f, 0f, 0f, Color.parseColor("#80FF3355"));
        text.setAlpha(0f);
        col.addView(text, new LinearLayout.LayoutParams(-2, -2));

        setContentView(root);

        // --- Logo: masuk dengan putaran sumbu-Y, lalu "mengambang" miring 3D ---
        ObjectAnimator appear = ObjectAnimator.ofFloat(logo, View.ALPHA, 0f, 1f);
        appear.setDuration(900);
        ObjectAnimator sx = ObjectAnimator.ofFloat(logo, View.SCALE_X, 0.6f, 1f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(logo, View.SCALE_Y, 0.6f, 1f);
        sx.setDuration(1200); sy.setDuration(1200);
        sx.setInterpolator(new DecelerateInterpolator());
        sy.setInterpolator(new DecelerateInterpolator());
        ObjectAnimator spin = ObjectAnimator.ofFloat(logo, View.ROTATION_Y, -90f, 0f);
        spin.setDuration(1400);
        spin.setInterpolator(new DecelerateInterpolator(1.6f));

        ObjectAnimator tiltY = ObjectAnimator.ofFloat(logo, View.ROTATION_Y, 0f, 14f, -14f, 0f);
        tiltY.setDuration(3000);
        tiltY.setStartDelay(1400);
        tiltY.setInterpolator(new AccelerateDecelerateInterpolator());
        ObjectAnimator tiltX = ObjectAnimator.ofFloat(logo, View.ROTATION_X, 0f, -8f, 8f, 0f);
        tiltX.setDuration(3000);
        tiltX.setStartDelay(1400);
        tiltX.setInterpolator(new AccelerateDecelerateInterpolator());
        ObjectAnimator fade = ObjectAnimator.ofFloat(logo, View.ALPHA, 1f, 0.0f);
        fade.setDuration(500);
        fade.setStartDelay(4500);

        // --- Teks: geser ke kanan (dari kiri ke tengah, lalu terus drift ke kanan) ---
        ObjectAnimator tIn = ObjectAnimator.ofFloat(text, View.TRANSLATION_X, -90f * d, 0f);
        tIn.setDuration(1300);
        tIn.setStartDelay(900);
        tIn.setInterpolator(new DecelerateInterpolator());
        ObjectAnimator tAlpha = ObjectAnimator.ofFloat(text, View.ALPHA, 0f, 1f);
        tAlpha.setDuration(1000);
        tAlpha.setStartDelay(900);
        ObjectAnimator tDrift = ObjectAnimator.ofFloat(text, View.TRANSLATION_X, 0f, 40f * d);
        tDrift.setDuration(2300);
        tDrift.setStartDelay(2200);
        ObjectAnimator tOut = ObjectAnimator.ofFloat(text, View.ALPHA, 1f, 0f);
        tOut.setDuration(500);
        tOut.setStartDelay(4500);

        animators = new AnimatorSet();
        animators.playTogether(appear, sx, sy, spin, tiltY, tiltX, fade,
                tIn, tAlpha, tDrift, tOut);
        animators.start();

        handler.postDelayed(new Runnable() {
            @Override public void run() { goMain(); }
        }, DURATION_MS);
    }

    private void goMain() {
        if (launched) return;
        launched = true;
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_SHOWN, true).apply();
        Intent i = new Intent();
        i.setClassName(getPackageName(), MAIN);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (animators != null) animators.cancel();
        super.onDestroy();
    }
}
