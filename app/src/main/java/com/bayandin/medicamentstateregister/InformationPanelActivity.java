package com.bayandin.medicamentstateregister;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.Html;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class InformationPanelActivity extends AppCompatActivity {

    private static final String EXTRA_ID_MEDICINAL_PRODUCT = "id";
    private Database database;
    private TextView textView1;
    private TextView textView2;
    private TextView textView3;
    private TextView textView4;
    private TextView textView5;
    private TextView textView6;
    private TextView textView7;
    private TextView textView8;
    private TextView textView9;
    private TextView textView10;
    private TextView textView11;
    private TextView textView12;
    private TextView textView13;
    private TextView textView14;
    private TextView textView15;
    private TextView textView16;
    private TextView textViewPercent;

    private Button buttonChangeMarkup;
    private Button buttonResetMarkup;
    private ImageButton buttonCopyInfo;
    private ImageButton buttonBackInfo;
    private EditText editTextChangeMark;
    private ScrollView scrollViewFullInfo;

    private static Double price;

    private MedicinalProduct medicinalProduct;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private void initView() {
        textView1 = findViewById(R.id.textView1);
        textView2 = findViewById(R.id.textView2);
        textView3 = findViewById(R.id.textView3);
        textView4 = findViewById(R.id.textView4);
        textView5 = findViewById(R.id.textView5);
        textView6 = findViewById(R.id.textView6);
        textView7 = findViewById(R.id.textView7);
        textView8 = findViewById(R.id.textView8);
        textView9 = findViewById(R.id.textView9);
        textView10 = findViewById(R.id.textView10);
        textView11 = findViewById(R.id.textView11);
        textView12 = findViewById(R.id.textView12);
        textView13 = findViewById(R.id.textView13);
        textView14 = findViewById(R.id.textView14);
        textView15 = findViewById(R.id.textView15);
        textView16 = findViewById(R.id.textView16);
        textViewPercent = findViewById(R.id.textViewPercent);

        buttonChangeMarkup = findViewById(R.id.buttonChangeMarkup);
        buttonResetMarkup = findViewById(R.id.buttonResetMarkup);
        buttonCopyInfo = findViewById(R.id.buttonCopyInfo);
        buttonBackInfo = findViewById(R.id.buttonBackInfo);
        editTextChangeMark = findViewById(R.id.editTextChangeMark);
        scrollViewFullInfo = findViewById(R.id.scrollViewFullInfo);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_information_panel);
        initView();

        Intent intent = getIntent();
        int idMedicinalProduct = intent.getIntExtra(EXTRA_ID_MEDICINAL_PRODUCT, 0);
        database = Database.getInstance(getApplication());

        Thread thread = new Thread(() -> {
            medicinalProduct = database.medicamentsDao().getMedicinalProductById(idMedicinalProduct);
            if (medicinalProduct != null) {
                price = medicinalProduct.getMaximumPrice();
                handler.post(this::setDisplayStandartMarkup);
            }
        });
        thread.start();

        setupMarkupWatcher();

        buttonBackInfo.setOnClickListener(v -> finish());
        buttonCopyInfo.setOnClickListener(v -> copyNameAndBarcode());
        textView2.setOnClickListener(v -> copyNameAndBarcode());
        textView10.setOnClickListener(v -> copyNameAndBarcode());

        buttonChangeMarkup.setOnClickListener(v -> {
            setDisplayClickChangeMark();
            editTextChangeMark.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(editTextChangeMark, InputMethodManager.SHOW_IMPLICIT);
            }
        });

        buttonResetMarkup.setOnClickListener(v -> {
            setDisplayClickResetMark();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(editTextChangeMark.getWindowToken(), 0);
            }
        });
    }

    private void copyNameAndBarcode() {
        if (medicinalProduct == null) {
            return;
        }
        String tradeName = medicinalProduct.getTradeName() != null ? medicinalProduct.getTradeName().trim() : "";
        String barcode = medicinalProduct.getBarcode() != null ? medicinalProduct.getBarcode().trim() : "";

        String combined;
        if (!tradeName.isEmpty() && !barcode.isEmpty()) {
            combined = tradeName + " " + barcode;
        } else if (!tradeName.isEmpty()) {
            combined = tradeName;
        } else {
            combined = barcode;
        }

        if (combined.isEmpty()) {
            Toast.makeText(this, R.string.nothing_to_copy, Toast.LENGTH_SHORT).show();
            return;
        }

        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            ClipData clip = ClipData.newPlainText("MedCat", combined);
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, getString(R.string.copied_toast, combined), Toast.LENGTH_SHORT).show();
        }
    }

    private void setupMarkupWatcher() {
        editTextChangeMark.addTextChangedListener(new TextWatcher() {
            private boolean isToastShown = false;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @SuppressLint("SetTextI18n")
            @Override
            public void afterTextChanged(Editable s) {
                if (price == null) {
                    return;
                }
                textViewPercent.setTextColor(getResources().getColor(R.color.translucent_white_50, getTheme()));
                String inputText = s.toString().trim();
                if (!inputText.isEmpty()) {
                    double inputNumber;
                    try {
                        inputNumber = Double.parseDouble(inputText.replace(',', '.'));
                    } catch (NumberFormatException e) {
                        return;
                    }
                    if (inputNumber < 0 || inputNumber > (MathCalculations.getWholesaleMarkup(price) * 100)) {
                        setErrorDisplay();
                        textViewPercent.setText(inputText + "%");
                        textViewPercent.setTextColor(getResources().getColor(R.color.red, getTheme()));
                        if (!isToastShown) {
                            Toast.makeText(getApplicationContext(), "Надбавка выше допустимого значения!", Toast.LENGTH_SHORT).show();
                            isToastShown = true;
                        }
                    } else {
                        isToastShown = false;
                        setUserMarkupCalculation(inputNumber);
                        textViewPercent.setText(inputText + "%");
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            scrollViewFullInfo.fullScroll(ScrollView.FOCUS_DOWN);
                            new Handler(Looper.getMainLooper()).postDelayed(() -> scrollViewFullInfo.fullScroll(ScrollView.FOCUS_UP), 500);
                        }, 500);
                    }
                } else {
                    setDisplayStandartMarkup();
                }
            }
        });
    }

    private void setTextViewLocale(int stringResId, TextView textView, Double text) {
        String formattedText = (text != null)
                ? getString(stringResId, String.format(Locale.getDefault(),
                "<font color='#FBBF24'>%.2f</font>", text))
                : getString(stringResId, "<font color='#EF4444'>" +
                getString(R.string.value_not_available) + "</font>");
        textView.setText(Html.fromHtml(formattedText, Html.FROM_HTML_MODE_LEGACY));
    }

    private void setTextViewLocale(int stringResId, TextView textView, String text) {
        String formattedText = (text != null && !text.isEmpty())
                ? getString(stringResId, String.format(Locale.getDefault(),
                "<font color='#5EEAD4'><i>%s</i></font>", text))
                : getString(stringResId, "<font color='#EF4444'>" +
                getString(R.string.value_not_available) + "</font>");
        textView.setText(Html.fromHtml(formattedText, Html.FROM_HTML_MODE_LEGACY));
    }

    private void setCalcValue(TextView textView, Double value) {
        if (value == null) {
            textView.setText("-----");
            return;
        }
        String formatted = String.format(Locale.getDefault(), "%.2f", value);
        textView.setText(getString(R.string.price_rub_value, formatted));
    }

    public static Intent newIntent(Context context, int idMedicinalProduct) {
        Intent intent = new Intent(context, InformationPanelActivity.class);
        intent.putExtra(EXTRA_ID_MEDICINAL_PRODUCT, idMedicinalProduct);
        return intent;
    }

    private void setDisplayClickChangeMark() {
        textView1.setVisibility(View.GONE);
        textView3.setVisibility(View.GONE);
        textView4.setVisibility(View.GONE);
        textView5.setVisibility(View.GONE);
        textView6.setVisibility(View.GONE);
        textView7.setVisibility(View.GONE);
        textView8.setVisibility(View.GONE);
        textView9.setVisibility(View.GONE);
        textView10.setVisibility(View.GONE);
        textView11.setVisibility(View.GONE);
        editTextChangeMark.setVisibility(View.VISIBLE);
        buttonChangeMarkup.setVisibility(View.INVISIBLE);
        buttonResetMarkup.setVisibility(View.VISIBLE);
    }

    private void setDisplayClickResetMark() {
        textView1.setVisibility(View.VISIBLE);
        textView3.setVisibility(View.VISIBLE);
        textView4.setVisibility(View.VISIBLE);
        textView5.setVisibility(View.VISIBLE);
        textView6.setVisibility(View.VISIBLE);
        textView7.setVisibility(View.VISIBLE);
        textView8.setVisibility(View.VISIBLE);
        textView9.setVisibility(View.VISIBLE);
        textView10.setVisibility(View.VISIBLE);
        textView11.setVisibility(View.VISIBLE);
        editTextChangeMark.setVisibility(View.GONE);
        buttonChangeMarkup.setVisibility(View.VISIBLE);
        buttonResetMarkup.setVisibility(View.GONE);
        editTextChangeMark.setText("");
        setDisplayStandartMarkup();
    }

    @SuppressLint("SetTextI18n")
    private void setDisplayStandartMarkup() {
        if (medicinalProduct == null) {
            return;
        }
        setTextViewLocale(R.string.international_name, textView1, medicinalProduct.getInternationalName());
        setTextViewLocale(R.string.trade_name, textView2, medicinalProduct.getTradeName());
        setTextViewLocale(R.string.owner, textView3, medicinalProduct.getOwner());
        setTextViewLocale(R.string.chemical_classification, textView4, medicinalProduct.getChemicalClassification());
        setTextViewLocale(R.string.dosage_form, textView5, medicinalProduct.getDosageForm());
        setTextViewLocale(R.string.rice_registration_date, textView6, medicinalProduct.getPriceRegistrationDate());
        setTextViewLocale(R.string.effective_date, textView7, medicinalProduct.getEffectiveDate());
        setTextViewLocale(R.string.quantity_in_packaging, textView8, medicinalProduct.getQuantityInPackaging());
        setTextViewLocale(R.string.ru_number, textView9, medicinalProduct.getRuNumber());
        setTextViewLocale(R.string.barcode, textView10, medicinalProduct.getBarcode());
        setTextViewLocale(R.string.price_primary_packaging, textView11, medicinalProduct.getPricePrimaryPackaging());
        setTextViewLocale(R.string.maximum_price, textView12, price);

        if (price != null) {
            Double priceWithMarkup = MathCalculations.getPriceWithMarkup(price);
            setCalcValue(textView13, priceWithMarkup);
            setCalcValue(textView14, MathCalculations.getPriceWithWal(priceWithMarkup));
            setCalcValue(textView15, MathCalculations.getWal(priceWithMarkup));
            setCalcValue(textView16, MathCalculations.getMarkup(price, priceWithMarkup));

            double wholesaleMarkup = MathCalculations.getWholesaleMarkup(price) * 100;
            double roundedWholesaleMarkup = Math.round(wholesaleMarkup * 10.0) / 10.0;
            textViewPercent.setText(roundedWholesaleMarkup + "%");
            textViewPercent.setTextColor(getResources().getColor(R.color.translucent_white_50, getTheme()));
        } else {
            setErrorDisplay();
            textViewPercent.setText("--%");
        }

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            scrollViewFullInfo.fullScroll(ScrollView.FOCUS_DOWN);
            new Handler(Looper.getMainLooper()).postDelayed(() -> scrollViewFullInfo.fullScroll(ScrollView.FOCUS_UP), 500);
        }, 500);
    }

    private void setErrorDisplay() {
        textView13.setText("-----");
        textView14.setText("-----");
        textView15.setText("-----");
        textView16.setText("-----");
    }

    @Override
    protected void onPause() {
        super.onPause();
        editTextChangeMark.setText("");
    }

    private void setUserMarkupCalculation(Double inputNumber) {
        if (price == null) {
            setErrorDisplay();
            return;
        }
        Double priceWithMarkup = MathCalculations.getPriceWithUserMurkup(price, inputNumber);
        setCalcValue(textView13, priceWithMarkup);
        setCalcValue(textView14, MathCalculations.getPriceWithWal(priceWithMarkup));
        setCalcValue(textView15, MathCalculations.getWal(priceWithMarkup));
        setCalcValue(textView16, MathCalculations.getMarkup(price, priceWithMarkup));
    }
}
