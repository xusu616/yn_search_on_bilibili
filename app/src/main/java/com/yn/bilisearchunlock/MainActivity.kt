package com.yn.bilisearchunlock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var searchEnabled by remember { mutableStateOf(SettingsStore.searchEnabled(this)) }
            var fallbackEnabled by remember { mutableStateOf(SettingsStore.fallbackEnabled(this)) }
            var preserveSearchPage by remember { mutableStateOf(SettingsStore.preserveSearchPage(this)) }
            var expandSearchHistory by remember { mutableStateOf(SettingsStore.expandSearchHistory(this)) }

            SearchTheme {
                SearchSettingsScreen(
                    searchEnabled = searchEnabled,
                    fallbackEnabled = fallbackEnabled,
                    preserveSearchPage = preserveSearchPage,
                    expandSearchHistory = expandSearchHistory,
                    onSearchChange = { enabled ->
                        SettingsStore.setSearchEnabled(this, enabled)
                        searchEnabled = enabled
                    },
                    onFallbackChange = { enabled ->
                        SettingsStore.setFallbackEnabled(this, enabled)
                        fallbackEnabled = enabled
                    },
                    onPreserveSearchPageChange = { enabled ->
                        SettingsStore.setPreserveSearchPage(this, enabled)
                        preserveSearchPage = enabled
                    },
                    onExpandSearchHistoryChange = { enabled ->
                        SettingsStore.setExpandSearchHistory(this, enabled)
                        expandSearchHistory = enabled
                    },
                )
            }
        }
    }
}
