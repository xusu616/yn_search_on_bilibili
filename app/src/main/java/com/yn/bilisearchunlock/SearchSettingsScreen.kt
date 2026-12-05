package com.yn.bilisearchunlock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
internal fun SearchSettingsScreen(
    searchEnabled: Boolean,
    fallbackEnabled: Boolean,
    preserveSearchPage: Boolean,
    expandSearchHistory: Boolean,
    onSearchChange: (Boolean) -> Unit,
    onFallbackChange: (Boolean) -> Unit,
    onPreserveSearchPageChange: (Boolean) -> Unit,
    onExpandSearchHistoryChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Surface(modifier = Modifier.fillMaxSize(), color = colors.surface) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 32.dp),
            ) {
                Text(stringResource(R.string.app_name), style = type.headlineMedium)
                Spacer(Modifier.height(8.dp))
                SupportingText(stringResource(R.string.search_scope))
                Spacer(Modifier.height(28.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (searchEnabled) colors.primaryContainer else colors.surfaceVariant,
                    contentColor = if (searchEnabled) colors.onPrimaryContainer else colors.onSurfaceVariant,
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(searchEnabled, role = Role.Switch, onValueChange = onSearchChange)
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_search), contentDescription = null)
                        Text(stringResource(R.string.search_enabled_title), Modifier.weight(1f), style = type.titleMedium)
                        Switch(checked = searchEnabled, onCheckedChange = null)
                    }
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    stringResource(R.string.search_behavior),
                    color = colors.primary,
                    style = type.labelLarge,
                )
                SettingSwitch(
                    title = stringResource(R.string.fallback_enabled_title),
                    summary = stringResource(R.string.fallback_enabled_summary),
                    checked = fallbackEnabled,
                    enabled = searchEnabled,
                    onCheckedChange = onFallbackChange,
                )
                SettingSwitch(
                    title = stringResource(R.string.preserve_search_page_title),
                    summary = stringResource(R.string.preserve_search_page_summary),
                    checked = preserveSearchPage,
                    enabled = searchEnabled,
                    onCheckedChange = onPreserveSearchPageChange,
                )
                SettingSwitch(
                    title = stringResource(R.string.expand_search_history_title),
                    summary = stringResource(R.string.expand_search_history_summary),
                    checked = expandSearchHistory,
                    onCheckedChange = onExpandSearchHistoryChange,
                )
                HorizontalDivider(color = colors.outlineVariant)
                RequestDetails()
                HorizontalDivider(color = colors.outlineVariant)
                Row(
                    Modifier.padding(top = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_info), contentDescription = null,
                        modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant,
                    )
                    SupportingText(stringResource(R.string.settings_hint))
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                title,
                color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f),
                style = MaterialTheme.typography.titleMedium,
            )
            SupportingText(
                summary,
                color = if (enabled) colors.onSurfaceVariant else colors.onSurface.copy(alpha = 0.38f),
            )
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun RequestDetails() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "detailsChevron")
    Row(
        Modifier.fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(if (expanded) R.string.collapse_details else R.string.expand_details),
            ) { expanded = !expanded }
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.request_details), style = MaterialTheme.typography.titleMedium)
            SupportingText(stringResource(R.string.details_summary, SearchIdentityProfile.VERSION_NAME))
        }
        Icon(
            painterResource(R.drawable.ic_expand), contentDescription = null,
            modifier = Modifier.rotate(rotation), tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    AnimatedVisibility(expanded) {
        Column(
            Modifier.fillMaxWidth().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SupportingText(stringResource(R.string.details_scope))
            SelectionContainer {
                Text(
                    stringResource(
                        R.string.request_parameters,
                        SearchIdentityProfile.MOBI_APP,
                        SearchIdentityProfile.BUILD,
                        SearchIdentityProfile.APP_ID,
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
            SupportingText(stringResource(R.string.fallback_target))
        }
    }
}

@Composable
private fun SupportingText(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}
