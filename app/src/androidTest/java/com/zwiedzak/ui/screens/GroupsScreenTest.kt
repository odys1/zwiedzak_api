package com.zwiedzak.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.zwiedzak.data.model.TravelGroup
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
    fun onlyGroupOwnerCanOpenGroupDeletionConfirmation() {
        compose.setContent {
            ZwiedzakTheme {
                GroupsScreen(
                    listOf(TravelGroup("a", "Grupa A", true), TravelGroup("b", "Grupa B", false)),
                    "a", false, null, null, {}, {}, {}, {}, {}
                )
            }
        }

        compose.onNodeWithContentDescription("Usuń grupę").assertIsDisplayed()
        compose.onNodeWithContentDescription("Usuń grupę").performClick()
        compose.onNodeWithText("Czy na pewno chcesz usunąć grupę „Grupa A” wraz z jej członkami? Tej operacji nie można cofnąć.")
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Anuluj").performClick()
        compose.onNodeWithText("Usuń grupę").assertDoesNotExist()
    }
}
