package com.bayandin.medicamentstateregister;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HeadingsList extends AppCompatActivity {

    private static final String SQL_ID1 = "internationalName",       COLUMN_HEADING1 = "Международное наименование";
    private static final String SQL_ID2 = "tradeName",               COLUMN_HEADING2 = "Торговое наименование";
    private static final String SQL_ID3 = "dosageForm",              COLUMN_HEADING3 = "Форма, дозировка, упаковка";
    private static final String SQL_ID4 = "owner",                   COLUMN_HEADING4 = "Владелец РУ/производитель/упаковщик/Выпускающий контроль";
    private static final String SQL_ID5 = "chemicalClassification",  COLUMN_HEADING5 = "Код АТХ";
    private static final String SQL_ID6 = "quantityInPackaging",     COLUMN_HEADING6 = "Количество в потреб. упаковке";
    private static final String SQL_ID7 = "maximumPrice",            COLUMN_HEADING7 = "Предельная цена руб. без НДС";
    private static final String SQL_ID8 = "pricePrimaryPackaging",   COLUMN_HEADING8 = "Цена указана для первич. упаковки";
    private static final String SQL_ID9 = "ruNumber",                COLUMN_HEADING9 = "№ РУ";
    private static final String SQL_ID10 = "priceRegistrationDate",  COLUMN_HEADING10 = "Дата регистрации цены (№ решения)";
    private static final String SQL_ID11 = "barcode",                COLUMN_HEADING11 = "Штрихкод (EAN13)";
    private static final String SQL_ID12 = "effectiveDate",          COLUMN_HEADING12 = "Дата вступления в силу";

    private HeadingsListAdapter headingsListAdapter;
    private RecyclerView recycleViewHeadings;
    private TextView textViewHeadingList;
    private EditText editTextInputSearch;
    private ImageButton buttonClearSearch;
    private ImageButton myButtonBack;
    private TextView textViewSearchModeLabel;
    private TextView textViewActiveField;
    private TextView textViewNumberOfFound;
    private TextView textViewHeadingSearch2;
    private TextView textViewNetworkStatus;
    private View statusContainer;
    private View viewStatusDot;

    private final ArrayList<ColumnHeadingItem> columnHeadingItems = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService relevanceExecutor = Executors.newSingleThreadExecutor();
    private SearchResultAdapter searchResultAdapter;
    private Runnable searchRunnable;
    private static final long SEARCH_DELAY = 500; // Задержка для поискового запроса в мс

    private DatabaseInfoViewModel viewModelInfoDB;
    private HeadingsListViewModel viewModelHeadings;

    private boolean isSearchMode = false;
    private ColumnHeadingItem currentSearchColumn;
    private OnBackPressedCallback backPressedCallback;
    private boolean isProgrammaticTextChange = false;

    private final String[] sqlIds = {
        SQL_ID1,
        SQL_ID2,
        SQL_ID3,
        SQL_ID4,
        SQL_ID5,
        SQL_ID6,
        SQL_ID7,
        SQL_ID8,
        SQL_ID9,
        SQL_ID10,
        SQL_ID11,
        SQL_ID12,
    };

    private final String[] textHeadings = {
        COLUMN_HEADING1,
        COLUMN_HEADING2,
        COLUMN_HEADING3,
        COLUMN_HEADING4,
        COLUMN_HEADING5,
        COLUMN_HEADING6,
        COLUMN_HEADING7,
        COLUMN_HEADING8,
        COLUMN_HEADING9,
        COLUMN_HEADING10,
        COLUMN_HEADING11,
        COLUMN_HEADING12,
    };

    private void initView() {
        recycleViewHeadings = findViewById(R.id.recycleViewHeadings);
        textViewHeadingList = findViewById(R.id.textViewHeadingList);
        editTextInputSearch = findViewById(R.id.editTextInputSearch);
        buttonClearSearch = findViewById(R.id.buttonClearSearch);
        myButtonBack = findViewById(R.id.myButtonBack);
        textViewSearchModeLabel = findViewById(R.id.textViewSearchModeLabel);
        textViewActiveField = findViewById(R.id.textViewActiveField);
        textViewNumberOfFound = findViewById(R.id.textViewNumberOfFound);
        textViewHeadingSearch2 = findViewById(R.id.textViewHeadingSearch2);
        textViewNetworkStatus = findViewById(R.id.textViewNetworkStatus);
        statusContainer = findViewById(R.id.statusContainer);
        viewStatusDot = findViewById(R.id.viewStatusDot);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_headings_list);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        viewModelInfoDB = new ViewModelProvider(this).get(DatabaseInfoViewModel.class);
        viewModelHeadings = new ViewModelProvider(this).get(HeadingsListViewModel.class);
        initView();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        1);
            }
        }

        searchResultAdapter = new SearchResultAdapter();
        headingsListAdapter = new HeadingsListAdapter();

        addTextToHeadings();
        currentSearchColumn = getDefaultSearchColumn();

        setupBackNavigation();
        setupSearchListeners();

        setTextView(viewModelInfoDB);

        viewModelHeadings.getIsCorrectSheetNameLD().observe(this, isCorrectSheetNameLD -> {
            if (!isCorrectSheetNameLD) {
                updateStatusBar(R.string.file_error, R.color.error_red_bg, R.color.error_red_stroke, R.color.error_red_text);
            }
        });

        viewModelInfoDB.getIsUpdateInProgressLD().observe(this, isUpdateInProgressLD -> {
            if (Boolean.TRUE.equals(isUpdateInProgressLD)) {
                updateStatusBar(R.string.update_in_progress, R.color.warning_amber_bg, R.color.light_sienna, R.color.warning_amber_text);
            } else {
                refreshStatusBarFromState();
            }
        });

        viewModelInfoDB.isSuccessfulUpdateLD().observe(this, isSuccessfulUpdateLD -> {
            if (Boolean.TRUE.equals(isSuccessfulUpdateLD)) {
                updateStatusBar(R.string.good_database, R.color.app_header_bg, R.color.success_green_text, R.color.success_green_text);
            } else {
                refreshStatusBarFromState();
            }
        });

        viewModelHeadings.getSearchResultItemsLD().observe(this, searchResultItemsLD -> {
            if (isSearchMode) {
                searchResultAdapter.setSearchResults(searchResultItemsLD);
                recycleViewHeadings.setAdapter(searchResultAdapter);
                int countSearch = searchResultItemsLD.size();
                textViewNumberOfFound.setText(getString(R.string.found_count, countSearch));
                textViewNumberOfFound.setVisibility(View.VISIBLE);
            }
        });

        headingsListAdapter.setOnHeadingsClickListener(columnHeadingItem -> {
            switchToSearchField(columnHeadingItem, true);
        });

        searchResultAdapter.setOnSearchResultClickListener(searchResultItem -> {
            int id = searchResultItem.getIdMedicinalProduct();
            Intent intent = InformationPanelActivity.newIntent(HeadingsList.this, id);
            startActivity(intent);
        });

        statusContainer.setOnClickListener(v -> {
            Intent intent = DatabaseInfo.newIntent(HeadingsList.this);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            finish();
        });

        showHeadings();
    }

    private ColumnHeadingItem getDefaultSearchColumn() {
        return new ColumnHeadingItem(COLUMN_HEADING2, SQL_ID2);
    }

    private void setupBackNavigation() {
        backPressedCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                showHeadings();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backPressedCallback);

        myButtonBack.setOnClickListener(v -> showHeadings());
    }

    private void setupSearchListeners() {
        buttonClearSearch.setOnClickListener(v -> {
            clearSearchInput();
            if (isSearchMode) {
                searchResultAdapter.setSearchResults(new ArrayList<>());
                textViewNumberOfFound.setText(getString(R.string.found_count, 0));
            }
        });

        editTextInputSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (isProgrammaticTextChange) {
                    return;
                }

                String text = s != null ? s.toString() : "";
                buttonClearSearch.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);

                if (searchRunnable != null) {
                    handler.removeCallbacks(searchRunnable);
                }

                if (!text.trim().isEmpty() && !isSearchMode) {
                    activateSearchMode(false);
                }

                searchRunnable = () -> {
                    String raw = editTextInputSearch.getText().toString();
                    String trimmed = raw.trim();
                    if (!trimmed.isEmpty()) {
                        String cleaned = raw.replaceAll("^\\s+", "").replaceAll("\\s{2,}", " ");
                        String sqlId = currentSearchColumn != null ? currentSearchColumn.getSqlId() : SQL_ID2;
                        viewModelHeadings.showResultsList(cleaned, sqlId);
                    } else if (isSearchMode) {
                        searchResultAdapter.setSearchResults(new ArrayList<>());
                        textViewNumberOfFound.setText(getString(R.string.found_count, 0));
                    }
                };
                handler.postDelayed(searchRunnable, SEARCH_DELAY);
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });
    }

    private void clearSearchInput() {
        isProgrammaticTextChange = true;
        editTextInputSearch.setText("");
        isProgrammaticTextChange = false;
        buttonClearSearch.setVisibility(View.GONE);
    }

    private void switchToSearchField(ColumnHeadingItem columnHeadingItem, boolean focusInput) {
        currentSearchColumn = columnHeadingItem;
        clearSearchInput();
        activateSearchMode(focusInput);
    }

    private void activateSearchMode(boolean requestInputFocus) {
        isSearchMode = true;
        backPressedCallback.setEnabled(true);

        myButtonBack.setVisibility(View.VISIBLE);
        textViewSearchModeLabel.setText(R.string.search_label_active);
        textViewActiveField.setText(currentSearchColumn != null ? currentSearchColumn.getTextHeading() : COLUMN_HEADING2);

        updateSearchHint();

        textViewHeadingList.setVisibility(View.GONE);
        textViewNumberOfFound.setVisibility(View.VISIBLE);
        textViewNumberOfFound.setText(getString(R.string.found_count, 0));

        searchResultAdapter.setSearchResults(new ArrayList<>());
        recycleViewHeadings.setAdapter(searchResultAdapter);

        if (requestInputFocus) {
            editTextInputSearch.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(editTextInputSearch, InputMethodManager.SHOW_IMPLICIT);
            }
        }
    }

    private void showHeadings() {
        isSearchMode = false;
        backPressedCallback.setEnabled(false);
        currentSearchColumn = getDefaultSearchColumn();

        hideKeyboard();
        clearSearchInput();

        myButtonBack.setVisibility(View.GONE);
        textViewSearchModeLabel.setText(R.string.search_label_quick);
        textViewActiveField.setText(currentSearchColumn != null ? currentSearchColumn.getTextHeading() : COLUMN_HEADING2);
        updateSearchHint();

        textViewHeadingList.setVisibility(View.VISIBLE);
        textViewNumberOfFound.setVisibility(View.GONE);

        headingsListAdapter.setHeadingTables(columnHeadingItems);
        recycleViewHeadings.setAdapter(headingsListAdapter);
        recycleViewHeadings.setLayoutManager(new LinearLayoutManager(this));
    }

    private void updateSearchHint() {
        if (currentSearchColumn != null &&
                (Objects.equals(currentSearchColumn.getSqlId(), SQL_ID1) ||
                 Objects.equals(currentSearchColumn.getSqlId(), SQL_ID2))) {
            editTextInputSearch.setHint(R.string.search_hint_name_owner);
        } else {
            editTextInputSearch.setHint(R.string.search_hint_default);
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        View view = getCurrentFocus();
        if (imm != null && view != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    public static Intent newIntent(Context context) {
        return new Intent(context, HeadingsList.class);
    }

    private void addTextToHeadings() {
        columnHeadingItems.clear();
        for (int i = 0; i < sqlIds.length; i++) {
            if (SQL_ID2.equals(sqlIds[i])) {
                continue;
            }
            ColumnHeadingItem columnHeadingItem = new ColumnHeadingItem(textHeadings[i], sqlIds[i]);
            columnHeadingItems.add(columnHeadingItem);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("isSearchMode", isSearchMode);
        if (currentSearchColumn != null) {
            outState.putString("currentSqlId", currentSearchColumn.getSqlId());
            outState.putString("currentHeadingText", currentSearchColumn.getTextHeading());
        }
        outState.putString("currentQuery", editTextInputSearch.getText().toString());
    }

    @Override
    protected void onRestoreInstanceState(@NonNull Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        boolean restoredSearchMode = savedInstanceState.getBoolean("isSearchMode", false);
        String sqlId = savedInstanceState.getString("currentSqlId", SQL_ID2);
        String headingText = savedInstanceState.getString("currentHeadingText", COLUMN_HEADING2);
        currentSearchColumn = new ColumnHeadingItem(headingText, sqlId);

        String savedQuery = savedInstanceState.getString("currentQuery", "");
        if (restoredSearchMode || !savedQuery.isEmpty()) {
            activateSearchMode(false);
            if (!savedQuery.isEmpty()) {
                isProgrammaticTextChange = true;
                editTextInputSearch.setText(savedQuery);
                editTextInputSearch.setSelection(savedQuery.length());
                isProgrammaticTextChange = false;
                buttonClearSearch.setVisibility(View.VISIBLE);
                viewModelHeadings.showResultsList(savedQuery.trim(), sqlId);
            }
        } else {
            showHeadings();
        }
    }

    private void setTextView(DatabaseInfoViewModel viewModel) {
        ExportData exportData = ExportData.getInstance(getApplication());
        if (exportData.isUpdateProgress()) {
            refreshStatusBarFromState();
            return;
        }
        AppPreferences appPreferences = AppPreferences.getInstance(this);
        if (!appPreferences.isAutoUpdateEnabled()) {
            refreshStatusBarFromState();
            return;
        }
        relevanceExecutor.execute(() -> {
            viewModel.checkDatabaseRelevance();
            handler.post(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                refreshStatusBarFromState();
                if (appPreferences.isDatabaseOutdated() && !exportData.isUpdateProgress() && appPreferences.isAutoUpdateEnabled()) {
                    viewModel.setSuccessfulUpdateDB(false);
                    viewModel.startExportDataService(HeadingsList.this, true);
                }
            });
        });
    }

    private void refreshStatusBarFromState() {
        ExportData exportData = ExportData.getInstance(getApplication());
        FileDownloader fileDownloader = FileDownloader.getInstance(this);
        AppPreferences appPreferences = AppPreferences.getInstance(this);

        if (exportData.isUpdateProgress() && appPreferences.isCorrectSheetName()) {
            updateStatusBar(R.string.update_in_progress, R.color.warning_amber_bg, R.color.light_sienna, R.color.warning_amber_text);
        } else if (appPreferences.isDatabaseOutdated() && (!appPreferences.isCorrectSheetName() || appPreferences.isFileError())) {
            updateStatusBar(R.string.file_error, R.color.error_red_bg, R.color.error_red_stroke, R.color.error_red_text);
        } else if (fileDownloader.getServerError()) {
            updateStatusBar(R.string.server_error, R.color.app_header_bg, R.color.offline_gray_text, R.color.text_secondary);
        } else if (fileDownloader.getHtmlError()) {
            updateStatusBar(R.string.html_error, R.color.error_red_bg, R.color.error_red_stroke, R.color.error_red_text);
        } else if (appPreferences.isDatabaseOutdated()) {
            updateStatusBar(R.string.database_out_date, R.color.error_red_bg, R.color.error_red_stroke, R.color.error_red_text);
        } else {
            updateStatusBar(R.string.good_database, R.color.app_header_bg, R.color.success_green_text, R.color.success_green_text);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        relevanceExecutor.shutdownNow();
    }

    private void updateStatusBar(int textResId, int bgColorResId, int dotColorResId, int textColorResId) {
        textViewNetworkStatus.setText(textResId);
        textViewNetworkStatus.setTextColor(ContextCompat.getColor(this, textColorResId));
        statusContainer.setBackgroundColor(ContextCompat.getColor(this, bgColorResId));
        viewStatusDot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, dotColorResId)));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("Permissions", "Уведомления разрешены");
            } else {
                Log.d("Permissions", "Уведомления запрещены");
            }
        }
    }
}
