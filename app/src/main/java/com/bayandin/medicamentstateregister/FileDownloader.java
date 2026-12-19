package com.bayandin.medicamentstateregister;

import android.content.Context;
import android.util.Log;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class FileDownloader {

    private static FileDownloader instance;

    private static final String TAG = "FileDownloader";
    private static final String MAIN_URL = "https://grls.minzdrav.gov.ru/pricelims.aspx";
    private static final String FIRST_PART_URL = "https://grls.minzdrav.gov.ru/GetLimPrice.ashx?FileGUID=";
    private static final DateTimeFormatter CHECK_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final int HTTP_CONNECT_TIMEOUT_MS = 15_000;
    private static final int HTTP_READ_TIMEOUT_MS = 60_000;

    private volatile boolean serverError = false;
    private volatile boolean htmlError = false;
    private volatile String newFileGUID;
    private final Context context;

    private FileDownloader(Context context) {
        this.context = context.getApplicationContext();
    }

    public static synchronized FileDownloader getInstance(Context context) {
        if (instance == null) {
            instance = new FileDownloader(context.getApplicationContext());
        }
        return instance;
    }

    public boolean getServerError() {
        return serverError;
    }

    public boolean getHtmlError() {
        return htmlError;
    }

    // Запуск проверки нового GUID (вызывать в фоновом потоке)
    public boolean checkDatabaseRelevance() {
        AppPreferences appPreferences = AppPreferences.getInstance(context);
        String newFileGuid = scanWeb();
        appPreferences.setLastCheckTime(LocalDateTime.now().format(CHECK_TIME_FORMATTER));

        if (newFileGuid != null && !newFileGuid.isEmpty()) {
            handleFileCheckResult(newFileGuid);
            appPreferences.setLastCheckStatus(
                    appPreferences.isDatabaseOutdated() ? "outdated" : "actual"
            );
            return true;
        }

        appPreferences.setLastCheckStatus(serverError ? "server_error" : "html_error");
        return false;
    }

    public String scanWeb() {
        String extractedGuid = null;
        try {
            Document doc = Jsoup.connect(MAIN_URL)
                    .userAgent("Mozilla/5.0")
                    .timeout(HTTP_CONNECT_TIMEOUT_MS)
                    .get();
            Element button = doc.selectFirst("button.btn_flat");
            if (button != null) {
                serverError = false;
                String onclick = button.attr("onclick");
                String parsed = extractGUID(onclick);
                if (!parsed.isEmpty()) {
                    htmlError = false;
                    newFileGUID = parsed;
                    extractedGuid = parsed;
                } else {
                    htmlError = true;
                    Log.e(TAG, "FileGUID не найден в атрибуте onclick.");
                }
            } else {
                serverError = false;
                htmlError = true;
                Log.e(TAG, "Кнопка скачивания не найдена на странице.");
            }
        } catch (IOException e) {
            Log.e(TAG, "Ошибка загрузки страницы: " + e.getMessage());
            serverError = true;
            htmlError = false;
        }
        return extractedGuid;
    }

    public void handleFileCheckResult(String newFileGUID) {
        if (newFileGUID != null && !newFileGUID.isEmpty()) {
            AppPreferences appPreferences = AppPreferences.getInstance(context);
            appPreferences.setNewGuid(newFileGUID);
            String currentFileGUID = appPreferences.getCurrentGuid();
            if (!newFileGUID.equals(currentFileGUID)) {
                Log.d("Точка38", "Ссылка изменилась, нужно обновить базу данных.");
                appPreferences.setDatabaseOutdated(true);
            } else {
                appPreferences.setDatabaseOutdated(false);
                Log.d("Точка39", "Ссылка не изменилась, база актуальна.");
            }
        }
    }

    private String extractGUID(String onclick) {
        if (onclick == null) {
            return "";
        }
        String[] parts = onclick.split("FileGUID=");
        return parts.length > 1 ? parts[1].split("&")[0].trim() : "";
    }

    public boolean downloadZipFile(Context context) {
        AppPreferences appPreferences = AppPreferences.getInstance(context);
        String guid = (newFileGUID != null && !newFileGUID.isEmpty()) ? newFileGUID : appPreferences.getNewGuid();
        if (guid == null || guid.isEmpty() || "no_new_guid".equals(guid)) {
            Log.e(TAG, "Некорректный GUID для загрузки: " + guid);
            return false;
        }

        File medCatDir = MedCatDirectory.getMedCatDir(context);
        String fileUrl = FIRST_PART_URL + guid;
        Log.d("ТОЧКА17", fileUrl);
        logMedCatDataFolderContents(context);

        File zipFile = new File(medCatDir, "downloaded_file.zip");
        if (zipFile.exists() && !zipFile.delete()) {
            Log.w(TAG, "Не удалось удалить старый downloaded_file.zip перед загрузкой");
        }

        HttpURLConnection connection = null;
        try {
            URL url = new URL(fileUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(HTTP_CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(HTTP_READ_TIMEOUT_MS);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.connect();

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.d("Точка41", "Ошибка: сервер вернул " + responseCode);
                return false;
            }

            try (InputStream inputStream = connection.getInputStream();
                 FileOutputStream outputStream = new FileOutputStream(zipFile)) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
            }

            if (zipFile.exists() && zipFile.length() > 0) {
                Log.d("Точка42", "Файл успешно загружен в " + zipFile.getAbsolutePath());
                logMedCatDataFolderContents(context);
                return true;
            } else {
                Log.d("Точка43", "Файл не был загружен или пустой");
                if (zipFile.exists()) {
                    zipFile.delete();
                }
                return false;
            }
        } catch (Exception e) {
            Log.e("Точка44", "Ошибка при загрузке файла: " + e.getMessage(), e);
            if (zipFile.exists()) {
                zipFile.delete();
            }
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    public void logMedCatDataFolderContents(Context context) {
        File medCatDir = MedCatDirectory.getMedCatDir(context);
        if (medCatDir.exists() && medCatDir.isDirectory()) {
            File[] files = medCatDir.listFiles();
            if (files != null && files.length > 0) {
                Log.d("Точка46", "Содержимое папки MedCatData:");
                for (File file : files) {
                    Log.d("Точка47", "Файл: " + file.getName());
                }
            } else {
                Log.d("Точка48", "Папка MedCatData пуста.");
            }
        } else {
            Log.d("Точка49", "Папка MedCatData не существует.");
        }
    }

    public boolean unzipAndDeleteArchive(Context context) {
        File medCatDir = MedCatDirectory.getMedCatDir(context);
        File zipFile = new File(medCatDir, "downloaded_file.zip");

        if (!zipFile.exists() || zipFile.length() == 0) {
            Log.d("Точка50", "Архив не найден для распаковки.");
            return false;
        }

        int extractedCount = 0;
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            String destDirPath = medCatDir.getCanonicalPath() + File.separator;
            ZipEntry zipEntry;

            while ((zipEntry = zis.getNextEntry()) != null) {
                File extractedFile = new File(medCatDir, zipEntry.getName());
                String destFilePath = extractedFile.getCanonicalPath();
                if (!destFilePath.startsWith(destDirPath)) {
                    throw new IOException("Небезопасный путь в архиве: " + zipEntry.getName());
                }

                if (zipEntry.isDirectory()) {
                    extractedFile.mkdirs();
                } else {
                    File parent = extractedFile.getParentFile();
                    if (parent != null) {
                        parent.mkdirs();
                    }
                    try (FileOutputStream fos = new FileOutputStream(extractedFile)) {
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = zis.read(buffer)) != -1) {
                            fos.write(buffer, 0, bytesRead);
                        }
                    }
                    extractedCount++;
                }
                zis.closeEntry();
            }

            if (zipFile.delete()) {
                Log.d("Точка51", "Архив успешно удален после распаковки.");
            } else {
                Log.d("Точка52", "Не удалось удалить архив.");
            }
            logMedCatDataFolderContents(context);
            return extractedCount > 0;
        } catch (IOException e) {
            Log.e("Точка53", "Ошибка при распаковке архива: " + e.getMessage(), e);
            return false;
        }
    }

    public void cleanDirectoryUpdate() {
        File medCatDir = MedCatDirectory.getMedCatDir(context);
        File[] files = medCatDir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            deleteRecursively(file);
        }
        Log.d("Точка54", "Папка MedCatData очищена.");
        logMedCatDataFolderContents(context);
    }

    private void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        file.delete();
    }
}
