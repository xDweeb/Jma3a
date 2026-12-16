package com.xdweb.jma3a.academic.setup

import org.junit.Assert.*
import org.junit.Test

class PartySetupTest {
    private fun party(vararg names: String) = PartySetup().apply { names.forEach { add(it) } }

    @Test fun namesAreTrimmedAndUniqueIgnoringCase() {
        val setup = party(" Lina ")
        assertEquals(NameError.EMPTY, setup.add("  "))
        assertEquals(NameError.DUPLICATE, setup.add("lINA "))
        assertNull(setup.add("نور"))
        assertEquals(listOf("Lina", "نور"), setup.players)
    }

    @Test fun removingAPlayerCanCloseTheModeGate() {
        val setup = party("Lina", "Omar", "Sara")
        val snapshot = setup.snapshot()
        setup.remove("Omar")
        assertFalse(setup.ready)
        assertEquals(listOf("Lina", "Omar", "Sara"), snapshot.players)
        assertThrows(IllegalStateException::class.java) { setup.snapshot() }
    }

    @Test fun mrWhiteRequiresUndercoverAndFourPlayers() {
        val setup = party("Lina", "Omar", "Sara")
        setup.select(GameMode.UNDERCOVER)
        setup.setMrWhite(true)
        assertFalse(setup.includeMrWhite)
        setup.add("Jad")
        setup.setMrWhite(true)
        assertTrue(setup.snapshot().includeMrWhite)
        setup.select(GameMode.CLASSIC)
        setup.setMrWhite(true)
        assertFalse(setup.includeMrWhite)
        setup.select(GameMode.UNDERCOVER)
        setup.setMrWhite(true)
        setup.remove("Jad")
        assertFalse(setup.includeMrWhite)
    }
}
