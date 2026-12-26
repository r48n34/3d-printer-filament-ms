package com.spoolbook.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spoolbook.app.R
import com.spoolbook.app.settings.AppLanguage
import com.spoolbook.app.settings.AppTheme
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.AppTab
import com.spoolbook.app.ui.components.BrandTopBar
import com.spoolbook.app.ui.components.DropdownMenuField
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.SpoolbookBottomBar
import com.spoolbook.app.ui.components.SurfaceCard

@Composable
fun SettingsScreen(
    viewModel: InventoryViewModel,
    themeMode: AppTheme,
    onThemeSelected: (AppTheme) -> Unit,
    languageMode: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenAms: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAnalysis: () -> Unit,
    onOpenDataBackup: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsStateWithLifecycle()
    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }

    val lightLabel = stringResource(R.string.theme_light)
    val darkLabel = stringResource(R.string.theme_dark)
    val systemThemeLabel = stringResource(R.string.theme_system)
    val themeOptions =
        remember(lightLabel, darkLabel, systemThemeLabel) {
            listOf(
                AppTheme.LIGHT to lightLabel,
                AppTheme.DARK to darkLabel,
                AppTheme.SYSTEM to systemThemeLabel,
            )
        }

    val systemLanguageLabel = stringResource(R.string.language_system)
    val languageOptions =
        remember(systemLanguageLabel) {
            AppLanguage.entries.map { option ->
                option to if (option == AppLanguage.SYSTEM) systemLanguageLabel else option.nativeName
            }
        }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { BrandTopBar() },
        ) { inner ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                item {
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                                Text(
                                    text = stringResource(R.string.appearance),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = stringResource(R.string.settings_appearance_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            DropdownMenuField(
                                label = stringResource(R.string.appearance),
                                options = themeOptions,
                                selected = themeMode,
                                onSelect = onThemeSelected,
                            )
                        }
                    }
                }

                item {
                    SurfaceCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                                Text(
                                    text = stringResource(R.string.settings_language_section),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = stringResource(R.string.settings_language_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            DropdownMenuField(
                                label = stringResource(R.string.settings_language_section),
                                options = languageOptions,
                                selected = languageMode,
                                onSelect = onLanguageSelected,
                            )
                        }
                    }
                }

                item {
                    SurfaceCard(onClick = onOpenDataBackup) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_data_section),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.settings_data_description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text =
                                        stringResource(
                                            R.string.backup_summary_counts,
                                            pluralStringResource(R.plurals.spool_count, current.spools.size, current.spools.size),
                                            pluralStringResource(R.plurals.print_count, current.prints.size, current.prints.size),
                                            pluralStringResource(
                                                R.plurals.adjustment_count,
                                                current.adjustments.size,
                                                current.adjustments.size,
                                            ),
                                        ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        SpoolbookBottomBar(
            selected = AppTab.SETTINGS,
            onSelect = { tab ->
                when (tab) {
                    AppTab.INVENTORY -> onOpenInventory()
                    AppTab.AMS -> onOpenAms()
                    AppTab.HISTORY -> onOpenHistory()
                    AppTab.ANALYSIS -> onOpenAnalysis()
                    AppTab.SETTINGS -> Unit
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
