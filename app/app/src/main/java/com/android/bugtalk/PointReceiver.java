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
    private static final String CHANNEL_ID = "gift_alert";   // 채널 중요도는 만든 뒤 못 바꿔서 새 ID로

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

        // [시큐어] V18: 외부에서 전달된 next Intent는 신뢰하지 않고, 항상 내 정보 화면만 연다
        Intent next = new Intent(context, MyPageActivity.class);

        // [시큐어] V18: FLAG_IMMUTABLE 로 PendingIntent 내용 변조 차단
        PendingIntent pendingIntent = PendingIntent.getActivity(context, logId, next,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.blue))
                .setContentTitle(context.getString(R.string.notice_gift_title))
                .setContentText(text)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);   // 누르면 알림 지우기

        // Android 13 이상은 사용자가 알림을 허용해야 띄울 수 있음
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        createChannel(context);
        NotificationManagerCompat.from(context).notify(logId, builder.build());
    }

    // Android 8 이상은 알림을 "채널"에 넣어야 함 (설정 앱에서 채널별로 켜고 끌 수 있음)
    private void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.notice_channel_gift),
                NotificationManager.IMPORTANCE_HIGH);   // HIGH여야 화면 위에 팝업으로 뜸
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
}
