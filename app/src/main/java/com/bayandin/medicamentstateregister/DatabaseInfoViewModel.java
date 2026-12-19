package com.bayandin.medicamentstateregister;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DatabaseInfoViewModel extends AndroidViewModel {

    private final ExportData exportData = ExportData.getInstance(getApplication());
    private final AppPreferences appPreferences = AppPreferences.getInstance(getApplication());
    private final ExcelReader excelReader = ExcelReader.getInstance(getApplication());
    private final FileDownloader fileDownloader = FileDownloader.getInstance(getApplication());
    private final MutableLiveData<Integer> databaseRowCountLD = new MutableLiveData<>();
    private final ExecutorService dbCountExecutor = Executors.newSingleThreadExecutor();

    public DatabaseInfoViewModel(@NonNull Application application) {
        super(application);
    }

    public void startExportDataService(Context context) {
        startExportDataService(context, false);
    }

    public void startExportDataService(Context context, boolean skipRelevanceCheck) {
        Intent intent = new Intent(context, ExportDataService.class);
        intent.putExtra(ExportDataService.EXTRA_SKIP_RELEVANCE_CHECK, skipRelevanceCheck);
        Log.d("Точка20", "Запрос старта Foreground от DatabaseInfoViewModel");
        context.startForegroundService(intent);
    }

    public void refreshDatabaseRowCount() {
        dbCountExecutor.execute(() -> {
            try {
                int count = Database.getInstance(getApplication()).medicamentsDao().getCount();
                databaseRowCountLD.postValue(count);
            } catch (Exception e) {
                Log.w("DatabaseInfoViewModel", "Не удалось подсчитать строки в БД", e);
            }
        });
    }

    public LiveData<Integer> getDatabaseRowCountLD() {
        return databaseRowCountLD;
    }

    public LiveData<String> getRowsPercentagesCount() {
        return excelReader.getRowsPercentagesCount();
    }

    public LiveData<String> getOldRows() {
        return excelReader.getOldRows();
    }

    public LiveData<String> getNewRows() {
        return excelReader.getNewRows();
    }

    public LiveData<String> getCountRows() {
        return excelReader.getCountRows();
    }

    public LiveData<Boolean> getIsUpdateInProgressLD() {
        return exportData.getUpdateProgressLD();
    }

    public LiveData<Boolean> getIsCorrectSheetNameLD() {
        return appPreferences.getIsCorrectSheetNameLD();
    }

    public LiveData<Boolean> getIsFileErrorLD() {
        return appPreferences.getIsFileErrorLD();
    }

    public LiveData<String> getLastCheckTimeLD() {
        return appPreferences.getLastCheckTimeLD();
    }

    public boolean checkDatabaseRelevance() {
        return fileDownloader.checkDatabaseRelevance();
    }

    public void setSuccessfulUpdateDB(boolean isSuccessfulUpdateDB) {
        appPreferences.setSuccessfulUpdateDB(isSuccessfulUpdateDB);
    }

    public LiveData<Boolean> isSuccessfulUpdateLD() {
        return appPreferences.getIsSuccessfulUpdateLD();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        dbCountExecutor.shutdownNow();
    }
}
