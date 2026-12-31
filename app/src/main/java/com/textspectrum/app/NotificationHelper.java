package com.textspectrum.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public class NotificationHelper {

    public static final String CHANNEL_ID = "messages";

    private final Context context;

    public NotificationHelper(Context context) {
        this.context = context.getApplicationContext();
        createChannel();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        // Delete old channel so the new sound is applied cleanly
        manager.deleteNotificationChannel(CHANNEL_ID);

        // Your custom Pop-up tone
        Uri soundUri = Uri.parse("android.resource://" + context.getPackageName() + "/" + R.raw.popup_tone);

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Messages",
                NotificationManager.IMPORTANCE_HIGH   // HIGH = sound + heads-up pop-up
        );
        channel.setDescription("Incoming message notifications");
        channel.enableVibration(true);
        channel.setSound(soundUri, attrs);
        channel.setLockscreenVisibility(NotificationCompat.VISIBILITY_PUBLIC);

        manager.createNotificationChannel(channel);
    }

    /**
     * Shows a system notification with your Pop-up tone + heads-up pop-up.
     * This sound will ONLY play through the system Notification — never inside the app.
     */
    public void showMessageNotification(String title, String body, String messageId) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("open_message_id", messageId);

        PendingIntent pending = PendingIntent.getActivity(
                context,
                messageId.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)   // use a white silhouette icon
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .setDefaults(NotificationCompat.DEFAULT_VIBRATE);
                // Sound comes only from the NotificationChannel — never played inside the app

        NotificationManagerCompat.from(context)
                .notify(messageId.hashCode(), builder.build());
    }
}