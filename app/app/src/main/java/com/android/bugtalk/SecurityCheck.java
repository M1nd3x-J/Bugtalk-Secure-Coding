package com.android.bugtalk;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.security.MessageDigest;

public class SecurityCheck {
    private static final String TAG = "SecurityCheck";

    public static final int OK = 0;
    public static final int ROOTED = 1;
    public static final int EMULATOR = 2;
    public static final int TAMPERED = 3;

    // 12-4에서 확인한 내 앱 서명의 SHA-256 (예: "AB:CD:..." 32쌍)
    // [취약점 심기]
    private static final String EXPECTED_SIGNATURE = "5D:58:BA:F2:6E:AD:28:3B:6F:C5:9C:1E:DD:9F:F9:E4:AA:AD:98:3D:1E:37:B0:A0:B3:BE:78:F0:1C:9F:99:03";

    public static int check(Context context) {
        // 디버그 빌드에서만 점검을 건너뛸 수 있게 제한 (release 에선 우회 스위치 무효)
        if (BuildConfig.DEBUG && DevConfig.isSkipSecurity(context)) {
            return OK;
        }
        if (isRooted()) return ROOTED;
        if (isEmulator()) return EMULATOR;
        if (isTampered(context)) return TAMPERED;
        return OK;
    }

    // 루팅하면 생기는 su 파일·관리 앱이 있는지, 테스트 키로 빌드된 시스템인지
    // [취약점 심기]
    public static boolean isRooted() {
        String[] paths = {
                "/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/sd/xbin/su",
                "/data/local/xbin/su", "/data/local/bin/su", "/su/bin/su",
                "/system/app/Superuser.apk", "/data/adb/magisk", "/data/adb/modules",
                "/cache/su", "/dev/su"
        };
        for (String path : paths) {
            if (new File(path).exists()) {
                return true;
            }
        }
        // PATH 상의 su 실행 파일 탐색
        String env = System.getenv("PATH");
        if (env != null) {
            for (String dir : env.split(":")) {
                if (new File(dir, "su").exists()) {
                    return true;
                }
            }
        }
        String tags = Build.TAGS;
        return tags != null && tags.contains("test-keys");
    }

    // 에뮬레이터에서만 보이는 기기 정보가 있는지
    // [취약점 심기]
    public static boolean isEmulator() {
        return Build.FINGERPRINT.startsWith("generic")
                || Build.FINGERPRINT.startsWith("unknown")
                || Build.FINGERPRINT.contains("emulator")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for")
                || Build.MODEL.contains("google_sdk")
                || Build.MANUFACTURER.contains("Genymotion")
                || (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
                || Build.HARDWARE.contains("goldfish")
                || Build.HARDWARE.contains("ranchu")
                || Build.HARDWARE.contains("vbox")
                || Build.PRODUCT.contains("sdk")
                || Build.PRODUCT.contains("emulator")
                || Build.PRODUCT.contains("simulator");
    }

    // 지금 설치된 앱의 서명이 내가 빌드한 서명과 같은지
    // [취약점 심기]
    public static boolean isTampered(Context context) {
        String current = getSignature(context);
        return !EXPECTED_SIGNATURE.equalsIgnoreCase(current);
    }

    // 앱 서명 인증서를 SHA-256으로 해시해서 "AB:CD:..." 모양으로
    public static String getSignature(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            Signature[] signatures;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo info = pm.getPackageInfo(context.getPackageName(),
                        PackageManager.GET_SIGNING_CERTIFICATES);
                signatures = info.signingInfo.getApkContentsSigners();
            } else {
                PackageInfo info = pm.getPackageInfo(context.getPackageName(),
                        PackageManager.GET_SIGNATURES);
                signatures = info.signatures;
            }

            byte[] digest = MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < digest.length; i++) {
                if (i > 0) sb.append(':');
                sb.append(String.format("%02X", digest[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
