package com.yn.bilisearchunlock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRequestPolicyTest {
    @Test
    fun nativeSearchPageRequestsKeepTheirIdentityByDefault() {
        val paths = listOf("square", "recommend", "defaultwords", "suggest", "history")
        for (path in paths) {
            val url = "https://app.bilibili.com/x/v2/search/$path?build=8030200"
            assertTrue(SearchRequestPolicy.isSearchRequest(url))
            assertFalse(url, SearchRequestPolicy.shouldRewrite(url, preserveSearchPage = true))
            assertTrue(url, SearchRequestPolicy.shouldRewrite(url, preserveSearchPage = false))
        }
    }

    @Test
    fun resultRequestsStillUseTheInternationalIdentity() {
        val requests = listOf(
            "bilibili.polymer.app.search.v1.Search/SearchAll",
            "bilibili.polymer.app.search.v1.Search/SearchByType",
            "bilibili.polymer.app.search.v1.Search/SearchComic",
            "https://app.bilibili.com/x/v2/search?keyword=test",
            "https://app.bilibili.com/x/v2/search/type?keyword=test",
            "https://app.bilibili.com/x/v2/search/live?keyword=test",
            "https://app.bilibili.com/x/v2/search/recommend/noresult?keyword=test",
            "https://api.bilibili.com/x/web-interface/search/all?keyword=test",
        )
        for (request in requests) {
            assertTrue(request, SearchRequestPolicy.isSearchRequest(request))
            assertTrue(request, SearchRequestPolicy.shouldRewrite(request, preserveSearchPage = true))
        }
    }

    @Test
    fun resultWordsInQueryStringsDoNotChangeTheSearchPageIdentity() {
        assertFalse(SearchRequestPolicy.shouldRewrite(
            "https://app.bilibili.com/x/v2/search/square?query=SearchAll",
            preserveSearchPage = true,
        ))
        assertFalse(SearchRequestPolicy.shouldRewrite(
            "https://app.bilibili.com/x/v2/search/recommend?next=/x/v2/search/type",
            preserveSearchPage = true,
        ))
    }

    @Test
    fun unrelatedMossMethodsDoNotActivateTheStackFallback() {
        assertFalse(SearchRequestPolicy.isResultFrame(frame("SearchMossKtxKt", "suspendSearchReserve")))
        assertFalse(SearchRequestPolicy.isResultFrame(frame("SearchMoss", "searchReserveCancel")))
        assertTrue(SearchRequestPolicy.isResultFrame(frame("SearchMossKtxKt", "suspendSearchAll")))
        assertTrue(SearchRequestPolicy.isResultFrame(frame("SearchMossKtxKt\$suspendSearchByType\$1", "invokeSuspend")))
    }

    private fun frame(className: String, methodName: String) = StackTraceElement(
        "com.bapis.bilibili.polymer.app.search.v1.$className", methodName, "Search.kt", 1,
    )
}
