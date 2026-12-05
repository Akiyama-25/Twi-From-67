package Akari.Twitter.share.util

object DigitConverter {

    const val DEFAULT_S = "67"
    const val DEFAULT_A = ""
    const val EASTER_EGG_VALUE = "67"
    const val EASTER_EGG_TOAST = "67676767"

    /**
     * Strips all whitespace characters (spaces, tabs, newlines, full-width spaces, etc.)
     * while preserving every other character (letters, digits, CJK, symbols, Emoji, etc.).
     */
    fun sanitizeParam(input: CharSequence?): String {
        if (input.isNullOrEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (i in 0 until input.length) {
            val ch = input[i]
            if (!ch.isWhitespace()) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Validates whether input is non-empty and contains no whitespace characters.
     */
    fun isValidParam(input: String?): Boolean {
        return !input.isNullOrEmpty() && input.none { it.isWhitespace() }
    }

    /**
     * Converts full-width digits (０-９, U+FF10..U+FF19) to half-width Arabic numerals (0-9).
     * Filters out any non-numeric characters.
     * No upper limit on length.
     */
    fun sanitizeDigits(input: CharSequence?): String {
        if (input.isNullOrEmpty()) return ""
        val sb = StringBuilder()
        for (i in 0 until input.length) {
            val ch = input[i]
            when (ch) {
                in '\uFF10'..'\uFF19' -> {
                    sb.append((ch.code - 0xFEE0).toChar())
                }
                in '0'..'9' -> {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    /**
     * Validates whether input contains 1 or more Arabic digits.
     */
    fun isValidDigits(input: String): Boolean {
        return input.isNotEmpty() && input.all { it in '0'..'9' }
    }

    /**
     * Checks if the value contains consecutive "67" to trigger the easter egg.
     */
    fun shouldTriggerEasterEgg(input: String): Boolean {
        return input.contains(EASTER_EGG_VALUE)
    }

    // Backward compatibility aliases
    fun sanitizeToTwoDigits(input: CharSequence?): String = sanitizeDigits(input)
    fun isValidTwoDigits(input: String): Boolean = isValidDigits(input)
}