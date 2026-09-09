package kettle.corrupt

/**
 * Phase 30 / CORRUPT-01: the MINIMAL synthetic reproduction of the shape 30-RESEARCH.md root-caused in
 * real `okhttp3.WebSocketListener` — an abstract class with NO companion object and NO sibling top-level
 * declaration in its own file.
 *
 * Why this exact shape matters (30-RESEARCH.md § "Real Root-Cause Investigation Log" step 8):
 * `Scala3TreePickler.pickleClass` writes `TYPEDEF(name, TEMPLATE(members), flags, annotations)` with the
 * `ABSTRACT` modifier byte LAST in `flags` and no annotations to follow it; `pickle(unit)` wraps that in
 * `PACKAGE(prefix, classPart, objectPart)` with an EMPTY `objectPart` when there is no companion object.
 * So this class's `ABSTRACT` byte is the last byte of the ASTs section — and, before Phase 30's fix, the
 * literal last byte of the whole `.tasty` file, which is exactly what dotc's
 * `TreeUnpickler.readModifiers` ABSTRACT-case one-byte lookahead reads past.
 *
 * DO NOT add a companion object, a second top-level declaration, or an annotation to this file.
 * `CorruptedClassfileFixtureTest`'s own shape-guard test asserts the reproduction still holds and will
 * fail loudly if this file is edited into a different shape.
 */
abstract class AbstractNoCompanion {
    open fun describe(): String = "abstract-no-companion"
}
