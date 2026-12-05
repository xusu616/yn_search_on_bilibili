package com.yn.bilisearchunlock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchRequestScopeTest {
    @Test
    fun nativePageScopeOverridesAndThenRestoresAnOuterResultScope() {
        SearchRequestScope.enter(true)
        try {
            SearchRequestScope.enter(false)
            try {
                assertEquals(false, SearchRequestScope.current())
                SearchRequestScope.enter(false)
                try {
                    assertEquals(false, SearchRequestScope.current())
                } finally {
                    SearchRequestScope.leave()
                }
                assertEquals(false, SearchRequestScope.current())
            } finally {
                SearchRequestScope.leave()
            }
            assertEquals(true, SearchRequestScope.current())
        } finally {
            SearchRequestScope.leave()
        }
        assertNull(SearchRequestScope.current())
    }

    @Test
    fun requestScopesAreIsolatedBetweenThreads() {
        SearchRequestScope.enter(false)
        try {
            var otherThreadScope: Boolean? = true
            val thread = Thread { otherThreadScope = SearchRequestScope.current() }
            thread.start()
            thread.join()
            assertNull(otherThreadScope)
            assertEquals(false, SearchRequestScope.current())
        } finally {
            SearchRequestScope.leave()
        }
    }
}
