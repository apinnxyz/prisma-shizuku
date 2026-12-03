package com.prismadroid.shizuku.splash;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.widget.ImageView;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * "Prisma Tweaks": layar terpisah dengan ikon sendiri. Hanya memakai API Android biasa
 * (Settings.Global), tidak menyentuh kode Shizuku. Butuh izin WRITE_SECURE_SETTINGS
 * yang diberikan sekali lewat adb atau terminal rish.
 */
public class TweaksActivity extends Activity {
    private static final String PERM = "android.permission.WRITE_SECURE_SETTINGS";
    private static final String[] ANIM_KEYS = {
            "window_animation_scale", "transition_animation_scale", "animator_duration_scale"
    };

    private LinearLayout box;
    private float d;
    private ImageView hero;
    private SensorManager sm;
    private Sensor acc;
    private float tx, ty;
    private final SensorEventListener tilt = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent e) {
            if (hero == null) return;
            tx += (e.values[0] - tx) * 0.12f;
            ty += (e.values[1] - ty) * 0.12f;
            hero.setRotationY(clamp(-tx * 5f));
            hero.setRotationX(clamp((ty - 5f) * 5f));
        }
        @Override public void onAccuracyChanged(Sensor s, int a) { }
    };

    private static float clamp(float v) { return Math.max(-25f, Math.min(25f, v)); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ClickSound.install(getApplication());
        d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.parseColor("#0B0B12"));
        sv.setFillViewport(true);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        sv.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                        in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
                return in;
            }
        });
        setContentView(sv);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        acc = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (acc != null) sm.registerListener(tilt, acc, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override
    protected void onPause() {
        if (sm != null) sm.unregisterListener(tilt);
        super.onPause();
    }

    private boolean granted() {
        return checkSelfPermission(PERM) == PackageManager.PERMISSION_GRANTED;
    }

    private int px(int dp) { return (int) (dp * d); }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(px(20), px(6), px(20), px(6));
        t.setLayoutParams(lp);
        return t;
    }

    private void render() {
        box.removeAllViews();
        final boolean ok = granted();

        hero = new ImageView(this);
        try {
            hero.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName()));
        } catch (Exception ignored) { }
        hero.setCameraDistance(12000 * d);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(px(130), px(130));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.topMargin = px(16);
        box.addView(hero, hp);

        box.addView(text("Prisma Tweaks", 24, Color.WHITE));
        box.addView(text("Pengaturan cepat sekali ketuk", 14, Color.parseColor("#9AA0B4")));

        if (!ok) {
            box.addView(text("Izin belum aktif. Jalankan perintah ini sekali lewat terminal rish "
                    + "Shizuku atau adb, lalu kembali ke sini:", 14, Color.parseColor("#FFB4B4")));
            final String cmd = "pm grant " + getPackageName() + " " + PERM;
            TextView c = text(cmd, 13, Color.parseColor("#7CFFB2"));
            c.setTextIsSelectable(true);
            box.addView(c);
            Button copy = new Button(this);
            copy.setText("Salin perintah");
            copy.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("cmd", cmd));
                    Toast.makeText(TweaksActivity.this, "Disalin", Toast.LENGTH_SHORT).show();
                }
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
            blp.setMargins(px(20), px(4), px(20), px(12));
            box.addView(copy, blp);
        } else {
            box.addView(text("Izin aktif", 14, Color.parseColor("#7CFFB2")));
        }

        addSwitch("Jendela freeform", "Mengaktifkan mode jendela mengambang. Mungkin perlu restart HP.",
                "enable_freeform_support", ok);
        addSwitch("Paksa semua aplikasi bisa di-resize",
                "Aplikasi yang tidak mendukung split atau freeform dipaksa bisa diubah ukurannya.",
                "force_resizable_activities", ok);
        addSwitch("Mode desktop di layar eksternal", "Aktifkan tampilan desktop saat disambung ke monitor.",
                "force_desktop_mode_on_external_displays", ok);

        Switch snd = new Switch(this);
        snd.setText("Suara ketuk");
        snd.setTextSize(16);
        snd.setTextColor(Color.WHITE);
        snd.setChecked(ClickSound.isEnabled(this));
        snd.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                ClickSound.setEnabled(TweaksActivity.this, on);
                if (on) ClickSound.play(TweaksActivity.this);
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.setMargins(px(20), px(14), px(20), px(2));
        box.addView(snd, slp);
        box.addView(text("Bunyi \"ting\" lembut setiap kali layar diketuk di aplikasi ini.", 12,
                Color.parseColor("#9AA0B4")));

        box.addView(text("Kecepatan animasi sistem", 16, Color.WHITE));
        box.addView(text("Sekarang: " + animLabel(), 13, Color.parseColor("#9AA0B4")));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addAnimButton(row, "Mati", 0f, ok);
        addAnimButton(row, "0.5x", 0.5f, ok);
        addAnimButton(row, "1x", 1f, ok);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.setMargins(px(14), px(4), px(14), px(24));
        box.addView(row, rlp);
    }

    private void addSwitch(String title, String desc, final String key, boolean enabled) {
        Switch sw = new Switch(this);
        sw.setText(title);
        sw.setTextSize(16);
        sw.setTextColor(Color.WHITE);
        sw.setChecked(getInt(key) == 1);
        sw.setEnabled(enabled);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean on) {
                if (!putInt(key, on ? 1 : 0)) {
                    Toast.makeText(TweaksActivity.this, "Gagal mengubah pengaturan", Toast.LENGTH_SHORT).show();
                    b.setOnCheckedChangeListener(null);
                    b.setChecked(!on);
                    b.setOnCheckedChangeListener(this);
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(px(20), px(14), px(20), px(2));
        box.addView(sw, lp);
        box.addView(text(desc, 12, Color.parseColor("#9AA0B4")));
    }

    private void addAnimButton(LinearLayout row, String label, final float v, boolean enabled) {
        Button b = new Button(this);
        b.setText(label);
        b.setEnabled(enabled);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) {
                boolean all = true;
                for (String k : ANIM_KEYS) all &= putFloat(k, v);
                Toast.makeText(TweaksActivity.this, all ? "Animasi diubah" : "Gagal mengubah",
                        Toast.LENGTH_SHORT).show();
                render();
            }
        });
        row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private String animLabel() {
        try {
            float v = Settings.Global.getFloat(getContentResolver(), ANIM_KEYS[0], 1f);
            return v == 0f ? "mati" : v + "x";
        } catch (Exception e) {
            return "tidak diketahui";
        }
    }

    private int getInt(String key) {
        try { return Settings.Global.getInt(getContentResolver(), key, 0); }
        catch (Exception e) { return 0; }
    }

    private boolean putInt(String key, int v) {
        try { return Settings.Global.putInt(getContentResolver(), key, v); }
        catch (Exception e) { return false; }
    }

    private boolean putFloat(String key, float v) {
        try { return Settings.Global.putFloat(getContentResolver(), key, v); }
        catch (Exception e) { return false; }
    }
}
