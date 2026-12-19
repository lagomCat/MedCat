package com.bayandin.medicamentstateregister;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

public class WorkScheduler {

    public static final String UNIQUE_WORK_NAME = "UpdateDatabaseTask";

    public static void scheduleUpdateWorker(Context context) {
        syncUpdateSchedule(context, false);
    }

    public static void rescheduleUpdateWorker(Context context) {
        syncUpdateSchedule(context, true);
    }

    public static void syncUpdateSchedule(Context context, boolean replaceExisting) {
        Context appContext = context.getApplicationContext();
        AppPreferences appPreferences = AppPreferences.getInstance(appContext);
        WorkManager workManager = WorkManager.getInstance(appContext);

        if (!appPreferences.isAutoUpdateEnabled()) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME);
            return;
        }

        int intervalHours = appPreferences.getUpdateIntervalHours();
        long initialDelay = computeInitialDelayMillis(intervalHours);

        Constraints constraints = new Constraints.Builder()
                .setRequiresDeviceIdle(false)
                .setRequiresBatteryNotLow(false)
                .setRequiresCharging(false)
                .setRequiresStorageNotLow(false)
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest updateRequest = new PeriodicWorkRequest.Builder(
                UpdateWorker.class,
                intervalHours,
                TimeUnit.HOURS
        )
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.MINUTES)
                .build();

        ExistingPeriodicWorkPolicy policy = replaceExisting
                ? ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
                : ExistingPeriodicWorkPolicy.KEEP;

        workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                policy,
                updateRequest
        );
    }

    private static long computeInitialDelayMillis(int intervalHours) {
        if (intervalHours < 24) {
            return TimeUnit.HOURS.toMillis(intervalHours);
        }
        Calendar currentTime = Calendar.getInstance();
        Calendar targetTime = Calendar.getInstance();
        targetTime.set(Calendar.HOUR_OF_DAY, 3);
        targetTime.set(Calendar.MINUTE, 37);
        targetTime.set(Calendar.SECOND, 0);
        targetTime.set(Calendar.MILLISECOND, 0);

        if (!targetTime.after(currentTime)) {
            targetTime.add(Calendar.DAY_OF_YEAR, 1);
        }
        return targetTime.getTimeInMillis() - currentTime.getTimeInMillis();
    }
}
