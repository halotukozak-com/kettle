package dev.kettle.model.intermediate

import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Proves the reusable, NOT-Arrow-specific unsupported-feature registry: [KSourceLocation]'s rendering and
 * validation, every [UnsupportedConstruct] entry carrying a non-blank label and tracking id, and
 * [UnsupportedFeature.render]'s backward-compatible prefix — the guarantee that existing diagnostic string
 * assertions keep passing unchanged.
 */
class UnsupportedFeatureTest {
    @Test
    fun `KSourceLocation toString includes the line number`() {
        assertEquals("Either.kt:488", KSourceLocation(NES("Either.kt"), 488).toString())
    }

    @Test
    fun `KSourceLocation UNKNOWN renders as just the placeholder file name`() {
        assertEquals("<unknown>", KSourceLocation.UNKNOWN.toString())
    }

    @Test
    fun `KSourceLocation rejects a negative line`() {
        assertThrows(IllegalArgumentException::class.java) { KSourceLocation(NES("x"), -1) }
    }

    @Test
    fun `KSourceLocation rejects a blank file name`() {
        assertThrows(IllegalArgumentException::class.java) { KSourceLocation(NES(""), 1) }
    }

    @Test
    fun `every UnsupportedConstruct entry has a non-blank label and trackedAs`() {
        for (construct in UnsupportedConstruct.entries) {
            assertTrue(construct.label.isNotBlank()) { "${construct.name} has a blank label" }
            assertTrue(construct.trackedAs.isNotBlank()) { "${construct.name} has a blank trackedAs" }
        }
    }

    @Test
    fun `render starts with the pre-08-04 backward-compatible prefix`() {
        val feature = UnsupportedFeature(
            construct = UnsupportedConstruct.APPLIED_GENERIC_TYPE,
            declarationKind = NES("function"),
            declarationName = NES("kettle.sample.foo"),
            reason = NES("some reason"),
        )
        assertTrue(feature.render().startsWith("function kettle.sample.foo: some reason"))
    }

    @Test
    fun `render with a real location includes the at-location suffix`() {
        val feature = UnsupportedFeature(
            construct = UnsupportedConstruct.APPLIED_GENERIC_TYPE,
            declarationKind = NES("function"),
            declarationName = NES("kettle.sample.foo"),
            reason = NES("some reason"),
            location = KSourceLocation(NES("Either.kt"), 488),
        )
        assertTrue(feature.render().contains("[at Either.kt:488]"))
    }

    @Test
    fun `render with UNKNOWN location omits the at-location suffix`() {
        val feature = UnsupportedFeature(
            construct = UnsupportedConstruct.OTHER,
            declarationKind = NES("function"),
            declarationName = NES("kettle.sample.foo"),
            reason = NES("some reason"),
        )
        assertFalse(feature.render().contains("[at "))
    }

    @Test
    fun `constructing with a blank declarationKind throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            UnsupportedFeature(UnsupportedConstruct.OTHER, NES(""), NES("kettle.sample.foo"), NES("reason"))
        }
    }

    @Test
    fun `constructing with a blank declarationName throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            UnsupportedFeature(UnsupportedConstruct.OTHER, NES("function"), NES(""), NES("reason"))
        }
    }

    @Test
    fun `constructing with a blank reason throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            UnsupportedFeature(UnsupportedConstruct.OTHER, NES("function"), NES("kettle.sample.foo"), NES(""))
        }
    }
}
