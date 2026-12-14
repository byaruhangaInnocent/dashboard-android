package com.ebos.dashboard.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Exact money handling. Amounts travel as JSON numbers and are stored as whole minor units. */
public final class Money {
    private Money() { }

    /** Server scale is 2 decimal places. */
    public static Long toMinor(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        return amount.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    public static BigDecimal fromMinor(Long minor) {
        return minor == null ? null : BigDecimal.valueOf(minor, 2);
    }

    /** "UGX 1,234,567" (whole shillings, as the web dashboard shows). Null renders as an em dash. */
    public static String formatUgx(Long minor) {
        if (minor == null) {
            return "\u2014";
        }
        DecimalFormat df = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));
        df.setRoundingMode(RoundingMode.HALF_UP);
        return "UGX " + df.format(fromMinor(minor));
    }
}
