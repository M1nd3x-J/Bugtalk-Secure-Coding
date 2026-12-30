package com.android.bugtalk;

import org.json.JSONObject;

public class PointLog {
    public final int id;
    public final String memo;
    public final String fromUser;
    public final String fromNickname;
    public final String toNickname;
    public final int amount;
    public final long createdAt;

    public PointLog(JSONObject json) {
        id = json.optInt("id");
        memo = json.isNull("memo") ? "" : json.optString("memo");   // null이면 "null" 글자가 들어가지 않게
        fromUser = json.optString("from_user");
        fromNickname = json.optString("from_nickname");
        toNickname = json.optString("to_nickname");
        amount = json.optInt("amount");
        createdAt = json.optLong("created_at");
    }

    // 내가 보낸 내역인지
    public boolean isSent() {
        return fromUser.equals(CurrentUser.username);
    }

    // 회원이 아니라 출석 이벤트에서 받은 내역인지
    public boolean isEvent() {
        return fromUser.equals("출석 이벤트");
    }
}