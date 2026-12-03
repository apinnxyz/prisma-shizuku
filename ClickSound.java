package com.prismadroid.shizuku.splash;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.Window;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Efek suara "ting" lembut saat layar diketuk, di semua layar aplikasi ini.
 * Bunyinya disintesis lewat kode (tanpa file audio) dan tidak menyentuh kode Shizuku:
 * hanya membungkus Window.Callback tiap Activity untuk mendeteksi ketukan.
 */
public final class ClickSound {
    private static final String PREFS = "prisma_splash";
    private static final String KEY = "click_sound";
    private static final int RATE = 22050;

    private static boolean installed;
    private static short[] pcm;
    private static final Map<Window, Boolean> wrapped =
            Collections.synchronizedMap(new WeakHashMap<Window, Boolean>());

    private ClickSound() { }

    public static boolean isEnabled(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true);
    }

    public static void setEnabled(Context c, boolean on) {
        SharedPreferences.Editor e = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        e.putBoolean(KEY, on).apply();
    }

    public static synchronized void install(Application app) {
        if (installed || app == null) return;
        installed = true;
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityStarted(Activity a) { wrap(a); }
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }

    private static void wrap(Activity a) {
        try {
            final Window w = a.getWindow();
            if (w == null || wrapped.containsKey(w)) return;
            final Window.Callback orig = w.getCallback();
            if (orig == null) return;
            final Context ctx = a.getApplicationContext();
            final float slop = ViewConfiguration.get(ctx).getScaledTouchSlop();
            final float[] down = new float[3]; // x, y, waktu
            Window.Callback proxy = (Window.Callback) Proxy.newProxyInstance(
                    Window.Callback.class.getClassLoader(),
                    new Class<?>[]{Window.Callback.class},
                    new InvocationHandler() {
                        @Override
                        public Object invoke(Object p, Method m, Object[] args) throws Throwable {
                            if ("dispatchTouchEvent".equals(m.getName()) && args != null
                                    && args.length == 1 && args[0] instanceof MotionEvent) {
                                MotionEvent ev = (MotionEvent) args[0];
                                int act = ev.getActionMasked();
                                if (act == MotionEvent.ACTION_DOWN) {
                                    down[0] = ev.getX();
                                    down[1] = ev.getY();
                                    down[2] = ev.getEventTime();
                                } else if (act == MotionEvent.ACTION_UP) {
                                    boolean tap = ev.getEventTime() - down[2] < 350
                                            && Math.abs(ev.getX() - down[0]) < slop * 2
                                            && Math.abs(ev.getY() - down[1]) < slop * 2;
                                    if (tap) play(ctx);
                                }
                            }
                            try {
                                return m.invoke(orig, args);
                            } catch (InvocationTargetException e) {
                                throw e.getCause() != null ? e.getCause() : e;
                            }
                        }
                    });
            w.setCallback(proxy);
            wrapped.put(w, Boolean.TRUE);
        } catch (Throwable ignored) { }
    }

    private static synchronized short[] pcm() {
        if (pcm == null) {
            int n = (int) (RATE * 0.30);
            pcm = new short[n];
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                double attack = Math.min(1.0, t / 0.004);
                double env = Math.exp(-t * 13.0) * attack;
                double s = Math.sin(2 * Math.PI * 1318.5 * t) * 0.60
                        + Math.sin(2 * Math.PI * 1976.0 * t) * 0.30
                        + Math.sin(2 * Math.PI * 2637.0 * t) * 0.15;
                pcm[i] = (short) (s * env * 0.28 * 32767);
            }
        }
        return pcm;
    }

    /** Bunyikan efek (dipakai juga sebagai pratinjau di Prisma Tweaks). */
    public static void play(Context c) {
        if (!isEnabled(c)) return;
        try {
            short[] d = pcm();
            final AudioTrack t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(d.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            t.write(d, 0, d.length);
            t.play();
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override public void run() {
                    try { t.release(); } catch (Throwable ignored) { }
                }
            }, 500);
        } catch (Throwable ignored) { }
    }
}
