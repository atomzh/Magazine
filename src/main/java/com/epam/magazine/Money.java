package com.epam.magazine;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Форматирование цен для шаблонов: 10 000 ₽ с неразрывными пробелами. */
@Component("money")
public class Money {
    private static final char NBSP = '\u00a0';
    private final String currency;

    public Money(@Value("${shop.currency}") String currency) {
        this.currency = currency;
    }

    public String number(long amount) {
        var symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(NBSP);
        return new DecimalFormat("#,##0", symbols).format(amount);
    }

    public String format(long amount) {
        return number(amount) + NBSP + currency;
    }

    public String getCurrency() {
        return currency;
    }
}
