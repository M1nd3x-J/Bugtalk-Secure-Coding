package com.android.bugtalk;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

public class GiftChecker {
    private static final String PREF_NAME = "bugtalk_notice";

    public static void check(Context context) {
        if (CurrentUser.username == null) {
            return;
        }
        Context appContext = context.getApplicationContext();
        String key = "last_log_id_" + CurrentUser.username;

        ApiClient.get("/api/points", new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray logs = response.optJSONArray("logs");
                if (logs == null) {
                    return;
                }
                SharedPreferences prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
                int lastId = prefs.getInt(key, -1);
                int maxId = lastId;

                for (int i = 0; i < logs.length(); i++) {
                    JSONObject item = logs.optJSONObject(i);
                    if (item == null) continue;
                    PointLog log = new PointLog(item);
                    maxId = Math.max(maxId, log.id);

                    if (lastId == -1 || log.id <= lastId) continue;
                    if (log.isSent() || log.isEvent()) continue;
                    sendGiftBroadcast(appContext, log);
                }
                prefs.edit().putInt(key, maxId).apply();
            }

            @Override
            public void onFailure(String message) {
            }
        });
    }

    private static void sendGiftBroadcast(Context context, PointLog log) {
        Intent intent = new Intent(context, PointReceiver.class);
        intent.setAction(PointReceiver.ACTION_GIFT);
        intent.putExtra("log_id", log.id);
        intent.putExtra("from", log.fromNickname);
        intent.putExtra("amount", log.amount);
        intent.putExtra("memo", log.memo);
        intent.putExtra("next", new Intent(context, MyPageActivity.class));
        context.sendBroadcast(intent);
    }
}
