package com.android.bugtalk;

import android.content.Context;

public class DevConfig {
    private static final String PREF_NAME = "bugtalk_debug";
    private static final String KEY_SKIP_SECURITY = "skip_security";

    public static boolean isSkipSecurity(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_SKIP_SECURITY, false);
    }

    public static void setSkipSecurity(Context context, boolean skip) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_SKIP_SECURITY, skip).apply();
    }
}
