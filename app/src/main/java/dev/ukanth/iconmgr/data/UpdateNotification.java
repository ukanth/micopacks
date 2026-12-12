package dev.ukanth.iconmgr.data;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;

import dev.ukanth.iconmgr.MainActivity;
import dev.ukanth.iconmgr.Prefs;
import dev.ukanth.iconmgr.R;
import dev.ukanth.iconmgr.dao.PackUpdate;

final class UpdateNotification {
    private static final String CHANNEL = "pack_updates";

    static void show(Context context, PackUpdate change) {
        if (!PreferenceManager.getDefaultSharedPreferences(context).getBoolean(Prefs.NOTIFY_UPDATES, false)) return;
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                    context.getString(R.string.pack_updates), NotificationManager.IMPORTANCE_DEFAULT));
        }
        Intent history = new Intent(context, MainActivity.class)
                .setAction("dev.ukanth.iconmgr.SHOW_UPDATES")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("show_updates", true);
        PendingIntent target = PendingIntent.getActivity(context, 0, history,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.notify(change.packPkg, 1, new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.iconpack)
                .setContentTitle(context.getString(R.string.update_title, change.packName))
                .setContentText(context.getString(R.string.update_summary, change.gainedCount(), change.lostCount()))
                .setContentIntent(target).setAutoCancel(true).build());
    }
}
