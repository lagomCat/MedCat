package com.bayandin.medicamentstateregister;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;

import java.util.LinkedList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DatabaseInfo extends AppCompatActivity {

    private TextView textViewOldGuid;
    private TextView textViewNewGuid;
    private TextView textViewNewRows;
    private TextView textViewOldRows;
    private TextView textViewOtherInformation;
    private TextView textViewUpdateMessage;
    private LinearLayout cardBatteryAllowed;
    private Button buttonTest;
    private Button buttonSettings;
    private Button buttonCheckUpdates;
    private static boolean UPDATE_PROGRESS = true;

    private TextView consoleTextView;
    private TextView textViewDateOfUpdate;
    private TextView textViewFileError;
    private final LinkedList<String> logMessages = new LinkedList<>();
    private final ExecutorService checkExecutor = Executors.newSingleThreadExecutor();

    private void initView() {
        textViewOldGuid = findViewById(R.id.textViewOldGuid);
        textViewNewGuid = findViewById(R.id.textViewNewGuid);
        textViewDateOfUpdate = findViewById(R.id.textViewDateOfUpdate);
        buttonTest = findViewById(R.id.buttonTest);
        consoleTextView = findViewById(R.id.consoleTextView);
        textViewFileError = findViewById(R.id.textViewFileError);
        textViewNewRows = findViewById(R.id.textViewNewRows);
        textViewOldRows = findViewById(R.id.textViewOldRows);
        textViewOtherInformation = findViewById(R.id.textViewOtherInformation);
        textViewUpdateMessage = findViewById(R.id.textViewUpdateMessage);
        cardBatteryAllowed = findViewById(R.id.cardBatteryAllowed);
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
        DatabaseInfoViewModel viewModel = new ViewModelProvider(this).get(DatabaseInfoViewModel.class);
        initView();

        buttonSettings.setOnClickListener(view -> {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.fromParts("package", getPackageName(), null));
            startActivity(intent);
        });

        buttonCheckUpdates.setOnClickListener(v -> checkForUpdatesManually(viewModel, appPreferences));

        updateBatteryOptimizationStatus();
        setTextViews(appPreferences);
        showLogData(viewModel);

        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Intent intent = HeadingsList.newIntent(DatabaseInfo.this);
                startActivity(intent);
                finish();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, callback);

        consoleTextView.setText(TextUtils.join("\n", logMessages));

        viewModel.getIsUpdateInProgressLD().observe(this, updateProgress -> {
            UPDATE_PROGRESS = updateProgress;
            setTextViews(appPreferences);
            if (!updateProgress) {
                logToConsole("Обновление завершено.");
            }
        });

        viewModel.getIsCorrectSheetNameLD().observe(this, isCorrectSheetName -> {
            if (!isCorrectSheetName) {
                textViewOtherInformation.setVisibility(View.VISIBLE);
                textViewOtherInformation.setText(R.string.incorrect_sheet);
                consoleTextView.setVisibility(View.GONE);
            } else {
                textViewOtherInformation.setVisibility(View.GONE);
                consoleTextView.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getIsFileErrorLD().observe(this, isFileErrorLD -> {
            if (isFileErrorLD) {
                textViewFileError.setVisibility(View.VISIBLE);
                consoleTextView.setVisibility(View.GONE);
            } else {
                textViewFileError.setVisibility(View.GONE);
                consoleTextView.setVisibility(View.VISIBLE);
            }
        });

        viewModel.isSuccessfulUpdateLD().observe(this, isSuccessfulUpdateLD -> {
        });

        if (!UPDATE_PROGRESS && appPreferences.isDatabaseOutdated()) {
            viewModel.startExportDataService(DatabaseInfo.this);
            logToConsole("Загрузка файла обновления...");
        }

        if (appPreferences.isAutoUpdate()) {
            Intent intent = HeadingsList.newIntent(DatabaseInfo.this);
            startActivity(intent);
        }

        buttonTest.setOnClickListener(v -> {
            Intent intent = HeadingsList.newIntent(DatabaseInfo.this);
            startActivity(intent);
            finish();
        });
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
    }

    private void updateBatteryOptimizationStatus() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean isIgnoring = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        if (isIgnoring) {
            cardBatteryAllowed.setVisibility(View.VISIBLE);
            textViewUpdateMessage.setVisibility(View.GONE);
            buttonSettings.setVisibility(View.GONE);
        } else {
            cardBatteryAllowed.setVisibility(View.GONE);
            textViewUpdateMessage.setVisibility(View.VISIBLE);
            buttonSettings.setVisibility(View.VISIBLE);
        }
    }

    private void checkForUpdatesManually(DatabaseInfoViewModel viewModel, AppPreferences appPreferences) {
        buttonCheckUpdates.setEnabled(false);
        logToConsole(getString(R.string.checking_updates));
        FileDownloader fileDownloader = FileDownloader.getInstance(this);
        ExportData exportData = ExportData.getInstance(getApplication());

        checkExecutor.execute(() -> {
            viewModel.checkDatabaseRelevance();
            runOnUiThread(() -> {
                buttonCheckUpdates.setEnabled(true);
                setTextViews(appPreferences);
                if (fileDownloader.getServerError()) {
                    logToConsole(getString(R.string.server_error));
                } else if (fileDownloader.getHtmlError()) {
                    logToConsole(getString(R.string.html_error));
                } else if (appPreferences.isDatabaseOutdated()) {
                    logToConsole(getString(R.string.update_found_starting));
                    if (!exportData.isUpdateProgress()) {
                        viewModel.startExportDataService(DatabaseInfo.this);
                    }
                } else {
                    logToConsole(getString(R.string.update_not_needed));
                }
            });
        });
    }

    public void logToConsole(String message) {
        runOnUiThread(() -> {
            if (!logMessages.isEmpty()) {
                logMessages.removeFirst();
            }
            logMessages.add(message);
            Log.d("Точка17", "Получаем сообщение в лог: " + message);
            consoleTextView.setText(TextUtils.join("\n", logMessages));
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
        textViewNewGuid.setText(getString(R.string.new_guid, appPreferences.getNewGuid()));
        textViewNewRows.setText(getString(R.string.new_rows, appPreferences.getRowsCurrentDB()));
        textViewOldRows.setText(getString(R.string.old_rows, appPreferences.getRowsOldDB()));
        textViewDateOfUpdate.setText(getString(R.string.date_of_update, appPreferences.getGetDateOfUpdate()));
    }
}
