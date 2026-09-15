package dev.kettle.metadata

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KVisibility
import java.nio.file.Path
import kotlin.metadata.isLocalClassName
import kotlin.metadata.jvm.JvmMetadataVersion
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.visibility

/** The front-end's public extraction result: the [KModule] plus every located refusal collected along the
 * way -- the module is always usable even when [diagnostics] is non-empty ("skip with warning, never
 * abort"). */
data class MetadataExtractionResult(val module: KModule, val diagnostics: List<MetadataDiagnostic>)

/**
 * The `@Metadata` + ASM sibling of `IrModuleExtractor` (kettle-compiler-plugin). Mirrors that file's shape
 * function for function; every field's source is `19-SPIKE-VERDICT.md` §4's per-field table. NO kotlinc is
 * involved anywhere in this class -- `checkFrontendPurity` enforces that.
 *
 * Implements the LOCKED four-step extraction order (`19-SPIKE-VERDICT.md` §8): (1) enumerate every `.class`
 * entry under [extract]'s `target` root and bucket it by its own `KotlinClassMetadata` subtype, each entry
 * read exactly ONCE through [MetadataReader.read] (the same read gives both the ASM `ClassNode` and the
 * `KotlinClassMetadata`); (2) the classifier resolver ([index]) already exists, built by the CALLER before
 * this call over `target` plus every transitive classpath root -- this class never builds a second one; (3)
 * map each bucket; (4) merge same-file groups and apply [KFileDecl]'s own contract.
 */
class MetadataModuleExtractor(private val index: ClasspathIndex) {
    /** [target] is one root already present in [index]: a jar, or an exploded directory of `.class` files. */
    fun extract(target: Path): MetadataExtractionResult = context(KSourceLocation.UNKNOWN) {
        val diagnostics = MetadataDiagnostics()
        val types = MetadataTypeMapper(index, diagnostics)
        val members = MetadataMemberExtractor(types, diagnostics)
        val classExtractor = MetadataClassExtractor(index, types, members, diagnostics)

        // EXTRACT-04 (`19-SPIKE-VERDICT.md` §2): a `@Metadata` version newer than Kettle's pinned reader
        // reads leniently (the ONE `readMetadataLenient` call site in `MetadataReader.kt` already produced a
        // usable model) and emits EXACTLY ONE module-level diagnostic per extract() call -- never one per
        // class, never an abort. Global to this call, like `groups`/`groupFor` below.
        var tooNewMvWarned = false

        val groups = LinkedHashMap<Pair<String, String>, FileGroup>()

        fun groupFor(packageName: String, fileName: String): FileGroup =
            groups.getOrPut(packageName to fileName) { FileGroup(packageName, fileName) }

        // Step 1: enumerate + bucket. Every entry under `target` (never a classpath-only root) is read
        // EXACTLY ONCE through MetadataReader.read -- the SAME read gives both the ClassNode (AsmClassFacts
        // facts below) and the KotlinClassMetadata (the bucketing `when`), satisfying step 4's "same pass
        // over the same already-open bytes" requirement. Recursion over `remaining` (tail call per entry)
        // stands in for the earlier imperative `for` + `continue` loop -- each guard below recurses straight
        // to the next entry instead of `continue`ing past the rest of the body.
        tailrec fun processEntries(remaining: List<String>) {
            if (remaining.isEmpty()) return
            val internalName = remaining.first()
            val rest = remaining.drop(1)

            val bytes = index.bytesOf(internalName) ?: return processEntries(rest)
            val classFile = MetadataReader.read(bytes)

            // EXTRACT-04: too-new `mv` -> exactly one module-level diagnostic, then fall through to the
            // normal dispatch UNCHANGED (never skip the class for this reason alone -- the lenient read
            // already produced a usable model). `JvmMetadataVersion` is `Comparable`, so no int-array
            // comparison is re-derived here.
            val version = classFile.metadata?.version
            if (version != null && version > JvmMetadataVersion.LATEST_STABLE_SUPPORTED && !tooNewMvWarned) {
                diagnostics.skip(
                    "<module>",
                    "compiled with a Kotlin metadata version ($version) newer than Kettle's pinned reader " +
                        "(${JvmMetadataVersion.LATEST_STABLE_SUPPORTED}); some declarations may be incomplete",
                )
                tooNewMvWarned = true
            }

            // Step 2: the resolver already exists (it is `index`, built before this call) -- nothing here
            // builds a second one; every cross-class lookup below goes through the SAME `index`.
            // Step 3: map, per bucket.
            when (val metadata = classFile.metadata) {
                is KotlinClassMetadata.Class -> {
                    // A NESTED class (including a companion, e.g. Widget$Companion) is reached exclusively
                    // through its owner's `nestedClasses` recursion (MetadataClassExtractor) -- skip it here
                    // so it is never ALSO surfaced as a spurious top-level file member.
                    if (AsmClassFacts.nestingOf(classFile.node) != null) return processEntries(rest)
                    // Phase 24 / 24-02 (CVALID-01, forced by real Arrow's inline `Sequence.kt` zip/etc.
                    // helpers): a LOCAL class or anonymous object (`KmClass.name` starting with '.' --
                    // `ClassName.isLocalClassName()`, kotlin-metadata-jvm's own documented convention "used
                    // by the Kotlin compiler to prevent lookup of this name in resolution") has an
                    // EnclosingMethod-style JVM nesting shape `AsmClassFacts.nestingOf` does not recognize as
                    // a member-class owner link, so it falls through the guard above -- but it is not a
                    // reachable top-level declaration either (it has no qualifiable name at all) and must be
                    // skipped here the same way a SyntheticClass already is below, never fed to
                    // `splitClassName` (which would otherwise treat the leading '.' as a real path segment
                    // and mis-derive a malformed, `.`-prefixed package name -- see `24-02-SUMMARY.md`).
                    if (metadata.kmClass.name.isLocalClassName()) return processEntries(rest)
                    val decl = classExtractor.extractClass(classFile, metadata.kmClass) ?: return processEntries(rest)
                    val fileName = AsmClassFacts.sourceFileOf(classFile.node)
                    if (fileName.isEmpty()) {
                        diagnostics.skip(internalName, "no SourceFile attribute -- cannot group into a KFileDecl")
                        return processEntries(rest)
                    }
                    groupFor(decl.packageName, fileName).classes += decl
                }

                is KotlinClassMetadata.FileFacade -> {
                    val fileName = AsmClassFacts.sourceFileOf(classFile.node)
                    if (fileName.isEmpty()) {
                        diagnostics.skip(internalName, "no SourceFile attribute -- cannot group into a KFileDecl")
                        return processEntries(rest)
                    }
                    context(KSourceLocation(fileName, 0), TypeParameterScope.EMPTY) {
                        val group = groupFor(packageNameOf(internalName), fileName)
                        // The facade class's OWN internal name -- for a plain (non-multifile) file facade, that
                        // is simply this very entry's own internal name.
                        group.facadeInternalName = internalName
                        group.functions += metadata.kmPackage.functions.mapNotNull {
                            members.extractFunction(it, internalName, owner = OwnerFacts.NONE)
                        }
                        group.properties += metadata.kmPackage.properties.mapNotNull {
                            members.extractProperty(it, internalName, owner = OwnerFacts.NONE)
                        }
                        group.typeAliases += publicTypeAliases(metadata.kmPackage.typeAliases, types)
                    }
                }

                is KotlinClassMetadata.MultiFileClassPart -> {
                    val fileName = AsmClassFacts.sourceFileOf(classFile.node)
                    if (fileName.isEmpty()) {
                        diagnostics.skip(internalName, "no SourceFile attribute -- cannot group into a KFileDecl")
                        return processEntries(rest)
                    }
                    context(KSourceLocation(fileName, 0), TypeParameterScope.EMPTY) {
                        val facadeInternalName = metadata.facadeClassName
                        // MULTIFILE-01 (Phase 33): real Kotlin merges every `@file:JvmMultifileClass` part sharing
                        // one `@file:JvmName` facade into ONE logical file at compile time; the parts' own
                        // `SourceFile`s deliberately DIFFER (one per multiplatform source set, e.g.
                        // `LocalDateTime.kt` vs `LocalDateTimeJvm.kt`), so keying on `SourceFile` split one Kotlin
                        // facade into two Scala `$package` objects, and dotc reported `Toplevel definition X is
                        // defined in ... and also in ...` whenever both halves declared the same simple name
                        // (measured verbatim against real `kotlinx-datetime-jvm:0.8.0`, `33-GROUND-TRUTH.md`).
                        // The key is `@Metadata`'s own `xs` field
                        // (`KotlinClassMetadata.MultiFileClassPart.facadeClassName`), which this branch ALREADY
                        // read and simply never used as the grouping key -- the authoritative signal. A
                        // `<Facade>__<Part>` classfile-name heuristic or a `"Kt"`-suffix strip would be wrong: an
                        // explicit `@file:JvmName` can rename either half arbitrarily (`kettle/core/Utils` is this
                        // repo's own example).
                        // The merge is UNCONDITIONAL rather than collision-triggered: real Kotlin always merges
                        // same-facade parts; the Phase-20 `Utils` pair has disjoint names and must still merge.
                        // The resulting `KFileDecl.fileName` is a synthetic string, and that is safe: the ONLY
                        // consumer of its shape is `KFileDecl.facadeBaseName`
                        // (`kettle-model/.../KotlinDecls.kt:499`), which uppercases the stem to name the emitted
                        // `<Base>$package` module; nothing parses it structurally.
                        // Per-member `KSourceLocation` still uses each part's OWN `fileName`: grouping changed,
                        // diagnostic location quality did not.
                        // The empty-`facadeInternalName` fallback keeps today's `SourceFile` behaviour for
                        // malformed/obfuscated metadata rather than collapsing into one bogus group; no new
                        // diagnostic type is introduced.
                        // The `FileFacade` branch above is deliberately NOT changed (33-RESEARCH.md Pitfall 3:
                        // `LocalDate`'s two ordinary `k=2` facades are a different, already-working mechanism).
                        val groupKey = if (facadeInternalName.isEmpty()) {
                            fileName
                        } else {
                            facadeInternalName.substringAfterLast(
                                '/',
                            ) + ".kt"
                        }
                        val group = groupFor(packageNameOf(internalName), groupKey)
                        group.facadeInternalName = facadeInternalName
                        group.functions += metadata.kmPackage.functions.mapNotNull {
                            members.extractFunction(it, facadeInternalName, owner = OwnerFacts.NONE)
                        }
                        group.properties += metadata.kmPackage.properties.mapNotNull {
                            members.extractProperty(it, facadeInternalName, owner = OwnerFacts.NONE)
                        }
                        group.typeAliases += publicTypeAliases(metadata.kmPackage.typeAliases, types)
                    }
                }

                is KotlinClassMetadata.MultiFileClassFacade -> {
                    // Contributes ZERO KFileDecls -- it holds only `partClassNames`, already consumed by each
                    // part's own MultiFileClassPart entry (each part carries its OWN `facadeClassName`
                    // back-reference, so nothing here needs to read `partClassNames` at all).
                }

                is KotlinClassMetadata.SyntheticClass -> {
                    // Lambdas, $DefaultImpls, etc. -- not a declaration, skipped silently.
                }

                is KotlinClassMetadata.Unknown -> {
                    diagnostics.skip(internalName, "unrecognized @kotlin.Metadata kind (Blocker B clause 4)")
                }

                null -> {
                    // Per §2 clause 4: no jar-level Java-vs-stripped heuristic is attempted here -- that is
                    // explicitly Phase 22 / DJAR-04's job.
                    diagnostics.skip(internalName, "no @kotlin.Metadata -- stripped, obfuscated or not Kotlin")
                }
            }

            processEntries(rest)
        }
        processEntries(index.internalNames(target))

        // Step 4: merge + KFileDecl's own contract (jvmFacadeInternalName = "" when the file declares no
        // top-level function/property) + deterministic ordering.
        val files = groups.values.asSequence().map { group ->
            val hasTopLevelMembers = group.functions.isNotEmpty() || group.properties.isNotEmpty()
            KFileDecl(
                packageName = group.packageName,
                fileName = group.fileName,
                classes = group.classes.toList(),
                topLevelFunctions = group.functions.toList(),
                topLevelProperties = group.properties.toList(),
                jvmFacadeInternalName = if (hasTopLevelMembers) group.facadeInternalName else "",
                topLevelTypeAliases = group.typeAliases.toList(),
            )
        }.sortedWith(compareBy({ it.packageName }, { it.fileName })).toList()

        return MetadataExtractionResult(KModule(files = files), diagnostics.all)
    }

    private fun packageNameOf(internalName: String): String {
        val slash = internalName.lastIndexOf('/')
        return if (slash < 0) "" else internalName.substring(0, slash).replace('/', '.')
    }

    /** One reconstructed `KFileDecl`-in-progress, keyed by (packageName, fileName) -- accumulated across
     * possibly-several separate `.class` entries. Two real keying rules apply (MULTIFILE-01, Phase 33):
     * ordinary classes and `k=2` file facades key on their own ASM `SourceFile` attribute (e.g. several
     * top-level classes compiled from the same `.kt` file); `k=5` multi-file-class parts key on their SHARED
     * `facadeClassName`'s simple name + `".kt"`, so every part of one `@file:JvmMultifileClass` facade lands
     * in the SAME group regardless of each part's own, differing `SourceFile`. */
    private class FileGroup(val packageName: String, val fileName: String) {
        val classes = mutableListOf<KClassDecl>()
        val functions = mutableListOf<KFunctionDecl>()
        val properties = mutableListOf<KPropertyDecl>()
        val typeAliases = mutableListOf<KTypeAliasDecl>()
        var facadeInternalName: String = ""
    }

    companion object {
        /** Convenience: index [target] plus [classpath] (transitive resolve-only roots), then extract. */
        fun extractFrom(target: Path, classpath: List<Path> = emptyList()): MetadataExtractionResult {
            val index = ClasspathIndex.of(listOf(target) + classpath)
            return MetadataModuleExtractor(index).extract(target)
        }
    }
}

/** Public top-level `typealias` declarations only (TYPEALIAS-01/02's own visibility filter, mirroring
 * `IrModuleExtractor`'s `decl.visibility.toKVisibility() == KVisibility.PUBLIC` guard) -- Phase 20's own
 * fixture set declares none (20-CONTEXT.md), so this path was implemented fully general but UNEXERCISED
 * there. Phase 24 / 24-02 (CVALID-01, forced by real Arrow's OWN generic `typealias EitherNel<A, B> =
 * Either<NonEmptyList<A>, B>` / `typealias IorNel<A, B> = Ior<NonEmptyList<A>, B>`) is the first fixture to
 * exercise a GENERIC top-level typealias here, and it surfaced a genuine, previously-unexercised bug: a
 * generic alias's own `expandedType` references ITS OWN declared type parameters by numeric id (exactly
 * like a class's or function's own type parameters, `TypeParameterScope`'s whole reason for existing), but
 * this call mapped it against `TypeParameterScope.EMPTY` regardless -- spuriously diagnosing "no enclosing
 * scope frame declares this id" for every one of the alias's own type parameters. Fixed by pushing
 * [kotlin.metadata.KmTypeAlias.typeParameters] onto a fresh scope first, mirroring every other
 * type-parameter-owning declaration in this front-end (class/function). This does NOT change the SEPARATE,
 * correct, already-existing `kettle-mapper` refusal of a generic type alias (LAMBDAtpt not yet measured,
 * `KotlinToScala3Mapper`'s own diagnostic) -- that refusal is keyed off `typeParameterNames.isNotEmpty()`
 * and fires exactly as before; only the front-end's OWN spurious diagnostic is gone. */

context(location: KSourceLocation)
private fun publicTypeAliases(
    aliases: List<kotlin.metadata.KmTypeAlias>,
    types: MetadataTypeMapper,
): List<KTypeAliasDecl> = types.run {
    aliases
        .asSequence()
        .filter { it.visibility.toKotlin() == KVisibility.PUBLIC }
        .map { alias ->
            with(TypeParameterScope.EMPTY.push(alias.typeParameters)) {
                KTypeAliasDecl(
                    name = alias.name,
                    target = alias.expandedType.toKotlin(),
                    typeParameterNames = alias.typeParameters.map { it.name },
                    location = location,
                )
            }
        }
        .toList()
}
