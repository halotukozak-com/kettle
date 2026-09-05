package kettle.mrjar

/**
 * DJAR-04 (MRJAR half): a deliberately PLAIN class -- NOT a `data class` -- so its compiled bytecode
 * carries no Kettle-synthesized companion / case-class surface. [codeLength] is an ordinary Kotlin
 * method, compiled to a plain `public` JVM method in the raw kotlinc bytecode, so a Scala 3 consumer
 * calls it directly with NO Kettle runtime-backing forwarder -- keeping the assembler's versioned-copy
 * handling (22-06) scoped to the TASTY attribute alone (22-RESEARCH.md Open Question 2: "keep the MRJAR
 * fixture to a PLAIN class ... to bound this to the TASTY-attribute patch only").
 *
 * The toy multi-release jar built from this fixture duplicates this class's compiled `.class` bytes
 * byte-for-byte into `META-INF/versions/9/kettle/mrjar/Coupon.class` (API-identical by construction --
 * Pitfall 4), and declares `Multi-Release: true`. On this project's JDK 21 toolchain the versioned copy
 * is the one a real JVM actually loads.
 *
 * Plain-kotlinc, no Kettle plugin, no `dev.kettle` dependency -- `MrjarFixtureHygieneTest` asserts that.
 */
class Coupon(val code: String) {
    fun codeLength(): Int = code.length
}
