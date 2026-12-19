package com.bayandin.medicamentstateregister;

import android.app.Application;
import android.content.Context;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.github.pjfanning.xlsx.StreamingReader;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;

import java.io.File;
import java.io.FileInputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class ExcelReader {

    private static ExcelReader instance;

    private static int rowHeadingIndex; // Номер строки с заголовками
    private Database database;

    private final static String COLUMN_HEADING_1 = "МНН";
    private final static String COLUMN_HEADING_2 = "Торговое наименование лекарственного препарата";
    private final static String COLUMN_HEADING_3 = "Лекарственная форма, дозировка, упаковка (полная)";
    private final static String COLUMN_HEADING_4 = "Владелец РУ/производитель/упаковщик/Выпускающий контроль";
    private final static String COLUMN_HEADING_5 = "Код АТХ";
    private final static String COLUMN_HEADING_6 = "Количество в потреб. упаковке";
    private final static String COLUMN_HEADING_7 = "Предельная цена руб. без НДС";
    private final static String COLUMN_HEADING_8 = "Цена указана для первич. упаковки";
    private final static String COLUMN_HEADING_9 = "№ РУ";
    private final static String COLUMN_HEADING_10 = "Дата регистрации цены(№ решения)";
    private final static String COLUMN_HEADING_11 = "Штрихкод (EAN13)";
    private final static String COLUMN_HEADING_12 = "Дата вступления в силу";

    private final MutableLiveData<String> rowsCountLD = new MutableLiveData<>();
    private final MutableLiveData<String> oldRowsLD = new MutableLiveData<>();
    private final MutableLiveData<String> newRowsLD = new MutableLiveData<>();
    private final MutableLiveData<String> countRowsLD = new MutableLiveData<>();

    private static final String CORRECT_SHEET_NAME = "Действующие";
    private static boolean isCorrectSheetName = false;

    private final Context context;

    private final String[] referenceHeadings = {
            COLUMN_HEADING_1,
            COLUMN_HEADING_2,
            COLUMN_HEADING_3,
            COLUMN_HEADING_4,
            COLUMN_HEADING_5,
            COLUMN_HEADING_6,
            COLUMN_HEADING_7,
            COLUMN_HEADING_8,
            COLUMN_HEADING_9,
            COLUMN_HEADING_10,
            COLUMN_HEADING_11,
            COLUMN_HEADING_12,
    };

    private ExcelReader(Context context) {
        this.context = context;
    }

    public static synchronized ExcelReader getInstance(Context context) {
        if (instance == null) {
            instance = new ExcelReader(context.getApplicationContext());
        }
        return instance;
    }

    // Проверка структуры таблицы Excel
    public boolean checkTableExcel(File excelFile) {
        if (excelFile == null || !excelFile.exists() || !excelFile.isFile()) {
            Log.e("ExcelReader", "Файл Excel отсутствует для проверки.");
            return false;
        }
        AppPreferences appPreferences = AppPreferences.getInstance(context);
        boolean firstHeading = false;
        String[] excelHeadings = new String[referenceHeadings.length];

        try (FileInputStream fis = new FileInputStream(excelFile);
             Workbook workbook = StreamingReader.builder()
                     .rowCacheSize(10)
                     .bufferSize(4096)
                     .open(fis)) {

            Sheet targetSheet;
            try {
                targetSheet = workbook.getSheet(CORRECT_SHEET_NAME);
                Log.d("SheetName2", "targetSheet = " + targetSheet);
            } catch (Exception e) {
                isCorrectSheetName = false;
                appPreferences.setCorrectSheetName(false);
                Log.d("Исключение1", "Ошибка поиска листа: " + e.getMessage());
                return false;
            }

            if (targetSheet == null) {
                Log.d("Исключение2", "Целевой лист не найден");
                isCorrectSheetName = false;
                appPreferences.setCorrectSheetName(false);
                return false;
            }

            isCorrectSheetName = true;
            appPreferences.setCorrectSheetName(true);

            for (Row row : targetSheet) {
                int i = 0;
                for (Cell cell : row) {
                    if (Objects.equals(cleanCellValue(cell), COLUMN_HEADING_1)) {
                        Log.d("Excel3", "Заголовок " + cleanCellValue(cell));
                        firstHeading = true;
                    }
                    if (firstHeading && i < excelHeadings.length) {
                        excelHeadings[i] = cleanCellValue(cell);
                        Log.d("Excel2", "Заголовок " + i + ": " + excelHeadings[i]);
                        i++;
                    }
                }
                if (firstHeading) {
                    rowHeadingIndex = row.getRowNum();
                    Log.d("Точка1", "Номер строки с заголовками: " + rowHeadingIndex);
                    break;
                }
            }
        } catch (Exception e) {
            Log.e("Точка2", "Ошибка чтения/проверки файла Excel: " + e.getMessage(), e);
            return false;
        }

        if (!firstHeading) {
            Log.e("Точка3", "Строка заголовков не найдена.");
            return false;
        }

        boolean tableCorrect = Arrays.equals(excelHeadings, referenceHeadings);
        Log.d("Точка3", "tableCorrect = " + tableCorrect);
        return tableCorrect;
    }

    // Экспорт данных из Excel в базу данных
    public boolean exportToDatabase(File excelFile) {
        if (excelFile == null || !excelFile.exists() || !excelFile.isFile()) {
            Log.e("ExcelReader", "Файл Excel отсутствует для экспорта.");
            return false;
        }
        AppPreferences appPreferences = AppPreferences.getInstance(this.context);
        List<MedicinalProduct> medicinalProductList = new ArrayList<>();
        Object[] arrayCell = new Object[referenceHeadings.length];

        try (FileInputStream fis = new FileInputStream(excelFile);
             Workbook workbook = StreamingReader.builder()
                     .rowCacheSize(10)
                     .bufferSize(4096)
                     .open(fis)) {

            Sheet targetSheet = workbook.getSheet(CORRECT_SHEET_NAME);
            Log.d("SheetName8", "targetSheet = " + targetSheet);

            if (targetSheet == null) {
                Log.d("SheetName10", "targetSheet == null");
                isCorrectSheetName = false;
                appPreferences.setCorrectSheetName(false);
                return false;
            }

            isCorrectSheetName = true;
            appPreferences.setCorrectSheetName(true);
            appPreferences.setFileError(false);

            database = Database.getInstance((Application) context.getApplicationContext());
            int rowCount = 0;

            for (Row row : targetSheet) {
                rowCount++;
                if (row.getRowNum() <= rowHeadingIndex) {
                    continue;
                }
                Arrays.fill(arrayCell, null);
                int i = 0;
                for (Cell cell : row) {
                    if (i >= arrayCell.length) {
                        break;
                    }
                    arrayCell[i] = getCellValue(cell);
                    i++;
                }

                MedicinalProduct medicinalProduct = new MedicinalProduct(
                        row.getRowNum(),
                        asString(arrayCell[0]),
                        asString(arrayCell[1]),
                        asString(arrayCell[2]),
                        asString(arrayCell[3]),
                        asString(arrayCell[4]),
                        parseCellValue(arrayCell[5]),
                        parseCellValue(arrayCell[6]),
                        parseCellValue(arrayCell[7]),
                        asString(arrayCell[8]),
                        asString(arrayCell[9]),
                        asString(arrayCell[10]),
                        formatDateCell(arrayCell[11])
                );
                medicinalProductList.add(medicinalProduct);

                if (rowCount == 237) {
                    rowsCountLD.postValue("Обработка строки №: " + medicinalProductList.size());
                    rowCount = 0;
                    Log.d("Точка8", "Размер массива " + medicinalProductList.size());
                }
            }

            if (medicinalProductList.isEmpty()) {
                Log.e("ExcelReader", "Список препаратов пуст после чтения Excel.");
                return false;
            }

            newRowsLD.postValue("Добавлено строк: " + medicinalProductList.size());
            appPreferences.setRowsCurrentDb(medicinalProductList.size());
            updateDatabase(medicinalProductList);
            return true;
        } catch (Exception e) {
            Log.e("Исключение2", "Ошибка экспорта Excel в базу данных: " + e.getMessage(), e);
            return false;
        }
    }

    public LiveData<String> getRowsPercentagesCount() {
        return rowsCountLD;
    }

    public LiveData<String> getOldRows() {
        return oldRowsLD;
    }

    public LiveData<String> getNewRows() {
        return newRowsLD;
    }

    public LiveData<String> getCountRows() {
        return countRowsLD;
    }

    private void updateDatabase(List<MedicinalProduct> products) {
        AppPreferences appPreferences = AppPreferences.getInstance(this.context);
        int rowsDeleted = database.medicamentsDao().replaceAll(products);
        Log.d("Точка9", "Table replaced in transaction. Rows deleted: " + rowsDeleted);
        oldRowsLD.postValue("Удалено строк: " + rowsDeleted);
        appPreferences.setRowsOldDb(rowsDeleted);
    }

    private static String asString(Object value) {
        if (value == null) {
            return null;
        }
        return String.valueOf(value);
    }

    private static String cleanCellValue(Cell cell) {
        if (cell == null) {
            return "";
        }
        switch (cell.getCellType()) {
            case STRING:
                return cleanString(cell.getStringCellValue());
            case NUMERIC:
                return String.valueOf(cell.getNumericCellValue());
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cleanString(cell.getCellFormula());
            default:
                return "";
        }
    }

    private static Object getCellValue(Cell cell) {
        if (cell == null) {
            return null;
        }
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue();
                }
                return cell.getNumericCellValue();
            case BOOLEAN:
                return cell.getBooleanCellValue();
            case FORMULA:
                return cell.getCellFormula();
            case BLANK:
            default:
                return null;
        }
    }

    private static String cleanString(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\n", "").replace("-", "").trim();
    }

    private static String formatDateCell(Object cellValue) {
        if (cellValue == null) {
            return null;
        }
        if (cellValue instanceof Date) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
            return sdf.format((Date) cellValue);
        }
        return String.valueOf(cellValue);
    }

    public Double parseCellValue(Object cellValue) {
        if (cellValue == null) {
            return null;
        }

        if (cellValue instanceof String) {
            String strValue = ((String) cellValue).replace("+", "").replace(",", ".").trim();
            if (strValue.isEmpty()) {
                return null;
            }
            try {
                return Double.parseDouble(strValue);
            } catch (NumberFormatException e) {
                return 0.0;
            }
        }

        if (cellValue instanceof Number) {
            return ((Number) cellValue).doubleValue();
        }

        return null;
    }
}
