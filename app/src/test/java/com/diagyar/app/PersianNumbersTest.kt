package com.diagyar.app

import com.diagyar.app.core.PersianNumbers
import org.junit.Assert.assertEquals
import org.junit.Test

/** Regression tests for the v1.2.0 Samsung/Android 16 crash:
 *  ArrayIndexOutOfBoundsException: length=10; index=1728 in faNum(). */
class PersianNumbersTest {
    @Test fun crashValue1728() {
        // The exact value that crashed while rendering Freeze Frame data.
        assertEquals("۱۷۲۸", PersianNumbers.format(1728.0, 0))
        assertEquals("۱۷۲۸٫۰", PersianNumbers.format(1728.0, 1))
        assertEquals("۱۷۲۸", PersianNumbers.convert("1728"))
    }
    @Test fun allAsciiDigits() {
        assertEquals("۰", PersianNumbers.convert("0"))
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianNumbers.convert("1234567890"))
    }
    @Test fun negativeAndSignsPreserved() {
        assertEquals("-۱۷۲۸", PersianNumbers.convert("-1728"))
        assertEquals("-۱۷۲۸٫۵", PersianNumbers.format(-1728.5, 1))
        assertEquals("+۴۲", PersianNumbers.convert("+42"))
    }
    @Test fun decimalsAndSeparators() {
        assertEquals("۱۷۲۸٫۵", PersianNumbers.convert("1728.5"))
        assertEquals("۳٫۱۴", PersianNumbers.format(3.14159, 2))
        assertEquals("۱ ۰۰۰", PersianNumbers.convert("1 000"))
    }
    @Test fun nullAndEmptyAreSafe() {
        assertEquals("", PersianNumbers.convert(null))
        assertEquals("", PersianNumbers.convert(""))
        assertEquals("ـــ", PersianNumbers.format(Double.NaN))
        assertEquals("ـــ", PersianNumbers.format(Double.POSITIVE_INFINITY))
    }
    @Test fun alreadyLocalizedInputCannotCrash() {
        // This exact input shape (locale-formatted Persian digits fed back into
        // the formatter) caused index=1728 in the old implementation.
        assertEquals("۱۷۲۸", PersianNumbers.convert("۱۷۲۸"))
        assertEquals("۱۷۲۸", PersianNumbers.convert("١٧٢٨")) // Arabic-Indic -> Persian
        assertEquals("سال ۱۴۰۴", PersianNumbers.convert("سال 1404"))
    }
}
