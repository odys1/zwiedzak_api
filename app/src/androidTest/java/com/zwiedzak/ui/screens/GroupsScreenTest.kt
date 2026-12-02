package com.zwiedzak.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.zwiedzak.data.model.TravelGroup
import com.zwiedzak.data.model.GroupContents
import com.zwiedzak.ui.theme.ZwiedzakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GroupsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun newUserCanSeeGroupCreationAndInvitation() {
        compose.setContent {
            ZwiedzakTheme {
                GroupsScreen(emptyList(), null, false, null, null, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Utwórz grupę albo przyjmij zaproszenie, aby korzystać z konta.").assertIsDisplayed()
        compose.onNodeWithText("Nazwa grupy").assertIsDisplayed()
        compose.onNodeWithText("Link lub kod zaproszenia").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun selectingAnotherGroupUsesItsId() {
        var selected: String? = null
        compose.setContent {
            ZwiedzakTheme {
                GroupsScreen(
                    listOf(TravelGroup("a", "Grupa A", true), TravelGroup("b", "Grupa B", false)),
                    "a", false, null, null, {}, { selected = it }, {}, {}, {}
                )
            }
        }
        compose.onNodeWithContentDescription("Wybierz grupę").performClick()
        assertEquals("b", selected)
    }

    @Test
    fun onlyGroupOwnerHasGroupManagementButtons() {
        compose.setContent {
            ZwiedzakTheme {
                GroupsScreen(
                    listOf(TravelGroup("a", "Grupa A", true), TravelGroup("b", "Grupa B", false)),
                    "a", false, null, null, {}, {}, {}, {}, {}
                )
            }
        }

        compose.onNodeWithContentDescription("Usuń grupę").assertIsDisplayed()
        compose.onNodeWithContentDescription("Wyczyść grupę").assertIsDisplayed()
    }

    @Test
    fun nonemptyGroupRequiresTwoConfirmations() {
        var confirmed = false
        compose.setContent {
            ZwiedzakTheme {
                GroupDeletionDialog(
                    TravelGroup("a", "Grupa A", true), GroupContents(1, 2, 1, 0, true),
                    false, null, {}, { confirmed = true }
                )
            }
        }
        compose.onNodeWithText("Dalej").performClick()
        assertEquals(false, confirmed)
        compose.onNodeWithText("Ostateczne potwierdzenie").assertIsDisplayed()
        compose.onNodeWithText("Usuń grupę").performClick()
        assertEquals(true, confirmed)
    }

    @Test
    fun emptyGroupRequiresOneConfirmation() {
        var confirmed = false
        compose.setContent {
            ZwiedzakTheme {
                GroupDeletionDialog(
                    TravelGroup("a", "Grupa A", true), GroupContents(0, 0, 0, 0, false),
                    false, null, {}, { confirmed = true }
                )
            }
        }
        compose.onNodeWithText("Usuń grupę").performClick()
        assertEquals(true, confirmed)
    }
}
