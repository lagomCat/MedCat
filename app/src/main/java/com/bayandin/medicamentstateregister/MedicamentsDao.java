package com.bayandin.medicamentstateregister;

/*
Интерфейс, позволяющий работать с базой данных через SQL запросы.
 */

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.RawQuery;
import androidx.room.Transaction;
import androidx.sqlite.db.SupportSQLiteQuery;

import java.util.List;

@Dao
public interface MedicamentsDao {
    // Метод для выполнения динамического запроса
    @RawQuery
    List<MedicinalProduct> searchByColumn(SupportSQLiteQuery query);

    @Query("SELECT * FROM medicamentsRegister WHERE id = :id")
    MedicinalProduct getMedicinalProductById(int id);

    @Query("SELECT COUNT(*) FROM medicamentsRegister")
    int getCount();

    // Метод для удаления всех данных
    @Query("DELETE FROM medicamentsRegister")
    int clearTable();

    // Метод для вставки всех данных
    @Insert
    void insertAll(List<MedicinalProduct> products);

    // Атомарная замена содержимого таблицы в одной транзакции
    @Transaction
    default int replaceAll(List<MedicinalProduct> products) {
        int rowsDeleted = clearTable();
        insertAll(products);
        return rowsDeleted;
    }
}
