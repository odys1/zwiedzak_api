package com.zwiedzak.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.zwiedzak.ui.theme.ZwiedzakTheme
import org.junit.Rule
import org.junit.Test

class HomeFilterChipTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun iconFilterKeepsItsAccessibleNameAndSelection() {
        compose.setContent {
            var selected by remember { mutableStateOf(false) }
            ZwiedzakTheme {
                HomeFilterChip(selected, { selected = !selected }, Icons.Default.Hotel, "Hotel")
            }
        }

        compose.onNodeWithContentDescription("Hotel").assertIsNotSelected().performClick()
        compose.onNodeWithContentDescription("Hotel").assertIsSelected()
    }
}
