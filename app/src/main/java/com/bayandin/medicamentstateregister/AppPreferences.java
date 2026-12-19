package com.bayandin.medicamentstateregister;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

public class AppPreferences {

    private static AppPreferences instance;
    private final SharedPreferences sharedPreferences;

    private static final String PREF_NAME = "app_preferences";
    private static final String KEY_DATABASE_OUTDATED = "isDatabaseOutdated";
    private static final String NEW_GUID = "isFileGuid";
    private static final String CURRENT_GUID = "f25639f5-0b79-4544-9bb8-af5e57e83c8d2"; // GUID интегрированной базы данных
    private static final String SUCCESSFUL_UPDATE_DB = "isSuccessfulUpdateDB";
    private static final String ROWS_OLD_DB = "isRowsOldDB";
    private static final String ROWS_CURRENT_DB = "isRowsCurrentDB";
    private static final String DATE_OF_UPDATE = "isDateUpdate";
    private static final String COUNT_EXCEPTIONS = "isCountExceptions";
    private static final String FILE_ERROR = "isFileError";
    private static final String CORRECT_SHEET_NAME = "isCorrectSheetName";
    private static final String KEY_AUTO_UPDATE_ENABLED = "auto_update_enabled";
    private static final String KEY_UPDATE_INTERVAL_HOURS = "update_interval_hours";
    private static final String KEY_LAST_CHECK_TIME = "last_check_time";
    private static final String KEY_LAST_CHECK_STATUS = "last_check_status";

    public static final String KEY_MARKUP_UNDER_100 = "markup_under_100";
    public static final String KEY_MARKUP_100_TO_500 = "markup_100_to_500";
    public static final String KEY_MARKUP_OVER_500 = "markup_over_500";

    public static final double DEFAULT_MARKUP_UNDER_100 = 17.0;
    public static final double DEFAULT_MARKUP_100_TO_500 = 16.0;
    public static final double DEFAULT_MARKUP_OVER_500 = 14.0;

    public static final int DEFAULT_UPDATE_INTERVAL_HOURS = 24;

    private final MutableLiveData<Boolean> isCorrectSheetNameLD = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isFileErrorLD = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isSuccessfulUpdateLD = new MutableLiveData<>();
    private final MutableLiveData<String> lastCheckTimeLD = new MutableLiveData<>();

    private AppPreferences(Context context) {
        this.sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized AppPreferences getInstance(Context context) {
        if (instance == null) {
            instance = new AppPreferences(context.getApplicationContext());
        }
        return instance;
    }

    public LiveData<Boolean> getIsSuccessfulUpdateLD() {
        return isSuccessfulUpdateLD;
    }

    public LiveData<Boolean> getIsCorrectSheetNameLD() {
        return isCorrectSheetNameLD;
    }

    public LiveData<Boolean> getIsFileErrorLD() {
        return isFileErrorLD;
    }

    public LiveData<String> getLastCheckTimeLD() {
        return lastCheckTimeLD;
    }

    public void setCorrectSheetName(Boolean isCorrectSheetName) {
        Log.d("Флаги", "Запись флага isCorrectSheetName = " + isCorrectSheetName);
        isCorrectSheetNameLD.postValue(isCorrectSheetName);
        sharedPreferences.edit().putBoolean(CORRECT_SHEET_NAME, isCorrectSheetName).apply();
    }

    public boolean isCorrectSheetName() {
        return sharedPreferences.getBoolean(CORRECT_SHEET_NAME, true);
    }

    public void setAutoUpdateEnabled(boolean enabled) {
        sharedPreferences.edit().putBoolean(KEY_AUTO_UPDATE_ENABLED, enabled).apply();
    }

    public boolean isAutoUpdateEnabled() {
        return sharedPreferences.getBoolean(KEY_AUTO_UPDATE_ENABLED, true);
    }

    public void setUpdateIntervalHours(int hours) {
        int normalized = Math.max(12, hours);
        sharedPreferences.edit().putInt(KEY_UPDATE_INTERVAL_HOURS, normalized).apply();
    }

    public int getUpdateIntervalHours() {
        return sharedPreferences.getInt(KEY_UPDATE_INTERVAL_HOURS, DEFAULT_UPDATE_INTERVAL_HOURS);
    }

    public void setLastCheckTime(String dateTime) {
        sharedPreferences.edit().putString(KEY_LAST_CHECK_TIME, dateTime).apply();
        lastCheckTimeLD.postValue(dateTime);
    }

    public String getLastCheckTime() {
        return sharedPreferences.getString(KEY_LAST_CHECK_TIME, "");
    }

    public void setLastCheckStatus(String status) {
        sharedPreferences.edit().putString(KEY_LAST_CHECK_STATUS, status).apply();
    }

    public String getLastCheckStatus() {
        return sharedPreferences.getString(KEY_LAST_CHECK_STATUS, "");
    }

    public void setFileError(boolean isFileError) {
        sharedPreferences.edit().putBoolean(FILE_ERROR, isFileError).apply();
        isFileErrorLD.postValue(isFileError);
    }

    public boolean isFileError() {
        return sharedPreferences.getBoolean(FILE_ERROR, false);
    }

    public void setCountExceptions(int countExceptions) {
        sharedPreferences.edit().putInt(COUNT_EXCEPTIONS, countExceptions).apply();
    }

    public int getCountExceptions() {
        return sharedPreferences.getInt(COUNT_EXCEPTIONS, 0);
    }

    public void setDateOfUpdate(String dateUpdate) {
        sharedPreferences.edit().putString(DATE_OF_UPDATE, dateUpdate).apply();
    }

    public String getGetDateOfUpdate() {
        return sharedPreferences.getString(DATE_OF_UPDATE, "16 ноября 2024 г.");
    }

    public void setRowsOldDb(long rowsOldDb) {
        sharedPreferences.edit().putLong(ROWS_OLD_DB, rowsOldDb).apply();
    }

    public long getRowsOldDB() {
        return sharedPreferences.getLong(ROWS_OLD_DB, 0);
    }

    public void setRowsCurrentDb(long rowsCurrentDb) {
        sharedPreferences.edit().putLong(ROWS_CURRENT_DB, rowsCurrentDb).apply();
    }

    public long getRowsCurrentDB() {
        return sharedPreferences.getLong(ROWS_CURRENT_DB, 0);
    }

    public void setSuccessfulUpdateDB(boolean isSuccessfulUpdateDB) {
        isSuccessfulUpdateLD.postValue(isSuccessfulUpdateDB);
        sharedPreferences.edit().putBoolean(SUCCESSFUL_UPDATE_DB, isSuccessfulUpdateDB).apply();
    }

    public void setCurrentGuid(String currentGuid) {
        sharedPreferences.edit().putString(CURRENT_GUID, currentGuid).apply();
    }

    public String getCurrentGuid() {
        return sharedPreferences.getString(CURRENT_GUID, "DEFAULT");
    }

    public void setNewGuid(String newGuid) {
        sharedPreferences.edit().putString(NEW_GUID, newGuid).apply();
    }

    public String getNewGuid() {
        return sharedPreferences.getString(NEW_GUID, "no_new_guid");
    }

    public void setDatabaseOutdated(boolean isOutdated) {
        sharedPreferences.edit().putBoolean(KEY_DATABASE_OUTDATED, isOutdated).apply();
    }

    public boolean isDatabaseOutdated() {
        return sharedPreferences.getBoolean(KEY_DATABASE_OUTDATED, false);
    }

    public double getMarkupUnder100() {
        return Double.longBitsToDouble(sharedPreferences.getLong(KEY_MARKUP_UNDER_100, Double.doubleToLongBits(DEFAULT_MARKUP_UNDER_100)));
    }

    public void setMarkupUnder100(double percent) {
        sharedPreferences.edit().putLong(KEY_MARKUP_UNDER_100, Double.doubleToLongBits(percent)).apply();
    }

    public double getMarkup100To500() {
        return Double.longBitsToDouble(sharedPreferences.getLong(KEY_MARKUP_100_TO_500, Double.doubleToLongBits(DEFAULT_MARKUP_100_TO_500)));
    }

    public void setMarkup100To500(double percent) {
        sharedPreferences.edit().putLong(KEY_MARKUP_100_TO_500, Double.doubleToLongBits(percent)).apply();
    }

    public double getMarkupOver500() {
        return Double.longBitsToDouble(sharedPreferences.getLong(KEY_MARKUP_OVER_500, Double.doubleToLongBits(DEFAULT_MARKUP_OVER_500)));
    }

    public void setMarkupOver500(double percent) {
        sharedPreferences.edit().putLong(KEY_MARKUP_OVER_500, Double.doubleToLongBits(percent)).apply();
    }

    public void resetMarkupsToDefault() {
        sharedPreferences.edit()
                .putLong(KEY_MARKUP_UNDER_100, Double.doubleToLongBits(DEFAULT_MARKUP_UNDER_100))
                .putLong(KEY_MARKUP_100_TO_500, Double.doubleToLongBits(DEFAULT_MARKUP_100_TO_500))
                .putLong(KEY_MARKUP_OVER_500, Double.doubleToLongBits(DEFAULT_MARKUP_OVER_500))
                .apply();
    }
}
