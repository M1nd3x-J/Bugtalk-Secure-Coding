package com.android.bugtalk;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.IntentCompat;

public class PointReceiver extends BroadcastReceiver {
    public static final String ACTION_GIFT = "com.android.bugtalk.GIFT_RECEIVED";
    private static final String CHANNEL_ID = "gift_alert";

    @Override
    public void onReceive(Context context, Intent intent) {
        String from = intent.getStringExtra("from");
        int amount = intent.getIntExtra("amount", 0);
        String memo = intent.getStringExtra("memo");
        int logId = intent.getIntExtra("log_id", 0);

        String text = context.getString(R.string.notice_gift_text, from, amount);
        if (memo != null && !memo.isEmpty()) {
            text += " · " + memo;
        }

        Intent next = new Intent(context, MyPageActivity.class);

        PendingIntent pendingIntent = PendingIntent.getActivity(context, logId, next,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.blue))
                .setContentTitle(context.getString(R.string.notice_gift_title))
                .setContentText(text)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        createChannel(context);
        NotificationManagerCompat.from(context).notify(logId, builder.build());
    }

    private void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.notice_channel_gift),
                NotificationManager.IMPORTANCE_HIGH);
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
}
