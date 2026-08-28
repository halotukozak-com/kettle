package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ScalaVersionsTest {
    @Test
    fun `3_3_8 lacks SIP-54 -- the current LTS floor is genuinely below the 3_4 gate`() {
        assertFalse(
            ScalaVersions.atLeast("3.3.8", 3, 4),
            "3.3.8 must NOT clear a 3.4 floor -- it is the documented pre-SIP-54 LTS version",
        )
    }

    @Test
    fun `3_4_0 is the exact boundary and clears the 3_4 gate`() {
        assertTrue(
            ScalaVersions.atLeast("3.4.0", 3, 4),
            "3.4.0 must clear a 3.4 floor -- it is the exact boundary version",
        )
    }

    @Test
    fun `3_3_9 is a patch bump inside 3_3_x and never crosses the floor`() {
        assertFalse(
            ScalaVersions.atLeast("3.3.9", 3, 4),
            "3.3.9 must NOT clear a 3.4 floor -- a patch bump inside 3.3.x never crosses a minor-version gate",
        )
    }

    @Test
    fun `3_8_4 -- today's Next matrix leg -- clears the 3_4 gate`() {
        assertTrue(
            ScalaVersions.atLeast("3.8.4", 3, 4),
            "3.8.4 must clear a 3.4 floor -- it is today's Next matrix leg",
        )
    }

    @Test
    fun `3_10_0 clears a 3_4 floor -- the two-digit-minor trap a lexicographic comparison gets wrong`() {
        assertTrue(
            ScalaVersions.atLeast("3.10.0", 3, 4),
            "3.10.0 must clear a 3.4 floor -- lexicographic comparison would get this wrong " +
                "(\"3.10.0\" < \"3.4.0\" as strings), which is exactly why this comparison must be numeric",
        )
    }

    @Test
    fun `3_9_0 clears a 3_9 floor -- RELEASES_md names 3_9 as the next LTS line`() {
        assertTrue(
            ScalaVersions.atLeast("3.9.0", 3, 9),
            "3.9.0 must clear a 3.9 floor -- this project will actually bump its LTS floor to this version",
        )
    }

    @Test
    fun `4_0_0 always clears a 3_x floor -- a major bump always clears a minor gate`() {
        assertTrue(
            ScalaVersions.atLeast("4.0.0", 3, 4),
            "4.0.0 must clear a 3.4 floor -- a major-version bump always clears a lower major's minor gate",
        )
    }

    @Test
    fun `3_7_0-RC1 does not throw and compares on its numeric prefix`() {
        assertTrue(
            ScalaVersions.atLeast("3.7.0-RC1", 3, 4),
            "3.7.0-RC1 must clear a 3.4 floor -- a real Scala release-candidate string must not throw and " +
                "must compare on its numeric major.minor prefix",
        )
    }

    @Test
    fun `parse returns the major minor pair for a well-formed version`() {
        assertEquals(3 to 3, ScalaVersions.parse("3.3.8"), "parse(\"3.3.8\") must return 3 to 3")
    }

    @Test
    fun `parse throws IllegalArgumentException naming the offending string for a malformed version`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) { ScalaVersions.parse("garbage") }
        assertTrue(
            exception.message?.contains("garbage") == true,
            "exception message must name the offending string 'garbage', was: ${exception.message}",
        )
    }
}
