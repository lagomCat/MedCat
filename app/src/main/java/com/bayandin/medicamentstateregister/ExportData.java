package com.bayandin.medicamentstateregister;

import android.content.Context;
import android.os.PowerManager;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class ExportData {
    private static ExportData instance;
    private static final int MAX_ATTEMPTS = 3;

    private final Context context;
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private final AtomicBoolean isUpdating = new AtomicBoolean(false);
    private volatile boolean updateProgress = false;
    private volatile ExportDataService exportDataService;

    private final MutableLiveData<Boolean> updateProgressLD = new MutableLiveData<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "MedCat-Update-Thread");
        thread.setPriority(Thread.NORM_PRIORITY);
        return thread;
    });

    private ExportData(Context context) {
        this.context = context.getApplicationContext();
    }

    public static synchronized ExportData getInstance(Context context) {
        if (instance == null) {
            instance = new ExportData(context);
        }
        return instance;
    }

    public void setExportDataService(ExportDataService service) {
        this.exportDataService = service;
    }

    public boolean isUpdateProgress() {
        return updateProgress;
    }

    public void setUpdateProgress(boolean updateProgress) {
        this.updateProgress = updateProgress;
    }

    public LiveData<Boolean> getUpdateProgressLD() {
        return updateProgressLD;
    }

    // Асинхронный запуск (например, из ExportDataService)
    public void updateDatabase() {
        executor.execute(this::updateDatabaseSync);
    }

    // Синхронное выполнение полного цикла обновления базы (используется и WorkManager, и Service)
    public boolean updateDatabaseSync() {
        if (!isUpdating.compareAndSet(false, true)) {
            Log.d("Точка31", "updateDatabaseSync: обновление уже выполняется, пропуск дублирующего запуска.");
            return false;
        }

        Log.d("Точка31", "updateDatabaseSync: старт");
        ExcelReader excelReader = ExcelReader.getInstance(context);
        FileDownloader fileDownloader = FileDownloader.getInstance(context);
        AppPreferences appPreferences = AppPreferences.getInstance(context);

        setUpdateProgress(true);
        updateProgressLD.postValue(true);
        appPreferences.setFileError(false);

        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wakeLock = powerManager != null
                ? powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MedCat::DatabaseUpdateWakeLock")
                : null;
        if (wakeLock != null) {
            wakeLock.acquire(10 * 60 * 1000L);
        }

        boolean success = false;
        boolean sheetError = false;
        boolean tableCheckFailed = false;

        try {
            File medCatDir = MedCatDirectory.getMedCatDir(context);

            for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                Log.d("Точка33", "Попытка обновления №" + attempt);
                fileDownloader.cleanDirectoryUpdate();

                if (!fileDownloader.downloadZipFile(context)) {
                    Log.w("Точка34", "Не удалось скачать архив (попытка " + attempt + ")");
                    continue;
                }

                if (!fileDownloader.unzipAndDeleteArchive(context)) {
                    Log.w("Точка34", "Не удалось распаковать архив (попытка " + attempt + ")");
                    continue;
                }

                File excelFile = findExcelFile(medCatDir);
                if (excelFile == null) {
                    Log.w("Точка34", "Файл Excel не найден после распаковки (попытка " + attempt + ")");
                    continue;
                }

                if (!excelReader.checkTableExcel(excelFile)) {
                    if (!appPreferences.isCorrectSheetName()) {
                        Log.e("Точка35", "Не найден целевой лист в таблице Excel.");
                        sheetError = true;
                        break;
                    }
                    Log.w("Точка35", "Проверка структуры таблицы Excel не пройдена (попытка " + attempt + ")");
                    tableCheckFailed = true;
                    continue;
                }

                if (excelReader.exportToDatabase(excelFile)) {
                    appPreferences.setCurrentGuid(appPreferences.getNewGuid());
                    appPreferences.setDateOfUpdate(LocalDateTime.now().format(formatter));
                    appPreferences.setDatabaseOutdated(false);
                    appPreferences.setFileError(false);
                    appPreferences.setCountExceptions(0);
                    appPreferences.setLastCheckStatus("actual");
                    appPreferences.setSuccessfulUpdateDB(true);
                    success = true;
                    break;
                } else {
                    Log.w("Точка35", "Ошибка экспорта в базу данных (попытка " + attempt + ")");
                }
            }

            if (!success) {
                appPreferences.setDatabaseOutdated(true);
                appPreferences.setSuccessfulUpdateDB(false);
                if (!sheetError && tableCheckFailed) {
                    appPreferences.setFileError(true);
                } else if (!sheetError) {
                    appPreferences.setFileError(true);
                }
            }
        } catch (Exception e) {
            Log.e("Точка34", "Непредвиденная ошибка обновления БД", e);
            appPreferences.setSuccessfulUpdateDB(false);
            appPreferences.setFileError(true);
        } finally {
            fileDownloader.cleanDirectoryUpdate();
            setUpdateProgress(false);
            updateProgressLD.postValue(false);
            isUpdating.set(false);
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
            ExportDataService service = this.exportDataService;
            if (service != null) {
                service.stopSelf();
            }
            Log.d("Точка37", "updateDatabaseSync: завершено, success=" + success);
        }

        return success;
    }

    private File findExcelFile(File directory) {
        if (directory == null || !directory.exists()) {
            return null;
        }
        File[] files = directory.listFiles();
        if (files == null) {
            return null;
        }
        File fallback = null;
        for (File file : files) {
            if (file.isDirectory()) {
                File nested = findExcelFile(file);
                if (nested != null) {
                    return nested;
                }
            } else {
                String lower = file.getName().toLowerCase(Locale.ROOT);
                if (lower.endsWith(".xlsx") || lower.endsWith(".xls")) {
                    return file;
                }
                if (fallback == null) {
                    fallback = file;
                }
            }
        }
        return fallback;
    }
}
