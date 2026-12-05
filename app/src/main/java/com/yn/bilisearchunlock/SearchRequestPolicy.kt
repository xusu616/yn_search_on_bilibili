package com.yn.bilisearchunlock

import java.net.URI
import java.util.Locale

internal object SearchRequestPolicy {
    private val resultPaths = setOf(
        "/x/v2/search",
        "/x/v2/search/type",
        "/x/v2/search/episodes",
        "/x/v2/search/episodes_new",
        "/x/v2/search/live",
        "/x/v2/search/recommend/noresult",
        "/x/web-interface/search/all",
        "/x/web-interface/search/type",
    )
    private val resultMethods = setOf("searchall", "searchbytype", "searchcomic")

    fun isSearchRequest(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return lower.contains("searchall") ||
            lower.contains("search_all") ||
            lower.contains("searchmoss") ||
            lower.contains("search/type") ||
            lower.contains("/x/v2/search") ||
            lower.contains("/x/web-interface/search") ||
            lower.substringAfterLast('/') in resultMethods
    }

    fun shouldRewrite(text: String, preserveSearchPage: Boolean): Boolean {
        if (!preserveSearchPage) return isSearchRequest(text)
        if (text.startsWith("https://") || text.startsWith("http://")) {
            val path = runCatching { URI(text).path }.getOrNull() ?: return false
            return path.trimEnd('/').lowercase(Locale.ROOT) in resultPaths
        }
        return text.substringAfterLast('/').lowercase(Locale.ROOT) in resultMethods
    }

    fun isResultFrame(frame: StackTraceElement): Boolean {
        if (frame.className.contains("BiliMainSearchResultDataLoader")) return true
        if (!frame.className.startsWith("com.bapis.bilibili.polymer.app.search.v1.")) return false
        return resultMethods.any { method ->
            frame.methodName.equals(method, ignoreCase = true) ||
                frame.methodName.equals("suspend$method", ignoreCase = true) ||
                frame.className.contains("\$suspend$method\$", ignoreCase = true)
        }
    }
}
