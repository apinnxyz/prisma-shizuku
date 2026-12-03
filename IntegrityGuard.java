package com.prismadroid.shizuku.splash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.util.Log;

import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

/**
 * Verifikasi tanda tangan APK saat aplikasi dibuka. Kalau seseorang membongkar,
 * mengubah resource (logo, teks, dll), lalu menandatangani ulang dengan kunci
 * lain, sidik jari sertifikatnya pasti berbeda dan terdeteksi di sini.
 *
 * Ini TIDAK membuat APK kebal dibongkar — siapa pun tetap bisa membongkarnya
 * dan menghapus kelas ini dari hasil bongkarannya. Yang dicegah hanyalah APK
 * yang sudah diubah diam-diam beredar memakai identitas tanda tangan yang sama
 * seolah tidak pernah disentuh.
 */
public final class IntegrityGuard {
    // Diisi otomatis oleh build.sh dengan sidik jari SHA-256 sertifikat
    // penandatanganan yang dipakai untuk membangun APK ini.
    private static final String EXPECTED_SHA256 = "__EXPECTED_HASH__";

    private IntegrityGuard() { }

    /** true kalau tanda tangan APK yang berjalan cocok dengan yang diharapkan. */
    public static boolean verify(Context c) {
        if (EXPECTED_SHA256.startsWith("__")) return true; // belum diisi build.sh
        try {
            for (String h : currentHashes(c)) {
                if (EXPECTED_SHA256.equalsIgnoreCase(h)) return true;
            }
        } catch (Throwable t) {
            Log.w("IntegrityGuard", "gagal memeriksa tanda tangan", t);
            return true; // gagal periksa != terbukti dipalsukan; jangan kunci pengguna sah
        }
        return false;
    }

    /** Tampilkan peringatan lalu tutup Activity kalau tanda tangan tidak cocok. */
    public static void guard(final Activity a) {
        if (verify(a)) return;
        new AlertDialog.Builder(a)
                .setCancelable(false)
                .setTitle("APK telah diubah")
                .setMessage("Berkas aplikasi ini sudah dimodifikasi dan ditandatangani ulang "
                        + "oleh pihak lain, bukan rilis asli dari pembuatnya.")
                .setPositiveButton("Tutup", (d, w) -> a.finishAffinity())
                .show();
    }

    private static String[] currentHashes(Context c) throws Exception {
        PackageManager pm = c.getPackageManager();
        String pkg = c.getPackageName();
        java.util.List<String> out = new java.util.ArrayList<>();
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
            android.content.pm.SigningInfo si = pi.signingInfo;
            Signature[] sigs = si.hasMultipleSigners()
                    ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
            for (Signature s : sigs) out.add(hash(md, cf, s));
        } else {
            @SuppressWarnings("deprecation")
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
            @SuppressWarnings("deprecation")
            Signature[] sigs = pi.signatures;
            for (Signature s : sigs) out.add(hash(md, cf, s));
        }
        return out.toArray(new String[0]);
    }

    private static String hash(MessageDigest md, CertificateFactory cf, Signature s) throws Exception {
        X509Certificate cert = (X509Certificate) cf.generateCertificate(
                new java.io.ByteArrayInputStream(s.toByteArray()));
        byte[] d = md.digest(cert.getEncoded());
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
