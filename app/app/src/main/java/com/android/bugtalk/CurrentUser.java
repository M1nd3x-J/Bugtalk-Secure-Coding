package com.android.bugtalk;

import org.json.JSONObject;

public class CurrentUser {
    public static String username;
    public static String nickname;
    public static String role;
    public static String email;     // 12단계
    public static String phone;     // 12단계

    public static void set(JSONObject user) {
        if (user==null)
            return;

        username = user.optString("username");
        nickname = user.optString("nickname");
        role = user.optString("role");
        email = user.optString("email");     // 12단계
        phone = user.optString("phone");     // 12단계
    }

    public static void clear() {
        username = null;
        nickname = null;
        role = null;
        email = null;     // 12단계
        phone = null;     // 12단계
    }

    public static boolean isAdmin() {
        return "admin".equals(role);
    }
}
