package com.zwiedzak.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroupInvitationTest {
    @Test
    fun acceptsOnlyTheInvitationLinkOrItsExactToken() {
        val token = "a".repeat(64)
        assertEquals(token, invitationToken("zwiedzak://invite/$token"))
        assertEquals(token, invitationToken(" $token "))
        assertNull(invitationToken("https://example.test/$token"))
        assertNull(invitationToken("zwiedzak://invite/$token?extra=1"))
        assertNull(invitationToken("A".repeat(64)))
        assertNull(invitationToken("a".repeat(63)))
    }
}
