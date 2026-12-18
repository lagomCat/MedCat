package com.bayandin.medicamentstateregister;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.sqlite.db.SimpleSQLiteQuery;
import androidx.sqlite.db.SupportSQLiteQuery;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HeadingsListViewModel extends AndroidViewModel {

    private static final String SQL_ID1 = "internationalName";
    private static final String SQL_ID2 = "tradeName";
    private static final String SQL_ID3 = "dosageForm";
    private static final String SQL_ID4 = "owner";
    private static final String SQL_ID5 = "chemicalClassification";
    private static final String SQL_ID6 = "quantityInPackaging";
    private static final String SQL_ID7 = "maximumPrice";
    private static final String SQL_ID8 = "pricePrimaryPackaging";
    private static final String SQL_ID9 = "ruNumber";
    private static final String SQL_ID10 = "priceRegistrationDate";
    private static final String SQL_ID11 = "barcode";
    private static final String SQL_ID12 = "effectiveDate";

    private final Database database = Database.getInstance(getApplication());
    private final AppPreferences appPreferences = AppPreferences.getInstance(getApplication());
    private final MutableLiveData<ArrayList<SearchResultItem>> searchResultItemsLD = new MutableLiveData<>();

    public HeadingsListViewModel(@NonNull Application application) {
        super(application);
    }

    public void showResultsList(String input, String sqlId) {
        Thread thread = new Thread(() -> {
            String[] twoPartsSearch = input.split(" ");
            List<MedicinalProduct> products;
            if (twoPartsSearch.length < 2) {
                products = searchMedicinalProducts(twoPartsSearch[0], sqlId);
            } else {
                products = searchMedicinalProducts(twoPartsSearch[0], twoPartsSearch[1], sqlId);
            }

            ArrayList<SearchResultItem> items = new ArrayList<>(products.size());
            for (MedicinalProduct product : products) {
                items.add(buildSearchResultItem(product, sqlId));
            }
            searchResultItemsLD.postValue(items);
        });
        thread.start();
    }

    private SearchResultItem buildSearchResultItem(MedicinalProduct product, String sqlId) {
        String title;
        String subtitle;

        switch (sqlId) {
            case SQL_ID1:
            case SQL_ID6:
                title = nonEmpty(product.getInternationalName());
                subtitle = nonEmpty(product.getOwner());
                break;
            case SQL_ID2:
                title = nonEmpty(product.getTradeName());
                subtitle = nonEmpty(product.getOwner());
                break;
            case SQL_ID3:
                title = nonEmpty(product.getDosageForm());
                subtitle = nonEmpty(product.getInternationalName());
                break;
            case SQL_ID4:
                title = nonEmpty(product.getOwner());
                subtitle = nonEmpty(product.getInternationalName());
                break;
            case SQL_ID5:
                title = nonEmpty(product.getChemicalClassification());
                subtitle = nonEmpty(product.getOwner());
                break;
            case SQL_ID7:
                title = formatPrice(product.getMaximumPrice());
                subtitle = nonEmpty(product.getInternationalName());
                break;
            case SQL_ID8:
                title = formatPrice(product.getPricePrimaryPackaging());
                subtitle = nonEmpty(product.getOwner());
                break;
            case SQL_ID9:
                title = nonEmpty(product.getRuNumber());
                subtitle = nonEmpty(product.getInternationalName());
                break;
            case SQL_ID10:
                title = nonEmpty(product.getPriceRegistrationDate());
                subtitle = nonEmpty(product.getInternationalName());
                break;
            case SQL_ID11:
                title = nonEmpty(product.getBarcode());
                subtitle = nonEmpty(product.getInternationalName());
                break;
            case SQL_ID12:
                title = nonEmpty(product.getEffectiveDate());
                subtitle = nonEmpty(product.getInternationalName());
                break;
            default:
                title = nonEmpty(product.getTradeName());
                subtitle = nonEmpty(product.getOwner());
                break;
        }

        return new SearchResultItem(
                product.getId() != null ? product.getId() : 0,
                title,
                subtitle,
                formatPrice(product.getMaximumPrice()),
                formatPackaging(product.getQuantityInPackaging()),
                "Штрихкод: " + nonEmpty(product.getBarcode())
        );
    }

    private String nonEmpty(String value) {
        return (value != null && !value.trim().isEmpty()) ? value.trim() : "N/A";
    }

    private String formatPrice(Double value) {
        if (value == null) {
            return "N/A";
        }
        return String.format(Locale.getDefault(), "%.2f руб.", value);
    }

    private String formatPackaging(Double quantity) {
        if (quantity == null) {
            return "Упаковка: N/A";
        }
        if (quantity == Math.rint(quantity)) {
            return String.format(Locale.getDefault(), "Упаковка: %.0f шт.", quantity);
        }
        return String.format(Locale.getDefault(), "Упаковка: %.2f шт.", quantity);
    }

    private List<MedicinalProduct> searchMedicinalProducts(String input1, String columnName1) {
        if (columnName1 == null || columnName1.isEmpty()) {
            throw new IllegalArgumentException("Column name cannot be null or empty");
        }
        String sql = "SELECT * FROM medicamentsRegister WHERE " + columnName1 + " LIKE ? LIMIT 100";
        SupportSQLiteQuery query = new SimpleSQLiteQuery(sql, new Object[]{"%" + input1 + "%"});
        return database.medicamentsDao().searchByColumn(query);
    }

    private List<MedicinalProduct> searchMedicinalProducts(String input1, String input2, String columnName1) {
        if (columnName1 == null || columnName1.isEmpty()) {
            throw new IllegalArgumentException("Column names cannot be null or empty");
        }
        String sql = "SELECT * FROM medicamentsRegister WHERE "
                + columnName1 + " LIKE ? AND "
                + "owner" + " LIKE ? LIMIT 100";
        SupportSQLiteQuery query = new SimpleSQLiteQuery(sql, new Object[]{"%" + input1 + "%", "%" + input2 + "%"});
        return database.medicamentsDao().searchByColumn(query);
    }

    public MutableLiveData<ArrayList<SearchResultItem>> getSearchResultItemsLD() {
        return searchResultItemsLD;
    }

    public LiveData<Boolean> getIsCorrectSheetNameLD() {
        return appPreferences.getIsCorrectSheetNameLD();
    }
}
