package com.android.bugtalk;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {
    private static final String PREF_NAME = "bugtalk_prefs";
    private static final String KEY_AUTO_LOGIN = "auto_login";
    private static final String KEY_USER_ID = "user_id";
    // [시큐어 코딩] V01: 비밀번호 대신 서버가 발급/폐기하는 refresh token 을 저장
    private static final String KEY_REFRESH = "refresh_token";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveLogin(String id, String refreshToken) {
        prefs.edit()
                .putBoolean(KEY_AUTO_LOGIN, true)
                .putString(KEY_USER_ID, id)
                // Keystore 기반 CryptoUtil 로 암호화해 저장(비번이 아니라 폐기 가능한 토큰)
                .putString(KEY_REFRESH, CryptoUtil.encrypt(refreshToken))
                .apply();
    }

    public boolean isAutoLogin() {
        return prefs.getBoolean(KEY_AUTO_LOGIN, false);
    }

    public String getUserId() {
        return prefs.getString(KEY_USER_ID, null);
    }

    public String getRefreshToken() {
        String saved = prefs.getString(KEY_REFRESH, null);
        return (saved != null) ? CryptoUtil.decrypt(saved) : null;
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}
