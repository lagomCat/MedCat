package com.bayandin.medicamentstateregister;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.LinkedList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DatabaseInfo extends AppCompatActivity {

    private static final int MAX_LOG_LINES = 50;

    private LinearLayout layoutDbStatusBadge;
    private View viewDbStatusDot;
    private TextView textViewDbStatusBadge;
    private TextView textViewOldGuid;
    private TextView textViewNewGuid;
    private TextView textViewNewRows;
    private TextView textViewOldRows;
    private TextView textViewDateOfUpdate;
    private TextView textViewLastCheck;
    private TextView textViewOtherInformation;
    private TextView textViewFileError;
    private MaterialSwitch switchAutoUpdate;
    private TextView textViewAutoUpdateSummary;
    private LinearLayout layoutUpdateInterval;
    private TextView textViewUpdateIntervalValue;
    private LinearLayout cardBatteryAllowed;
    private LinearLayout cardBatteryWarning;
    private Button buttonTest;
    private Button buttonSettings;
    private Button buttonCheckUpdates;
    private ScrollView consoleScrollView;
    private TextView consoleTextView;

    private final LinkedList<String> logMessages = new LinkedList<>();
    private final ExecutorService checkExecutor = Executors.newSingleThreadExecutor();
    private Integer liveDbRowCount = null;
    private boolean isManualChecking = false;

    private void initView() {
        layoutDbStatusBadge = findViewById(R.id.layoutDbStatusBadge);
        viewDbStatusDot = findViewById(R.id.viewDbStatusDot);
        textViewDbStatusBadge = findViewById(R.id.textViewDbStatusBadge);
        textViewOldGuid = findViewById(R.id.textViewOldGuid);
        textViewNewGuid = findViewById(R.id.textViewNewGuid);
        textViewDateOfUpdate = findViewById(R.id.textViewDateOfUpdate);
        textViewLastCheck = findViewById(R.id.textViewLastCheck);
        buttonTest = findViewById(R.id.buttonTest);
        consoleScrollView = findViewById(R.id.scrollView3);
        consoleTextView = findViewById(R.id.consoleTextView);
        textViewFileError = findViewById(R.id.textViewFileError);
        textViewNewRows = findViewById(R.id.textViewNewRows);
        textViewOldRows = findViewById(R.id.textViewOldRows);
        textViewOtherInformation = findViewById(R.id.textViewOtherInformation);
        switchAutoUpdate = findViewById(R.id.switchAutoUpdate);
        textViewAutoUpdateSummary = findViewById(R.id.textViewAutoUpdateSummary);
        layoutUpdateInterval = findViewById(R.id.layoutUpdateInterval);
        textViewUpdateIntervalValue = findViewById(R.id.textViewUpdateIntervalValue);
        cardBatteryAllowed = findViewById(R.id.cardBatteryAllowed);
        cardBatteryWarning = findViewById(R.id.cardBatteryWarning);
        buttonSettings = findViewById(R.id.buttonSettings);
        buttonCheckUpdates = findViewById(R.id.buttonCheckUpdates);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_database_info);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        AppPreferences appPreferences = AppPreferences.getInstance(this);
        ExportData exportData = ExportData.getInstance(getApplication());
        DatabaseInfoViewModel viewModel = new ViewModelProvider(this).get(DatabaseInfoViewModel.class);
        initView();

        buttonSettings.setOnClickListener(view -> {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.fromParts("package", getPackageName(), null));
            startActivity(intent);
        });

        buttonCheckUpdates.setOnClickListener(v -> checkForUpdatesManually(viewModel, appPreferences));

        setupAutoUpdateControls(appPreferences);
        updateBatteryOptimizationStatus();
        setTextViews(appPreferences);
        updateStatusBadge(appPreferences, exportData);
        updateCheckButtonState(exportData.isUpdateProgress());
        showLogData(viewModel);
        viewModel.refreshDatabaseRowCount();

        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Intent intent = HeadingsList.newIntent(DatabaseInfo.this);
                startActivity(intent);
                finish();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, callback);

        viewModel.getDatabaseRowCountLD().observe(this, count -> {
            liveDbRowCount = count;
            setTextViews(appPreferences);
        });

        viewModel.getLastCheckTimeLD().observe(this, lastCheck -> {
            setTextViews(appPreferences);
            updateStatusBadge(appPreferences, exportData);
        });

        viewModel.getIsUpdateInProgressLD().observe(this, updateProgress -> {
            boolean inProgress = Boolean.TRUE.equals(updateProgress);
            updateCheckButtonState(inProgress);
            setTextViews(appPreferences);
            updateStatusBadge(appPreferences, exportData);
            if (!inProgress) {
                viewModel.refreshDatabaseRowCount();
                if (!appPreferences.isDatabaseOutdated() && !appPreferences.isFileError() && appPreferences.isCorrectSheetName()) {
                    logToConsole(getString(R.string.update_finished));
                } else if (appPreferences.isFileError() || !appPreferences.isCorrectSheetName()) {
                    logToConsole(getString(R.string.update_failed));
                }
            }
        });

        viewModel.getIsCorrectSheetNameLD().observe(this, isCorrectSheetName -> {
            if (Boolean.FALSE.equals(isCorrectSheetName)) {
                textViewOtherInformation.setVisibility(View.VISIBLE);
                textViewOtherInformation.setText(R.string.incorrect_sheet);
            } else {
                textViewOtherInformation.setVisibility(View.GONE);
            }
            updateStatusBadge(appPreferences, exportData);
        });

        viewModel.getIsFileErrorLD().observe(this, isFileError -> {
            textViewFileError.setVisibility(Boolean.TRUE.equals(isFileError) ? View.VISIBLE : View.GONE);
            updateStatusBadge(appPreferences, exportData);
        });

        viewModel.isSuccessfulUpdateLD().observe(this, isSuccessful -> {
            setTextViews(appPreferences);
            updateStatusBadge(appPreferences, exportData);
        });

        if (exportData.isUpdateProgress()) {
            logToConsole(getString(R.string.database_update));
        }

        buttonTest.setOnClickListener(v -> {
            Intent intent = HeadingsList.newIntent(DatabaseInfo.this);
            startActivity(intent);
            finish();
        });
    }

    private void setupAutoUpdateControls(AppPreferences appPreferences) {
        switchAutoUpdate.setChecked(appPreferences.isAutoUpdateEnabled());
        refreshAutoUpdateSummary(appPreferences);

        switchAutoUpdate.setOnCheckedChangeListener((buttonView, isChecked) -> {
            appPreferences.setAutoUpdateEnabled(isChecked);
            refreshAutoUpdateSummary(appPreferences);
            WorkScheduler.syncUpdateSchedule(DatabaseInfo.this, true);
        });

        layoutUpdateInterval.setOnClickListener(v -> {
            if (!appPreferences.isAutoUpdateEnabled()) {
                return;
            }
            showIntervalPickerDialog(appPreferences);
        });
    }

    private void showIntervalPickerDialog(AppPreferences appPreferences) {
        final int[] hourOptions = {12, 24, 48, 168};
        final String[] labels = {
                getString(R.string.update_interval_12h),
                getString(R.string.update_interval_24h),
                getString(R.string.update_interval_48h),
                getString(R.string.update_interval_7d)
        };
        int currentHours = appPreferences.getUpdateIntervalHours();
        int checkedIndex = 1;
        for (int i = 0; i < hourOptions.length; i++) {
            if (hourOptions[i] == currentHours) {
                checkedIndex = i;
                break;
            }
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.choose_interval_dialog_title)
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> {
                    appPreferences.setUpdateIntervalHours(hourOptions[which]);
                    refreshAutoUpdateSummary(appPreferences);
                    WorkScheduler.rescheduleUpdateWorker(DatabaseInfo.this);
                    dialog.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void refreshAutoUpdateSummary(AppPreferences appPreferences) {
        boolean enabled = appPreferences.isAutoUpdateEnabled();
        textViewAutoUpdateSummary.setText(enabled
                ? R.string.auto_update_enabled_summary
                : R.string.auto_update_disabled_summary);

        layoutUpdateInterval.setAlpha(enabled ? 1.0f : 0.5f);
        layoutUpdateInterval.setEnabled(enabled);

        if (!enabled) {
            textViewUpdateIntervalValue.setText(R.string.update_interval_disabled);
        } else {
            int hours = appPreferences.getUpdateIntervalHours();
            if (hours == 12) {
                textViewUpdateIntervalValue.setText(R.string.update_interval_12h);
            } else if (hours == 48) {
                textViewUpdateIntervalValue.setText(R.string.update_interval_48h);
            } else if (hours >= 168) {
                textViewUpdateIntervalValue.setText(R.string.update_interval_7d);
            } else {
                textViewUpdateIntervalValue.setText(R.string.update_interval_24h);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        checkExecutor.shutdownNow();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateBatteryOptimizationStatus();
        AppPreferences appPreferences = AppPreferences.getInstance(this);
        ExportData exportData = ExportData.getInstance(getApplication());
        setTextViews(appPreferences);
        updateStatusBadge(appPreferences, exportData);
        updateCheckButtonState(exportData.isUpdateProgress());
    }

    private void updateBatteryOptimizationStatus() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean isIgnoring = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        if (isIgnoring) {
            cardBatteryAllowed.setVisibility(View.VISIBLE);
            cardBatteryWarning.setVisibility(View.GONE);
        } else {
            cardBatteryAllowed.setVisibility(View.GONE);
            cardBatteryWarning.setVisibility(View.VISIBLE);
        }
    }

    private void updateCheckButtonState(boolean updateInProgress) {
        boolean busy = updateInProgress || isManualChecking;
        buttonCheckUpdates.setEnabled(!busy);
        buttonCheckUpdates.setText(updateInProgress
                ? R.string.updating_in_progress_short
                : R.string.check_updates_button);
    }

    private void checkForUpdatesManually(DatabaseInfoViewModel viewModel, AppPreferences appPreferences) {
        ExportData exportData = ExportData.getInstance(getApplication());
        if (exportData.isUpdateProgress() || isManualChecking) {
            return;
        }

        isManualChecking = true;
        updateCheckButtonState(false);
        logToConsole(getString(R.string.checking_updates));
        FileDownloader fileDownloader = FileDownloader.getInstance(this);

        checkExecutor.execute(() -> {
            viewModel.checkDatabaseRelevance();
            runOnUiThread(() -> {
                isManualChecking = false;
                setTextViews(appPreferences);
                updateStatusBadge(appPreferences, exportData);

                if (fileDownloader.getServerError()) {
                    logToConsole(getString(R.string.server_error));
                    updateCheckButtonState(exportData.isUpdateProgress());
                } else if (fileDownloader.getHtmlError()) {
                    logToConsole(getString(R.string.html_error));
                    updateCheckButtonState(exportData.isUpdateProgress());
                } else if (appPreferences.isDatabaseOutdated()) {
                    logToConsole(getString(R.string.update_found_starting));
                    if (!exportData.isUpdateProgress()) {
                        updateCheckButtonState(true);
                        viewModel.startExportDataService(DatabaseInfo.this, true);
                    }
                } else {
                    logToConsole(getString(R.string.update_not_needed));
                    updateCheckButtonState(exportData.isUpdateProgress());
                }
            });
        });
    }

    private void updateStatusBadge(AppPreferences appPreferences, ExportData exportData) {
        int textRes;
        int bgColorRes;
        int strokeColorRes;
        int textColorRes;

        if (exportData.isUpdateProgress()) {
            textRes = R.string.db_status_updating;
            bgColorRes = R.color.warning_amber_bg;
            strokeColorRes = R.color.light_sienna;
            textColorRes = R.color.warning_amber_text;
        } else if (!appPreferences.isCorrectSheetName() || appPreferences.isFileError()) {
            textRes = R.string.db_status_error;
            bgColorRes = R.color.error_red_bg;
            strokeColorRes = R.color.error_red_stroke;
            textColorRes = R.color.error_red_text;
        } else if ("server_error".equals(appPreferences.getLastCheckStatus())) {
            textRes = R.string.db_status_server_error;
            bgColorRes = R.color.app_header_bg;
            strokeColorRes = R.color.surface_stroke;
            textColorRes = R.color.offline_gray_text;
        } else if (appPreferences.isDatabaseOutdated()) {
            textRes = R.string.db_status_outdated;
            bgColorRes = R.color.error_red_bg;
            strokeColorRes = R.color.error_red_stroke;
            textColorRes = R.color.error_red_text;
        } else {
            textRes = R.string.db_status_actual;
            bgColorRes = R.color.success_green_bg;
            strokeColorRes = R.color.success_green_stroke;
            textColorRes = R.color.success_green_text;
        }

        textViewDbStatusBadge.setText(textRes);
        textViewDbStatusBadge.setTextColor(ContextCompat.getColor(this, textColorRes));
        viewDbStatusDot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, textColorRes)));

        int density = Math.round(getResources().getDisplayMetrics().density);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(10f * density);
        badgeBg.setColor(ContextCompat.getColor(this, bgColorRes));
        badgeBg.setStroke(density, ContextCompat.getColor(this, strokeColorRes));
        layoutDbStatusBadge.setBackground(badgeBg);
    }

    public void logToConsole(String message) {
        if (message == null || message.trim().isEmpty()) {
            return;
        }
        runOnUiThread(() -> {
            while (logMessages.size() >= MAX_LOG_LINES) {
                logMessages.removeFirst();
            }
            logMessages.add(message);
            Log.d("Точка17", "Получаем сообщение в лог: " + message);
            consoleTextView.setText(TextUtils.join("\n", logMessages));
            consoleScrollView.post(() -> consoleScrollView.fullScroll(View.FOCUS_DOWN));
        });
    }

    public static Intent newIntent(Context context) {
        return new Intent(context, DatabaseInfo.class);
    }

    private void showLogData(DatabaseInfoViewModel viewModel) {
        viewModel.getRowsPercentagesCount().observe(this, this::logToConsole);
        viewModel.getOldRows().observe(this, this::logToConsole);
        viewModel.getNewRows().observe(this, this::logToConsole);
        viewModel.getCountRows().observe(this, this::logToConsole);
    }

    private void setTextViews(AppPreferences appPreferences) {
        textViewOldGuid.setText(getString(R.string.old_guid, appPreferences.getCurrentGuid()));
        String newGuid = appPreferences.getNewGuid();
        textViewNewGuid.setText(getString(R.string.new_guid,
                "no_new_guid".equals(newGuid) ? "—" : newGuid));

        long currentRows = appPreferences.getRowsCurrentDB();
        String currentRowsStr;
        if (currentRows > 0) {
            currentRowsStr = String.valueOf(currentRows);
        } else if (liveDbRowCount != null && liveDbRowCount > 0) {
            currentRowsStr = String.valueOf(liveDbRowCount);
        } else {
            currentRowsStr = "—";
        }
        long oldRows = appPreferences.getRowsOldDB();
        String oldRowsStr = oldRows > 0 ? String.valueOf(oldRows) : "—";

        textViewNewRows.setText(getString(R.string.new_rows, currentRowsStr));
        textViewOldRows.setText(getString(R.string.old_rows, oldRowsStr));
        textViewDateOfUpdate.setText(getString(R.string.date_of_update, appPreferences.getGetDateOfUpdate()));

        String lastCheck = appPreferences.getLastCheckTime();
        textViewLastCheck.setText(getString(R.string.last_check_time,
                TextUtils.isEmpty(lastCheck) ? getString(R.string.last_check_never) : lastCheck));
    }
}
