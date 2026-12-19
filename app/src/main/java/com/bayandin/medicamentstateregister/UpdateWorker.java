package com.bayandin.medicamentstateregister;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.ForegroundInfo;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public class UpdateWorker extends Worker {

    private static final String TAG = "UpdateWorker";

    public UpdateWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        AppPreferences appPreferences = AppPreferences.getInstance(context);

        if (!appPreferences.isAutoUpdateEnabled()) {
            Log.d(TAG, "Автоматическое обновление отключено в настройках.");
            return Result.success();
        }

        ExportData exportData = ExportData.getInstance(context);
        if (exportData.isUpdateProgress()) {
            Log.d(TAG, "Обновление уже выполняется.");
            return Result.success();
        }

        FileDownloader fileDownloader = FileDownloader.getInstance(context);
        boolean checkSuccess = fileDownloader.checkDatabaseRelevance();
        if (!checkSuccess) {
            Log.w(TAG, "Не удалось проверить актуальность базы. Попытка #" + (getRunAttemptCount() + 1));
            return getRunAttemptCount() < 3 ? Result.retry() : Result.failure();
        }

        if (!appPreferences.isDatabaseOutdated()) {
            Log.d(TAG, "База данных уже актуальна.");
            return Result.success();
        }

        tryPromoteToForeground(context);

        boolean updated = exportData.updateDatabaseSync();
        if (updated) {
            Log.d(TAG, "Фоновое обновление базы успешно завершено.");
            return Result.success();
        }

        if (!appPreferences.isCorrectSheetName() || appPreferences.isFileError()) {
            Log.e(TAG, "Ошибка формата/файла при обновлении, повторная попытка отложена.");
            return Result.failure();
        }

        return getRunAttemptCount() < 2 ? Result.retry() : Result.failure();
    }

    private void tryPromoteToForeground(Context context) {
        try {
            createNotificationChannel(context);
            Notification notification = new NotificationCompat.Builder(context, ExportDataService.CHANNEL_ID)
                    .setContentTitle(context.getString(R.string.app_name))
                    .setContentText(context.getString(R.string.notification_updating_db))
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setOngoing(true)
                    .setSmallIcon(R.drawable.ic_notification)
                    .build();

            ForegroundInfo foregroundInfo;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                foregroundInfo = new ForegroundInfo(
                        ExportDataService.NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                );
            } else {
                foregroundInfo = new ForegroundInfo(ExportDataService.NOTIFICATION_ID, notification);
            }
            setForegroundAsync(foregroundInfo).get();
        } catch (Exception e) {
            // На Android 12+ при включённой оптимизации батареи перевод фонового Worker в Foreground может быть запрещён;
            // в этом случае продолжаем выполнение в обычном окне WorkManager.
            Log.w(TAG, "Продолжение фонового обновления без ForegroundInfo: " + e.getMessage());
        }
    }

    private void createNotificationChannel(Context context) {
        NotificationManager notificationManager = context.getSystemService(NotificationManager.class);
        if (notificationManager != null) {
            NotificationChannel channel = new NotificationChannel(
                    ExportDataService.CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(context.getString(R.string.notification_channel_desc));
            notificationManager.createNotificationChannel(channel);
        }
    }
}
