package com.android.bugtalk;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

public class BioStore {
    private static final String PREF_NAME = "bugtalk_bio";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_ID = "user_id";
    // [시큐어 코딩] V07: 생체인증 전용 Keystore 키로 암호화한 refresh token (IV + 암호문)
    private static final String KEY_IV = "token_iv";
    private static final String KEY_CT = "token_ct";

    private final SharedPreferences prefs;

    public BioStore(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void enable(String id, String ivB64, String ctB64) {
        prefs.edit()
                .putBoolean(KEY_ENABLED, true)
                .putString(KEY_ID, id)
                .putString(KEY_IV, ivB64)
                .putString(KEY_CT, ctB64)
                .apply();
    }

    public boolean isEnabled() {
        return prefs.getBoolean(KEY_ENABLED, false);
    }

    public boolean isEnabledFor(String id) {
        return isEnabled() && id != null && id.equals(getUserId());
    }

    public String getUserId() {
        return prefs.getString(KEY_ID, null);
    }

    public byte[] getIv() {
        String s = prefs.getString(KEY_IV, null);
        return (s != null) ? Base64.decode(s, Base64.NO_WRAP) : null;
    }

    public String getCipherText() {
        return prefs.getString(KEY_CT, null);
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}
