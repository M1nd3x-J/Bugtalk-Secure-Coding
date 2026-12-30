package com.android.bugtalk;

import org.json.JSONObject;

public class Comment {
    public final int id;
    public final String author;
    public final String authorImage;
    public final String content;
    public final long createdAt;

    public Comment(JSONObject json) {
        id = json.optInt("id");
        author = json.optString("author");
        authorImage = json.isNull("author_image") ? null : json.optString("author_image");
        content = json.optString("content");
        createdAt = json.optLong("created_at");
    }
}