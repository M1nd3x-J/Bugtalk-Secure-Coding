package com.android.bugtalk;

import android.database.Cursor;

import org.json.JSONObject;

public class Post {
    public final int id;
    public final String title;
    public final String author;
    public final String authorImage;   // 프로필 사진 주소 (없으면 null)
    public final boolean secret;
    public final boolean hasImage;
    public final int commentCount;
    public final int viewCount;
    public final long createdAt;

    public Post(JSONObject json) {
        id = json.optInt("id");
        title = json.optString("title");
        author = json.optString("author");
        authorImage = json.isNull("author_image") ? null : json.optString("author_image");
        secret = json.optInt("is_secret") == 1;
        hasImage = json.optInt("has_image") == 1;
        commentCount = json.optInt("comment_count");
        viewCount = json.optInt("view_count");
        createdAt = json.optLong("created_at");
    }

    // 글 캐시(DB)에서 읽은 한 줄로 만들기
    public Post(Cursor c) {
        id = c.getInt(c.getColumnIndexOrThrow("id"));
        title = c.getString(c.getColumnIndexOrThrow("title"));
        author = c.getString(c.getColumnIndexOrThrow("author"));
        int imageIndex = c.getColumnIndexOrThrow("author_image");
        authorImage = c.isNull(imageIndex) ? null : c.getString(imageIndex);
        secret = c.getInt(c.getColumnIndexOrThrow("is_secret")) == 1;
        hasImage = c.getInt(c.getColumnIndexOrThrow("has_image")) == 1;
        commentCount = c.getInt(c.getColumnIndexOrThrow("comment_count"));
        viewCount = c.getInt(c.getColumnIndexOrThrow("view_count"));
        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
    }
}