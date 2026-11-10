# Phase 126 deferred items

Similar nesting shapes observed outside the sites CALLBACK-01..05 cited, not changed.

## (a) `ClassFileFacts.read(classBytes)`'s own anonymous `ClassVisitor`

`kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFileFacts.kt`'s `read(classBytes: ByteArray)` still
holds one anonymous `object : ClassVisitor(Opcodes.ASM9)` with 3 overrides (`visit`, `visitMethod`,
`visitField`). It was not cited by CALLBACK-01, which names `referencesFrom` only. Each override body is a
single assignment or a single `methods +=`/`fields +=` call, with no nested visitor returned from any of
them -- a flatter shape than `referencesFrom`'s original double-visitor nesting was. 126-01's own summary
recorded this as a deliberate deferral ("Left `ClassFileFacts.read`'s own 3-override anonymous
`ClassVisitor` untouched -- it is not cited by CALLBACK-01/02, and the plan records it as a deferred
observation for Plan 05"). Candidate for a later readability pass (e.g. Phase 128's comment/semantic-helper
sweep), or leave as is -- 3 overrides in one anonymous object is not itself the "double nested anonymous
visitor" shape CALLBACK-01 targeted.

## (b) `KotlinJarClassifier.carriesKotlinMetadata`'s own `ZipFile.use{}`/`.any{}`/`use{}` nesting

`kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt`'s
`carriesKotlinMetadata(jar: File)` nests `ZipFile(jar).use { zip -> zip.entries().asSequence().filter {
... }.any { entry -> zip.getInputStream(entry).use { it.readBytes() } ... } }` -- the same 3-level
`use{}`/`use{}`/`any{}` shape CALLBACK-03 removed from `isKotlinRuntimeJar`. Not cited by CALLBACK-03, which
names `isKotlinRuntimeJar` only. 126-02's own summary recorded this as a deliberate deferral ("Left
`carriesKotlinMetadata`'s own `use{}`/`any{}`/`use{}` shape untouched -- out of scope per plan's decisions
section, no requirement cites it (deferred observation tracked by Plan 05)"). A future pass could apply the
same named-predicate-per-signal split CALLBACK-03 used, though `carriesKotlinMetadata` has only one signal
(not two `||`-joined ones), so the win is smaller -- mainly extracting the inner `.filter{}.any{ ... use{}
}` body into a named `hasKotlinMetadataMarker(zip)` helper.

No other out-of-scope similar-nesting site was flagged by 126-01..04's own summaries or decisions sections
beyond (a) and (b) above.
