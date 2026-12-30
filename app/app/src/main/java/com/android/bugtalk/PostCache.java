package com.android.bugtalk;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

public class PostCache {

    // 서버에서 받은 목록 저장 (이미 있는 글은 고치고, 없는 글은 추가)
    public static void savePosts(Context context, List<Post> posts) {
        ContentResolver resolver = context.getContentResolver();
        for (Post post : posts) {
            ContentValues values = new ContentValues();
            values.put("title", post.title);
            values.put("author", post.author);
            values.put("author_image", post.authorImage);
            values.put("is_secret", post.secret ? 1 : 0);
            values.put("has_image", post.hasImage ? 1 : 0);
            values.put("comment_count", post.commentCount);
            values.put("view_count", post.viewCount);
            values.put("created_at", post.createdAt);

            int updated = resolver.update(PostCacheProvider.POSTS_URI, values,
                    "id = ?", new String[]{String.valueOf(post.id)});
            if (updated == 0) {
                values.put("id", post.id);
                resolver.insert(PostCacheProvider.POSTS_URI, values);
            }
        }
    }

    // 상세 화면에서 받은 본문 저장
    public static void saveContent(Context context, int postId, String content) {
        ContentValues values = new ContentValues();
        values.put("content", content);
        context.getContentResolver().update(PostCacheProvider.POSTS_URI, values,
                "id = ?", new String[]{String.valueOf(postId)});
    }

    // 저장된 글에서 검색 (검색어가 비면 전부)
    public static List<Post> search(Context context, String type, String keyword) {
        String selection = null;
        String[] args = null;
        if (!keyword.isEmpty()) {
            // [시큐어] V19: 검색어를 문자열에 붙이지 않고 ? 파라미터로 바인딩
            String like = "%" + keyword + "%";
            switch (type) {
                case "content":       selection = "content LIKE ?"; args = new String[]{like}; break;
                case "title_content": selection = "(title LIKE ? OR content LIKE ?)"; args = new String[]{like, like}; break;
                case "author":        selection = "author LIKE ?"; args = new String[]{like}; break;
                default:              selection = "title LIKE ?"; args = new String[]{like}; break;
            }
        }

        List<Post> posts = new ArrayList<>();
        try (Cursor cursor = context.getContentResolver().query(
                PostCacheProvider.POSTS_URI, null, selection, args, "id DESC")) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    posts.add(new Post(cursor));
                }
            }
        }
        return posts;
    }
}
