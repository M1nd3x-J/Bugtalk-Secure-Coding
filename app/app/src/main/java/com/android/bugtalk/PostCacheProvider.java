package com.android.bugtalk;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class PostCacheProvider extends ContentProvider {
    public static final String AUTHORITY = "com.android.bugtalk.postcache";
    public static final Uri POSTS_URI = Uri.parse("content://" + AUTHORITY + "/posts");

    private PostCacheDb dbHelper;

    @Override
    public boolean onCreate() {
        dbHelper = new PostCacheDb(getContext());
        return true;
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection,
                        @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        // [취약점 심기] 받은 조건을 그대로 사용
        return db.query(PostCacheDb.TABLE, projection, selection, selectionArgs, null, null, sortOrder);
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        long id = dbHelper.getWritableDatabase().insert(PostCacheDb.TABLE, null, values);
        return ContentUris.withAppendedId(POSTS_URI, id);
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection,
                      @Nullable String[] selectionArgs) {
        return dbHelper.getWritableDatabase().update(PostCacheDb.TABLE, values, selection, selectionArgs);
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        return dbHelper.getWritableDatabase().delete(PostCacheDb.TABLE, selection, selectionArgs);
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        return "vnd.android.cursor.dir/vnd.com.android.bugtalk.post";
    }
}
