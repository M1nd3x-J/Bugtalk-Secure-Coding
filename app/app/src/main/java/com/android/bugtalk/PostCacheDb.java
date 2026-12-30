package com.android.bugtalk;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class PostCacheDb extends SQLiteOpenHelper {
    public static final String TABLE = "posts";
    private static final String DB_NAME = "post_cache.db";
    private static final int DB_VERSION = 1;

    public PostCacheDb(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "id INTEGER PRIMARY KEY, "
                + "title TEXT, "
                + "author TEXT, "
                + "author_image TEXT, "
                + "is_secret INTEGER, "
                + "has_image INTEGER, "
                + "comment_count INTEGER, "
                + "view_count INTEGER, "
                + "created_at INTEGER, "
                + "content TEXT)");   // 본문은 상세 화면을 열었을 때 채워짐
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // 캐시라서 구조가 바뀌면 그냥 지우고 다시 만들기
        db.execSQL("DROP TABLE IF EXISTS " + TABLE);
        onCreate(db);
    }
}
