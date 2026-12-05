package Akari.Twitter.share

import Akari.Twitter.share.util.DigitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DigitConverterTest {

    @Test
    fun testSanitizeParamAllowsAnyNonWhitespace() {
        assertEquals("67", DigitConverter.sanitizeParam("67"))
        assertEquals("中文_ABC-123~🚀!@#\$%^&*()", DigitConverter.sanitizeParam("中文_ABC-123~🚀!@#\$%^&*()"))
        assertEquals("あいう한글「テスト」", DigitConverter.sanitizeParam("あいう 한글\t「テスト」\n"))
        assertEquals("helloWorld", DigitConverter.sanitizeParam("  hello \u3000 World  "))
        assertEquals("", DigitConverter.sanitizeParam("   \t\n\r  "))
        assertEquals("", DigitConverter.sanitizeParam(null))
    }

    @Test
    fun testIsValidParam() {
        assertTrue(DigitConverter.isValidParam("67"))
        assertTrue(DigitConverter.isValidParam("中文测试"))
        assertTrue(DigitConverter.isValidParam("🚀✨"))
        assertTrue(DigitConverter.isValidParam("_rSRApe91QBkFlDlrOQ"))
        assertTrue(DigitConverter.isValidParam("a-b_c.d~e!$'()*+,;:@/?#&%"))
        assertFalse(DigitConverter.isValidParam(""))
        assertFalse(DigitConverter.isValidParam(null))
        assertFalse(DigitConverter.isValidParam(" "))
        assertFalse(DigitConverter.isValidParam("hello world"))
        assertFalse(DigitConverter.isValidParam("hello\tworld"))
        assertFalse(DigitConverter.isValidParam("hello\u3000world"))
    }

    @Test
    fun testHalfWidthDigitsWithoutLengthLimit() {
        assertEquals("67", DigitConverter.sanitizeDigits("67"))
        assertEquals("19", DigitConverter.sanitizeDigits("19"))
        assertEquals("1", DigitConverter.sanitizeDigits("1"))
        assertEquals("1234567890", DigitConverter.sanitizeDigits("1234567890"))
    }

    @Test
    fun testFullWidthDigits() {
        assertEquals("67", DigitConverter.sanitizeDigits("６７"))
        assertEquals("19", DigitConverter.sanitizeDigits("１９"))
        assertEquals("0", DigitConverter.sanitizeDigits("０"))
        assertEquals("46", DigitConverter.sanitizeDigits("４６"))
        assertEquals("123456", DigitConverter.sanitizeDigits("１２３４５６"))
    }

    @Test
    fun testMixedAndFilteredCharacters() {
        assertEquals("678", DigitConverter.sanitizeDigits("abc６78xyz"))
        assertEquals("19", DigitConverter.sanitizeDigits("?s=19"))
        assertEquals("", DigitConverter.sanitizeDigits("abc"))
    }

    @Test
    fun testValidation() {
        assertTrue(DigitConverter.isValidDigits("67"))
        assertTrue(DigitConverter.isValidDigits("19"))
        assertTrue(DigitConverter.isValidDigits("0"))
        assertTrue(DigitConverter.isValidDigits("12345678901234567890"))
        assertFalse(DigitConverter.isValidDigits(""))
        assertFalse(DigitConverter.isValidDigits("6a"))
    }

    @Test
    fun testEasterEggTrigger() {
        assertTrue(DigitConverter.shouldTriggerEasterEgg("67"))
        assertTrue(DigitConverter.shouldTriggerEasterEgg("167"))
        assertTrue(DigitConverter.shouldTriggerEasterEgg("670"))
        assertTrue(DigitConverter.shouldTriggerEasterEgg("1236789"))
        assertTrue(DigitConverter.shouldTriggerEasterEgg("667"))
        assertTrue(DigitConverter.shouldTriggerEasterEgg("中文67🚀"))
        assertFalse(DigitConverter.shouldTriggerEasterEgg("76"))
        assertFalse(DigitConverter.shouldTriggerEasterEgg("607"))
        assertFalse(DigitConverter.shouldTriggerEasterEgg("6"))
        assertFalse(DigitConverter.shouldTriggerEasterEgg("7"))
        assertFalse(DigitConverter.shouldTriggerEasterEgg(""))
    }
}