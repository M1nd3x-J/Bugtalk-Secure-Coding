package com.android.bugtalk;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class TimeUtil {
    public static String format(Context context, long createdAtSec) {
        long createdMs = createdAtSec * 1000;
        long now = System.currentTimeMillis();

        Calendar midnight = Calendar.getInstance();
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 0);
        midnight.set(Calendar.MILLISECOND, 0);

        if (createdMs >= midnight.getTimeInMillis()) {
            long minutes = (now - createdMs) / 60000;

            if (minutes < 1)
                return context.getString(R.string.time_just_now);
            if (minutes < 60)
                return context.getString(R.string.time_minutes, minutes);
            return context.getString(R.string.time_hours, minutes / 60);
        }
        return new SimpleDateFormat("MM.dd", Locale.KOREA).format(new Date(createdMs));
    }

    public static String formatDateTime(long createdAtSec) {
        return new SimpleDateFormat("MM.dd HH:mm", Locale.KOREA).format(new Date(createdAtSec * 1000));
    }
}