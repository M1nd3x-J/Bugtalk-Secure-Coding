package com.android.bugtalk;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.widget.ImageView;

import com.bumptech.glide.Glide;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

public class ImageUtil {

    public static String url(String path) {
        if (path == null) return null;
        if (path.startsWith("http")) return path;
        return ApiClient.BASE_URL + path;
    }

    public static void load(ImageView view, String path) {
        if (path == null) {
            Glide.with(view).clear(view);
        } else {
            Glide.with(view).load(url(path)).into(view);
        }
    }

    public static String getFileName(Context context, Uri uri) {
        try (Cursor cursor = context.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        }
        return "image.jpg";
    }

    public static byte[] readBytes(Context context, Uri uri) throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in == null) throw new IOException("파일을 열 수 없어요");
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        }
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024 * 1024) {
            return String.format(Locale.KOREA, "%d KB", Math.max(1, bytes / 1024));
        }
        return String.format(Locale.KOREA, "%.1f MB", bytes / 1024f / 1024f);
    }
}
