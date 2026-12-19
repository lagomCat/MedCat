package com.bayandin.medicamentstateregister;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

public class ExportDataService extends Service {

    public static final String CHANNEL_ID = "EXPORT_CHANNEL";
    public static final int NOTIFICATION_ID = 1;
    public static final String EXTRA_SKIP_RELEVANCE_CHECK = "skip_relevance_check";

    private volatile boolean isRunning = false;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d("Точка24", "Foreground: сервис инициализируется");
        createNotificationChannel();

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notification_updating_db))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setSmallIcon(R.drawable.ic_notification)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        Log.d("Точка225", "Foreground Service запущен");
    }

    private void createNotificationChannel() {
        String channelName = getString(R.string.notification_channel_name);
        String channelDescription = getString(R.string.notification_channel_desc);
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(channelDescription);

        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (notificationManager != null) {
            notificationManager.createNotificationChannel(channel);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (isRunning) {
            Log.d("Точка333", "Foreground уже запущен. Пропуск повторного старта.");
            return START_NOT_STICKY;
        }

        isRunning = true;
        boolean skipRelevanceCheck = intent != null && intent.getBooleanExtra(EXTRA_SKIP_RELEVANCE_CHECK, false);

        AppPreferences appPreferences = AppPreferences.getInstance(this);
        FileDownloader fileDownloader = FileDownloader.getInstance(this);
        ExportData exportData = ExportData.getInstance(this);
        exportData.setExportDataService(this);

        Thread thread = new Thread(() -> {
            try {
                if (!skipRelevanceCheck) {
                    fileDownloader.checkDatabaseRelevance();
                }
                if (appPreferences.isDatabaseOutdated()) {
                    Log.d("Точка28", "Foreground: вызов updateDatabaseSync");
                    exportData.updateDatabaseSync();
                } else {
                    stopSelf();
                }
            } catch (Exception e) {
                Log.e("ExportDataService", "Ошибка выполнения сервиса обновления", e);
                stopSelf();
            }
        }, "MedCat-Service-Worker");
        thread.start();

        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        isRunning = false;
        ExportData.getInstance(this).setExportDataService(null);
        Log.d("Точка30", "onDestroy: Foreground сервис завершен.");
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
