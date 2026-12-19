package com.bayandin.medicamentstateregister;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class MathCalculations {

    private static final Float wat = 0.1f; //Размер НДС (%/100)
    private static Double priceWithMarkup; //Размер стоимости с надбавкой

    //Метод, возвращающий применяемую надбавку в долях (0.17, 0.16, 0.14) на основе сохраненных настроек
    public static double getWholesaleMarkup(android.content.Context context, Double price) {
        if (price == null) {
            return 0;
        }
        AppPreferences prefs = AppPreferences.getInstance(context);
        double percent;
        if (price <= 100) {
            percent = prefs.getMarkupUnder100();
        } else if (price <= 500) {
            percent = prefs.getMarkup100To500();
        } else {
            percent = prefs.getMarkupOver500();
        }
        return percent / 100.0;
    }

    //Метод, возвращающий применяемую надбавку по умолчанию (для обратной совместимости)
    public static double getWholesaleMarkup (Double price) {
        if (price == null) {
            return 0;
        }
        double wholesaleMarkup = 0;
        if (price <= 100) {
            wholesaleMarkup = AppPreferences.DEFAULT_MARKUP_UNDER_100 / 100.0;
        } else if (price <= 500) {
            wholesaleMarkup = AppPreferences.DEFAULT_MARKUP_100_TO_500 / 100.0;
        } else {
            wholesaleMarkup = AppPreferences.DEFAULT_MARKUP_OVER_500 / 100.0;
        }
        return wholesaleMarkup;
    }


    //Метод для отбрасывания лишних знаков после запятой до десятых без округления
    private static Double getOneDecimalPlacePrice(Double price) {
        BigDecimal bigDecimalPrice = BigDecimal.valueOf(price);
        BigDecimal oneDecimalPlacePrice = bigDecimalPrice.setScale(1, RoundingMode.DOWN);
        return oneDecimalPlacePrice.doubleValue();
    }

    //Метод, возвращающий предельный размер цены с настроенной оптовой надбавкой
    public static Double getPriceWithMarkup(android.content.Context context, Double price) {
        if (price == null) {
            return null;
        }
        double wholesaleMarkup = getWholesaleMarkup(context, price);
        double priceDecimal = getOneDecimalPlacePrice(price);
        double markup = priceDecimal * (1 + wholesaleMarkup);
        priceWithMarkup = getOneDecimalPlacePrice(markup);
        return priceWithMarkup;
    }

    //Метод, возвращающий предельный размер цены со стандартной оптовой надбавкой в зависимости от размера цены
    public static Double getPriceWithMarkup(Double price) {
        if (price == null) {
            return null;
        }
        double wholesaleMarkup = getWholesaleMarkup(price);
        double markup;
        double priceDecimal = getOneDecimalPlacePrice(price);
        markup = priceDecimal * (1 + wholesaleMarkup);
        priceWithMarkup = getOneDecimalPlacePrice(markup);
        return priceWithMarkup;
    }

    //Метод, возвращающий предельный размер цены с произвольной оптовой надбавкой
    public static Double getPriceWithUserMurkup (Double price, Double userMarkup) {
        double markup;
        Double priceDecimal = getOneDecimalPlacePrice(price);
        markup = priceDecimal * (1 + userMarkup / 100);
        priceWithMarkup = getOneDecimalPlacePrice(markup);
        return priceWithMarkup;
    }

    //Метод, возвращающий цену с НДС
    public static Double getPriceWithWal(Double priceWithMarkup) {
        return priceWithMarkup * (1 + wat);
    }

    //Метод, возвращающий сумму НДС
    public static Double getWal(Double priceWithMarkup) {
        return priceWithMarkup * (1 + wat) - priceWithMarkup;
    }

    //Метод, возвращающий размер надбавки
    public static Double getMarkup(Double price, Double priceWithMarkup) {
        return priceWithMarkup - price;
    }
}
