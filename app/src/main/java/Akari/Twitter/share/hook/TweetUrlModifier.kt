package Akari.Twitter.share.hook

import Akari.Twitter.share.util.DigitConverter
import java.util.regex.Matcher
import java.util.regex.Pattern

object TweetUrlModifier {

    val isRewriting = ThreadLocal<Boolean>()

    // Matches tweet/status URLs from x.com or twitter.com including arbitrary non-whitespace query params
    private val TWEET_URL_REGEX = Pattern.compile(
        "https?://(?:www\\.)?(?:x|twitter)\\.com/[A-Za-z0-9_]+/status/[0-9]+(?:\\?\\S*)?",
        Pattern.CASE_INSENSITIVE
    )

    fun containsTweetUrl(text: String): Boolean {
        return TWEET_URL_REGEX.matcher(text).find()
    }

    /**
     * Rewrites all tweet status URLs found inside the given text.
     * - Replaces or appends the '?s=' parameter with targetS (any non-whitespace characters).
     * - When enableCustomA is true and customA is non-empty, embeds or replaces '?a=' with customA.
     * - Optionally strips other tracking parameters (like 'a=' when customA is not enabled, 't=', 'ref_*').
     */
    fun modify(
        originalText: String,
        targetS: String,
        cleanTracking: Boolean = false,
        customA: String = "",
        enableCustomA: Boolean = false
    ): String {
        val effectiveS = DigitConverter.sanitizeParam(targetS).ifEmpty { DigitConverter.DEFAULT_S }
        val effectiveA = if (enableCustomA) DigitConverter.sanitizeParam(customA) else ""
        val embedCustomA = enableCustomA && effectiveA.isNotEmpty()

        val matcher = TWEET_URL_REGEX.matcher(originalText)
        val sb = StringBuffer()

        isRewriting.set(true)
        try {
            while (matcher.find()) {
                val matchedUrl = matcher.group(0) ?: continue
                val rewritten = rewriteSingleUrl(
                    matchedUrl,
                    effectiveS,
                    cleanTracking,
                    effectiveA,
                    embedCustomA
                )
                matcher.appendReplacement(sb, Matcher.quoteReplacement(rewritten))
            }
            matcher.appendTail(sb)
            return sb.toString()
        } finally {
            isRewriting.set(false)
        }
    }

    private fun rewriteSingleUrl(
        rawUrl: String,
        targetS: String,
        cleanTracking: Boolean,
        targetA: String,
        embedCustomA: Boolean
    ): String {
        return try {
            val qIdx = rawUrl.indexOf('?')
            val baseUrl = if (qIdx >= 0) rawUrl.substring(0, qIdx) else rawUrl
            var workingQuery = if (qIdx >= 0) rawUrl.substring(qIdx + 1) else ""

            // Strip already-applied trailing s=<targetS> to keep repeated rewrites idempotent
            // even when targetS contains '&' or other query delimiters.
            val sToken = "s=$targetS"
            if (workingQuery == sToken) {
                workingQuery = ""
            } else if (workingQuery.endsWith("&$sToken")) {
                workingQuery = workingQuery.substring(0, workingQuery.length - sToken.length - 1)
            }

            // Strip already-applied a=<targetA> when custom A is enabled.
            if (embedCustomA) {
                val aToken = "a=$targetA"
                workingQuery = when {
                    workingQuery == aToken -> ""
                    workingQuery.startsWith("$aToken&") -> workingQuery.substring(aToken.length + 1)
                    workingQuery.endsWith("&$aToken") -> workingQuery.substring(0, workingQuery.length - aToken.length - 1)
                    workingQuery.contains("&$aToken&") -> workingQuery.replace("&$aToken&", "&")
                    else -> workingQuery
                }
            }

            val preservedParams = mutableListOf<String>()
            if (workingQuery.isNotEmpty()) {
                for (segment in workingQuery.split('&')) {
                    if (segment.isEmpty()) continue
                    val eqIdx = segment.indexOf('=')
                    val key = if (eqIdx >= 0) segment.substring(0, eqIdx) else segment
                    when {
                        key == "s" -> {
                            // Replaced by targetS
                        }
                        key == "a" -> {
                            if (!embedCustomA && !cleanTracking) {
                                preservedParams.add(segment)
                            }
                        }
                        cleanTracking && (key == "t" || key.startsWith("ref_")) -> {
                            // Strip tracking parameters when cleanTracking is enabled
                        }
                        else -> {
                            preservedParams.add(segment)
                        }
                    }
                }
            }

            val finalParams = mutableListOf<String>()
            if (embedCustomA) {
                finalParams.add("a=$targetA")
            }
            finalParams.addAll(preservedParams)
            finalParams.add("s=$targetS")

            "$baseUrl?${finalParams.joinToString("&")}"
        } catch (_: Exception) {
            rawUrl
        }
    }
}