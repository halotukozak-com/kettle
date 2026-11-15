# TASTy AST dump fixtures

Each subfolder here is one test, discovered and run by `TastyDumpFixtureFactoryTest` via
`TastyDumpFixtureRunner`. Replaces a hand-written structural assertion
(`node.child(TastyFormat.VALDEF())!!...hasFlag(...)` checks) with a plain golden-dump diff against
`AstDecoder.render`'s own indented text rendering -- the same discipline real dotc/scalac's own test suites
use for AST-shape regression tests.

A folder contains:

- `setup.properties` -- required keys:
    - `sourceKind`: `scala` or `kotlin-derived`.
        - `scala`: the folder's one `*.scala` file is compiled through `ScalaOracle.compile` (a real, in-process
          dotc) -- the "ground truth" shape, proving what real scalac itself emits for a given construct.
        - `kotlin-derived`: an already Gradle-compiled plain-Kotlin fixture jar is derived through the real
          production `DerivedJarAssembler` -- proving what KETTLE emits for a given Kotlin construct.
    - `tastyEntry`: for `scala`, the compiled `.tasty`'s path relative to the compiler's own output dir (e.g.
      `kettle/ref/Box.tasty`); for `kotlin-derived`, the derived jar's internal zip entry name.
    - `kotlin-derived` only: `library` (resolves to either a single `kettle.<library>.jar` system property, or
      a `kettle.<library>.files` list -- when it's a list, also set `mainJar` to pick the `plainJar` by exact
      filename; every other resolved file becomes a classpath sibling).
    - `description` (free text) -- what this fixture proves. Shown in the test's own display name and
      printed in diagnostics.
    - `sources` (optional, `sourceKind=scala` only): a comma-separated compile ORDER, required only when the
      folder has more than one `*.scala` file. Each stage compiles with every earlier stage's own output dir
      added to the classpath, so a later file can reference an earlier one as a genuinely separate compilation
      unit -- the shape a real cross-file/cross-package name-based reference needs, which one combined compile
      can't produce. `tastyEntry` is then looked up across every stage's output dir, searching from the LAST
      stage backwards.
- For `sourceKind=scala`: one `*.scala` file per compile stage (one file total unless `sources` orders more
  than one) -- the real Scala 3 source (s), compiled as-is.
- `expected.check` -- the EXACT, full text of `AstDecoder.render(astsSectionBytes, names)` (trimmed), e.g.:
  ```
  TYPEDEF(169) len=123 name="Box"
    TEMPLATE(174) len=98
      VALDEF(172) len=12 name="x"
        MUTABLE(0)
        ...
  ```
  For `sourceKind=scala`, an optional `expected.scala-<major>.<minor>.check` (same format) replaces it when the
  oracle runs that Scala 3 line, because the golden is what that scalac pickles.
  Never hand-write this -- run the fixture once, copy the REAL printed `actual dump:` from the test's own
  `println` output (visible in the JUnit report / console), and paste that verbatim. Never guess the dump.

Add a new fixture by adding a new folder; no Kotlin test code or Gradle wiring is needed for `sourceKind=scala`
at all, and none beyond an already-resolved `kettle.<library>.*` property for `sourceKind=kotlin-derived`.
