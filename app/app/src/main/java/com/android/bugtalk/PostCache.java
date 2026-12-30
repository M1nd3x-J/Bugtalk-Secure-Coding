package com.android.bugtalk;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

public class PostCache {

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

    public static void saveContent(Context context, int postId, String content) {
        ContentValues values = new ContentValues();
        values.put("content", content);
        context.getContentResolver().update(PostCacheProvider.POSTS_URI, values,
                "id = ?", new String[]{String.valueOf(postId)});
    }

    public static List<Post> search(Context context, String type, String keyword) {
        String selection = null;
        String[] args = null;
        if (!keyword.isEmpty()) {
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
