package Akari.Twitter.share

import Akari.Twitter.share.hook.TweetUrlModifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TweetUrlModifierTest {

    @Test
    fun testModifySingleDigit() {
        val url = "https://x.com/MIT_CSAIL/status/1363172815315214336?s=19"
        val modified = TweetUrlModifier.modify(url, "8", false)
        assertTrue(modified.contains("s=8"))
    }

    @Test
    fun testModifyTwoDigits() {
        val url = "https://x.com/MIT_CSAIL/status/1363172815315214336?s=19"
        val modified = TweetUrlModifier.modify(url, "46", false)
        assertTrue(modified.contains("s=46"))
    }

    @Test
    fun testModifyThreeDigits() {
        val url = "https://x.com/MIT_CSAIL/status/1363172815315214336?s=19"
        val modified = TweetUrlModifier.modify(url, "114", false)
        assertTrue(modified.contains("s=114"))
    }

    @Test
    fun testModifyArbitraryLengthDigits() {
        val url = "https://x.com/MIT_CSAIL/status/1363172815315214336?a=abc&s=19"
        val modified = TweetUrlModifier.modify(url, "123456789", false)
        assertTrue(modified.contains("s=123456789"))
        assertTrue(modified.contains("a=abc"))
    }

    @Test
    fun testCleanTracking() {
        val url = "https://x.com/MIT_CSAIL/status/1363172815315214336?a=abc&t=xyz&s=19"
        val modified = TweetUrlModifier.modify(url, "114", true)
        assertEquals("https://x.com/MIT_CSAIL/status/1363172815315214336?s=114", modified)
    }

    @Test
    fun testCustomAEmbeddedOnlyWhenEnabled() {
        val baseUrl = "https://x.com/FascinatingAnon/status/2124542724451995746?s=19"

        // Disabled: must NOT embed custom a
        val disabledResult = TweetUrlModifier.modify(
            originalText = baseUrl,
            targetS = "67",
            cleanTracking = false,
            customA = "MyCustomCode",
            enableCustomA = false
        )
        assertEquals("https://x.com/FascinatingAnon/status/2124542724451995746?s=67", disabledResult)
        assertFalse(disabledResult.contains("a=MyCustomCode"))

        // Enabled: embeds custom a even if original URL has no a=
        val enabledResult = TweetUrlModifier.modify(
            originalText = baseUrl,
            targetS = "67",
            cleanTracking = false,
            customA = "MyCustomCode",
            enableCustomA = true
        )
        assertEquals("https://x.com/FascinatingAnon/status/2124542724451995746?a=MyCustomCode&s=67", enabledResult)
    }

    @Test
    fun testCustomAReplacesExistingAndCoexistsWithCleanTracking() {
        val url = "https://x.com/FascinatingAnon/status/2124542724451995746?a=_rSRApe91QBkFlDlrOQ&t=xyz&ref_src=twsrc&s=19"
        val modified = TweetUrlModifier.modify(
            originalText = url,
            targetS = "测试🚀!~",
            cleanTracking = true,
            customA = "溯源「あいう」",
            enableCustomA = true
        )
        assertEquals(
            "https://x.com/FascinatingAnon/status/2124542724451995746?a=溯源「あいう」&s=测试🚀!~",
            modified
        )
    }

    @Test
    fun testCustomAEnabledWithBlankValueDoesNotEmbedEmptyA() {
        val url = "https://x.com/FascinatingAnon/status/2124542724451995746?s=19"
        val modified = TweetUrlModifier.modify(
            originalText = url,
            targetS = "67",
            cleanTracking = false,
            customA = "   ",
            enableCustomA = true
        )
        assertEquals("https://x.com/FascinatingAnon/status/2124542724451995746?s=67", modified)
    }

    @Test
    fun testUnrestrictedCharactersAndIdempotency() {
        val url = "https://x.com/FascinatingAnon/status/2124542724451995746?a=old&s=19"
        val customA = "a-b_c.d~e!$'()*+,;:@/?#&%"
        val customS = "中文_日本語_한글_🚀\"<>|1=2&3"

        val pass1 = TweetUrlModifier.modify(url, customS, true, customA, true)
        assertEquals(
            "https://x.com/FascinatingAnon/status/2124542724451995746?a=$customA&s=$customS",
            pass1
        )

        // Running modify a second time must be idempotent
        val pass2 = TweetUrlModifier.modify(pass1, customS, true, customA, true)
        assertEquals(pass1, pass2)
    }
}