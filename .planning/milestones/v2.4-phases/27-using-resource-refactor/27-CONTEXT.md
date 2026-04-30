# Phase 27: Using.resource Refactor - Context

**Gathered:** 2026-04-28 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Replace 12 `try { ... } finally x.close()` resource-management sites with `scala.util.Using.resource`. Java try-with-resources semantics — handles suppressed close() exceptions correctly. Pure refactor, no behavior change.

</domain>

<decisions>
## Implementation Decisions

### Single plan
- 27-01: per-file group commits + verify.

### Sites (12 total across 6 files)
- `MetadataReader.scala:53,56` — InputStream + JarFile
- `InlineDecompiler.scala:92,94` — same
- `BytecodeVerifier.scala:59,61` — same
- `DataClassGenerator.scala:42,45` — same
- `GeneratorMain.scala:267` — PrintWriter
- `SealedClassGenerator.scala:44,63,87` — InputStream nested in JarFile

### Pattern

```scala
// Before
val jar = new java.util.jar.JarFile(path)
try
  val entries = jar.entries()
  while entries.hasMoreElements do
    val entry = entries.nextElement().nn
    val is = jar.getInputStream(entry).nn
    try
      // use is
    finally is.close()
finally jar.close()

// After
import scala.util.Using

Using.resource(new java.util.jar.JarFile(path)): jar =>
  val entries = jar.entries()
  while entries.hasMoreElements do
    val entry = entries.nextElement().nn
    Using.resource(jar.getInputStream(entry).nn): is =>
      // use is
```

### Import strategy
- Add `import scala.util.Using` at top of each file. Concise.

### Per-file commits
1. MetadataReader
2. InlineDecompiler
3. BytecodeVerifier
4. DataClassGenerator
5. GeneratorMain (PrintWriter)
6. SealedClassGenerator

6 atomic commits + 1 SUMMARY = 7 commits.

### Run scalafmt before each commit. Run tests after each.

### Claude's Discretion
- Whether nested resource for SealedClassGenerator's 3 sites consolidates into one Using.resources tuple — usually keep as nested for clarity.

</decisions>

<code_context>
## Existing Code Insights

### Files
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala`
- `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala`
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala`
- `plugin/src/main/scala/kotlininterop/DataClassGenerator.scala`
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala`
- `plugin/src/main/scala/kotlininterop/SealedClassGenerator.scala`

`scala.util.Using` is in Scala stdlib — no dependency change.

</code_context>

<specifics>
## Specific Ideas

`Using.resource` shape:
```scala
Using.resource(resource): r =>
  // use r
```

Alternative `Using(...)` returns `Try[T]` — NOT what we want. Use `Using.resource` for direct value return.

</specifics>

<deferred>
## Deferred Ideas

None.

</deferred>
