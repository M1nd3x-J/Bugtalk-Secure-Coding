package com.android.bugtalk;

import org.json.JSONObject;

public class CurrentUser {
    public static String username;
    public static String nickname;
    public static String role;
    public static String email;
    public static String phone;

    public static void set(JSONObject user) {
        if (user==null)
            return;

        username = user.optString("username");
        nickname = user.optString("nickname");
        role = user.optString("role");
        email = user.optString("email");
        phone = user.optString("phone");
    }

    public static void clear() {
        username = null;
        nickname = null;
        role = null;
        email = null;
        phone = null;
    }

    public static boolean isAdmin() {
        return "admin".equals(role);
    }
}
