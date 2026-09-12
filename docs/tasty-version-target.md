# TASTY version target

Kettle emits **TASTY 28.3-0**.

## What that means

Every `.tasty` file Kettle produces carries `majorVersion = 28`, `minorVersion = 3`,
`experimentalVersion = 0` in its header, and a tooling string identifying Kettle rather than a Scala release. The
constants live in
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyVersionTarget.kt`.

## Why 28.3-0

28.3-0 is the TASTY version stamped by **Scala 3.3.8**, the current Scala 3 LTS floor and the lower leg of Kettle's CI
matrix. As of Scala 3.9.0's release (2026-09-03, itself an LTS line), the upper leg of that matrix is also an LTS
release stamping 28.9-0 — so "LTS floor" now means "the older of two LTS lines", not "the only LTS line". TASTY's
minor-version scheme is backward compatible: a compiler reads any file whose minor version is less than or equal to
its own. Emitting the floor therefore maximises the range of downstream `scalac` versions that can consume Kettle
output.

Measured, not assumed: a 28.3-0 file produced by Kettle compiles clean under `-Werror` with both scalac 3.3.8 and scalac 3.9.0.
`TastyHeaderVersionTest` and `MinimalClassRoundTripTest` keep both legs honest on every CI run. (Measured against
the real 3.9.0 oracle in `.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-02-emitter-sweep-scala-3.9.0.txt`
— both named tests pass on the current upper leg, not merely inherited from the prior leg's own measurement.)

## The trap this avoids

`kettle-tasty-emitter` depends on `org.scala-lang:tasty-core_3:3.8.4` for buffer, tag and hash primitives. That
artifact's own `TastyFormat.MajorVersion()` / `MinorVersion()` constants report **28.8-0** — its own build version, not
Kettle's target. Writing those constants into the header would silently raise the floor and break every consumer older
than Scala 3.8, with a
"TASTy signature has changed since compilation" style error far from the cause.

`TastyVersionTarget` therefore hardcodes the triple, and
`TastyHeaderVersionTest.the emitted version does not follow tasty-core's own version` asserts the two still differ.
Reusing `tasty-core`'s *tag* constants (`TEMPLATE`, `TYPEDEF`, ...) is safe: TASTY's compatibility contract requires tag
values and meanings to stay stable across minor versions.

## Changing the target

Raising the floor is a deliberate, breaking decision. To do it:

1. Update `MAJOR` / `MINOR` / `EXPERIMENTAL` and `TOOLING` in `TastyVersionTarget.kt`.
2. Update the expected values in
   `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyHeaderVersionTest.kt`.
3. Update `kettleScalaLtsVersion` in `gradle.properties` (the CI matrix's lower leg is generated from it) to the Scala version that stamps the
   new triple.
4. Confirm every tag the pickler writes existed at the new minor version — `TastyFormat.scala` in
   `scala/scala3` carries per-tag introduction comments.
5. Update this document.

Only raise the floor when a required TASTY feature genuinely does not exist at 28.3.
