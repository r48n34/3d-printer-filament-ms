package com.spoolbook.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelectable
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spoolbook.app.ui.theme.SpoolbookTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComponentAccessibilityInstrumentedTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun filterChipsExposeSelectionAndAFullSizeTarget() {
        compose.setContent {
            SpoolbookTheme(darkTheme = false) {
                FilterChipButton(label = "PLA", selected = true, onClick = {})
            }
        }

        compose
            .onNodeWithText("PLA")
            .assertIsSelectable()
            .assertIsSelected()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun compactFilterKeepsItsLabelAndClickActionTogether() {
        var clicks = 0
        compose.setContent {
            SpoolbookTheme(darkTheme = false) {
                CompactFilterButton(activeCount = 2, onClick = { clicks++ })
            }
        }

        compose
            .onNodeWithContentDescription("Filters, 2 active")
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun searchHasANameAndClearHasAFullSizeTarget() {
        compose.setContent {
            SpoolbookTheme(darkTheme = false) {
                var query by remember { mutableStateOf("PLA") }
                CompactSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search filaments",
                )
            }
        }

        compose
            .onNodeWithContentDescription("Search filaments")
            .assert(hasSetTextAction())
        compose
            .onNodeWithContentDescription("Clear search")
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun dockTabsHaveA48dpHeightTargetAndKeepSelectionSemantics() {
        compose.setContent {
            SpoolbookTheme(darkTheme = false) {
                Box(modifier = Modifier.height(120.dp)) {
                    SpoolbookBottomBar(selected = AppTab.INVENTORY, onSelect = {})
                }
            }
        }

        compose
            .onNode(hasText("Inventory") and hasClickAction())
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun bannersArePoliteLiveRegions() {
        compose.setContent {
            SpoolbookTheme(darkTheme = false) {
                MessageBanner("Could not save.")
            }
        }

        compose
            .onNodeWithText("Could not save.")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
