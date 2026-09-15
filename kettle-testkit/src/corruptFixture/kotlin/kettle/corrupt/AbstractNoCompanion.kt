package kettle.corrupt

/**
 * The MINIMAL synthetic reproduction of a shape found in real `okhttp3.WebSocketListener` — an abstract
 * class with NO companion object and NO sibling top-level declaration in its own file.
 *
 * Why this exact shape matters: `Scala3TreePickler.pickleClass` writes
 * `TYPEDEF(name, TEMPLATE(members), flags, annotations)` with the `ABSTRACT` modifier byte LAST in
 * `flags` and no annotations to follow it; `pickle(unit)` wraps that in
 * `PACKAGE(prefix, classPart, objectPart)` with an EMPTY `objectPart` when there is no companion object.
 * So this class's `ABSTRACT` byte ends up the last byte of the ASTs section — and, without padding, the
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
