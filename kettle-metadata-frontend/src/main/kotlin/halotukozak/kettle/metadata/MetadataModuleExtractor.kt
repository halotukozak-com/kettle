@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeAliasDecl
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus
import halotukozak.kettle.util.replace
import halotukozak.kettle.util.substring
import halotukozak.kettle.util.substringAfterLast
import halotukozak.kettle.util.toNonEmpty
import halotukozak.kettle.util.toNonEmptyOrNull
import java.nio.file.Path
import kotlin.metadata.ClassName
import kotlin.metadata.KmTypeAlias
import kotlin.metadata.isLocalClassName
import kotlin.metadata.jvm.JvmMetadataVersion
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.visibility

private typealias ParsedClasses = List<Pair<JvmInternalName, KotlinClassFile>>

/** The front-end's public extraction result: the [KModule] plus every located refusal collected along the
 * way -- the module is always usable even when [diagnostics] is non-empty ("skip with warning, never
 * abort"). */
public class MetadataExtractionResult(public val module: KModule, public val diagnostics: List<MetadataDiagnostic>)

/**
 * The `@Metadata` + ASM sibling of `IrModuleExtractor` (kettle-compiler-plugin). Mirrors that file's shape
 * function for function. NO kotlinc is involved anywhere in this class -- `checkFrontendPurity` enforces
 * that.
 *
 * Implements the LOCKED four-step extraction order: (1) enumerate every `.class`
 * entry under [extract]'s `target` root and bucket it by its own `KotlinClassMetadata` subtype, each entry
 * read exactly ONCE through [MetadataReader.read] (the same read gives both the ASM `ClassNode` and the
 * `KotlinClassMetadata`); (2) the classifier resolver ([index]) already exists, built by the CALLER before
 * this call over `target` plus every transitive classpath root -- this class never builds a second one; (3)
 * map each bucket; (4) merge same-file groups and apply [KFileDecl]'s own contract.
 */
public class MetadataModuleExtractor(private val index: ClasspathIndex) {
    /** [target] is one root already present in [index]: a jar, or an exploded directory of `.class` files. */
    internal fun extract(target: Path): MetadataExtractionResult = context(KSourceLocation.UNKNOWN) {
        val diagnostics = MetadataDiagnostics()
        // A pre-pass over `target`'s own entries, BEFORE the main pass below, registering every
        // public, emittable local `typealias` this jar declares -- the jar-locality scoping precondition
        // `MetadataTypeMapper.abbreviationOf` needs to know about BEFORE it maps a single use site.
        val parsed = index.internalNames(target).mapNotNull { internalName ->
            index.bytesOf(internalName)?.let { internalName to MetadataReader.read(it) }
        }
        val localAliases = localAliasesOf(parsed)
        val types = MetadataTypeMapperImpl(index, diagnostics, localAliases, expectActualsOf(parsed, index))
        val members = MetadataMemberExtractor(types, diagnostics)
        val classExtractor = MetadataClassExtractor(index, types, members, diagnostics)

        // A `@Metadata` version newer than Kettle's pinned reader
        // reads leniently (the ONE `readMetadataLenient` call site in `MetadataReader.kt` already produced a
        // usable model) and emits EXACTLY ONE module-level diagnostic per extract() call -- never one per
        // class, never an abort. Global to this call, like `groups`/`groupFor` below.
        var tooNewMvWarned = false

        val groups = LinkedHashMap<FileGroupKey, FileGroup>()

        fun groupFor(packageName: NonEmptyString?, fileName: NonEmptyString): FileGroup =
            groups.getOrPut(FileGroupKey(packageName, fileName)) { FileGroup(packageName, fileName) }

        fun extractMultiFilePart(
            internalName: JvmInternalName,
            fileName: NonEmptyString,
            metadata: KotlinClassMetadata.MultiFileClassPart,
            packageName: NonEmptyString?,
            syntheticMethods: Set<String>,
        ) = context(KSourceLocation(fileName, 0), TypeParameterScope.EMPTY) {
            val facadeInternalName = metadata.facadeClassName
                .takeIf { it.isNotBlank() }
                ?.let(::JvmInternalName)
            // Real Kotlin merges every `@file:JvmMultifileClass` part sharing one `@file:JvmName`
            // facade into ONE logical file at compile time; the parts' own `SourceFile`s
            // deliberately DIFFER (one per multiplatform source set, e.g. `LocalDateTime.kt` vs
            // `LocalDateTimeJvm.kt`), so keying on `SourceFile` split one Kotlin facade into two
            // Scala `$package` objects, and dotc reported `Toplevel definition X is defined in
            // ... and also in ...` whenever both halves declared the same simple name (measured
            // verbatim against real `kotlinx-datetime-jvm:0.8.0`).
            // The key is `@Metadata`'s own `xs` field
            // (`KotlinClassMetadata.MultiFileClassPart.facadeClassName`), which this branch ALREADY
            // read and simply never used as the grouping key -- the authoritative signal. A
            // `<Facade>__<Part>` classfile-name heuristic or a `"Kt"`-suffix strip would be wrong: an
            // explicit `@file:JvmName` can rename either half arbitrarily (`kettle/core/Utils` is this
            // repo's own example).
            // The merge is UNCONDITIONAL rather than collision-triggered: real Kotlin always merges
            // same-facade parts; this repo's own `Utils` pair has disjoint names and must still merge.
            // The resulting `KFileDecl.fileName` is a synthetic string, and that is safe: the ONLY
            // consumer of its shape is `KFileDecl.facadeBaseName`, which uppercases the stem to
            // name the emitted `<Base>$package` module; nothing parses it structurally.
            // Per-member `KSourceLocation` still uses each part's OWN `fileName`: grouping changed,
            // diagnostic location quality did not.
            // The empty-`facadeInternalName` fallback keeps today's `SourceFile` behaviour for
            // malformed/obfuscated metadata rather than collapsing into one bogus group; no new
            // diagnostic type is introduced.
            // The `FileFacade` branch below is deliberately NOT changed: `LocalDate`'s two ordinary
            // `k=2` facades are a different, already-working mechanism.
            val groupKey = multiFileClassPartGroupKey(facadeInternalName, fileName)
            val group = groupFor(packageName, groupKey)
            group.facadeInternalName = facadeInternalName
            group.functions += metadata.kmPackage.functions.mapNotNull {
                members.extractFunction(
                    it,
                    // the facade name is always read from a multi-file class part before this call
                    @Suppress("ForbiddenMethodCall") requireNotNull(facadeInternalName),
                    owner = OwnerFacts.NONE,
                    hostBytes = { index.bytesOf(internalName) },
                    classBytes = index::bytesOf,
                    syntheticMethods = syntheticMethods,
                )
            }
            val extractedProperties = metadata.kmPackage.properties.map {
                val facade =
                    // the facade name is always read from a multi-file class part before this call
                    @Suppress("ForbiddenMethodCall")
                    requireNotNull(facadeInternalName)
                members.extractProperty(it, facade, owner = OwnerFacts.NONE)
            }
            group.properties += extractedProperties.flatMap { it.properties }
            group.functions += extractedProperties.flatMap { it.functions }
            group.typeAliases += types.publicTypeAliases(metadata.kmPackage.typeAliases)
        }

        // Step 1: enumerate + bucket. Every entry under `target` (never a classpath-only root) is read
        // EXACTLY ONCE through MetadataReader.read (`parsed` above, shared with the alias pre-pass) -- the
        // SAME read gives both the ClassNode (AsmClassFacts facts below) and the KotlinClassMetadata (the
        // bucketing `when`). Each guard below returns from this entry's handler to move on to the next.
        fun processEntry(internalName: JvmInternalName, classFile: KotlinClassFile) {
            // Too-new `mv` -> exactly one module-level diagnostic, then fall through to the
            // normal dispatch UNCHANGED (never skip the class for this reason alone -- the lenient read
            // already produced a usable model). `JvmMetadataVersion` is `Comparable`, so no int-array
            // comparison is re-derived here.
            val version = classFile.metadata?.version
            if (version != null && version > JvmMetadataVersion.LATEST_STABLE_SUPPORTED && !tooNewMvWarned) {
                diagnostics.skip(
                    NES("<module>"),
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
                    if (AsmClassFacts.nestingOf(classFile.node) != null) return
                    // Forced by real Arrow's inline `Sequence.kt` zip/etc. helpers: a LOCAL class or
                    // anonymous object (`KmClass.name` starting with '.' -- `ClassName.isLocalClassName()`,
                    // kotlin-metadata-jvm's own documented convention "used by the Kotlin compiler to
                    // prevent lookup of this name in resolution") has an EnclosingMethod-style JVM nesting
                    // shape `AsmClassFacts.nestingOf` does not recognize as a member-class owner link, so it
                    // falls through the guard above -- but it is not a reachable top-level declaration
                    // either (it has no qualifiable name at all) and must be skipped here the same way a
                    // SyntheticClass already is below, never fed to `splitClassName` (which would otherwise
                    // treat the leading '.' as a real path segment and mis-derive a malformed,
                    // `.`-prefixed package name).
                    if (metadata.kmClass.name.isLocalClassName()) return
                    val decl = classExtractor.extractClass(classFile, metadata.kmClass) ?: return
                    val fileName = classFile.node.sourceFile?.toNonEmptyOrNull() ?: run {
                        diagnostics.skip(
                            internalName.toNonEmptyString(),
                            "no SourceFile attribute -- cannot group into a KFileDecl",
                        )
                        return
                    }
                    groupFor(decl.packageName, fileName).classes += decl
                }

                is KotlinClassMetadata.FileFacade -> {
                    val fileName = classFile.node.sourceFile?.toNonEmptyOrNull() ?: run {
                        diagnostics.skip(
                            internalName.toNonEmptyString(),
                            "no SourceFile attribute -- cannot group into a KFileDecl",
                        )
                        return
                    }
                    context(KSourceLocation(fileName, 0), TypeParameterScope.EMPTY) {
                        val group = groupFor(packageNameOf(internalName, classFile), fileName)
                        // The facade class's OWN internal name -- for a plain (non-multifile) file facade, that
                        // is simply this very entry's own internal name.
                        group.facadeInternalName = internalName
                        val syntheticMethods = AsmClassFacts.syntheticMethodsOf(classFile.node)
                        group.functions += metadata.kmPackage.functions.mapNotNull {
                            members.extractFunction(
                                it,
                                internalName,
                                owner = OwnerFacts.NONE,
                                hostBytes = { index.bytesOf(internalName) },
                                classBytes = index::bytesOf,
                                syntheticMethods = syntheticMethods,
                            )
                        }
                        val extractedProperties = metadata.kmPackage.properties.map {
                            members.extractProperty(it, internalName, owner = OwnerFacts.NONE)
                        }
                        group.properties += extractedProperties.flatMap { it.properties }
                        group.functions += extractedProperties.flatMap { it.functions }
                        group.typeAliases += types.publicTypeAliases(metadata.kmPackage.typeAliases)
                    }
                }

                is KotlinClassMetadata.MultiFileClassPart -> {
                    val fileName = classFile.node.sourceFile?.toNonEmptyOrNull() ?: run {
                        diagnostics.skip(
                            internalName.toNonEmptyString(),
                            "no SourceFile attribute -- cannot group into a KFileDecl",
                        )
                        return
                    }
                    extractMultiFilePart(
                        internalName,
                        fileName,
                        metadata,
                        packageNameOf(internalName, classFile),
                        AsmClassFacts.syntheticMethodsOf(classFile.node),
                    )
                }

                is KotlinClassMetadata.MultiFileClassFacade -> {
                    // Contributes ZERO KFileDecls -- it holds only `partClassNames`, already consumed by each
                    // part's own MultiFileClassPart entry (each part carries its OWN `facadeClassName`
                    // back-reference, so nothing here needs to read `partClassNames` at all).
                }

                is KotlinClassMetadata.SyntheticClass -> {
                    // Lambdas, $DefaultImpls, etc. -- not a declaration, skipped silently.
                }

                is KotlinClassMetadata.Unknown ->
                    diagnostics
                        .skip(
                            internalName.toNonEmptyString(),
                            "unrecognized @kotlin.Metadata kind (Blocker B clause 4)",
                        )

                null -> {
                    // No jar-level Java-vs-stripped heuristic is attempted here -- that is a separate job.
                    diagnostics.skip(
                        internalName.toNonEmptyString(),
                        "no @kotlin.Metadata -- stripped, obfuscated or not Kotlin",
                    )
                }
            }
        }
        for ([internalName, classFile] in parsed) processEntry(internalName, classFile)

        // Step 4: merge + KFileDecl's own contract (jvmFacadeInternalName = null when the file declares no
        // top-level function/property) + deterministic ordering.
        val files = groups.values
            .asSequence()
            .map { group ->
                val hasTopLevelMembers = group.functions.isNotEmpty() || group.properties.isNotEmpty()
                KFileDecl(
                    packageName = group.packageName,
                    fileName = group.fileName,
                    classes = group.classes.toList(),
                    topLevelFunctions = group.functions.toList(),
                    topLevelProperties = group.properties.toList(),
                    jvmFacadeInternalName = ifOrNull(hasTopLevelMembers) { group.facadeInternalName },
                    topLevelTypeAliases = group.typeAliases.toList(),
                )
            }.sortedWith(compareBy({ it.packageName }, { it.fileName }))
            .toList()

        return MetadataExtractionResult(KModule(files = files), diagnostics.all)
    }

    /** The Kotlin package of a file facade, which `@file:JvmPackageName` separates from the JVM one. */
    private fun packageNameOf(internalName: JvmInternalName, classFile: KotlinClassFile): NonEmptyString? =
        classFile.node
            .metadataAnnotation()
            ?.value<String>("pn")
            ?.toNonEmptyOrNull()
            ?: internalName.packagePath.replace('/', '.').toNonEmptyOrNull()

    /** The multi-file-facade merge key for a `MultiFileClassPart`'s own shared facade -- `@Metadata`'s own
     * `facadeClassName`, reduced to its simple name + `".kt"` (falling back to this part's own `SourceFile`
     * when [facadeInternalName] is empty/malformed). Shared by the main extraction pass above and
     * [localAliasesOf] below so this synthetic-name derivation lives in exactly one place. */
    private fun multiFileClassPartGroupKey(
        facadeInternalName: JvmInternalName?,
        fallbackFileName: NonEmptyString,
    ): NonEmptyString = if (facadeInternalName == null) fallbackFileName else NES(facadeInternalName.simpleName + ".kt")

    /**
     * The jar-locality pre-pass: every PUBLIC, emittable top-level `typealias` the already parsed target classes [parsed] declare,
     * keyed by its own metadata [ClassName] (e.g. `"kettle/aliasfix/AtomicRef"`, slash-package + bare name --
     * the same spelling [kotlin.metadata.KmClassifier.TypeAlias.name] carries), mapped to the facade base
     * name ([KFileDecl.facadeBaseName]) the alias will land under. "Emittable" here means either the alias is
     * non-generic (`typeParameters.isEmpty()`, the ordinary case) OR its expanded type resolves
     * [MetadataTypeMapperImpl.expandsToPlatformClass] -- a GENERIC platform-class alias (`AtomicRef<T>`) is the
     * one case [abbreviationOf][MetadataTypeMapperImpl] needs to recognize even though `kettle-mapper` separately
     * refuses every generic alias's own DECLARATION downstream; that refusal is orthogonal to recovering its
     * use-site name here. A throwaway [MetadataTypeMapperImpl] (fresh, unshared [MetadataDiagnostics]) computes
     * [MetadataTypeMapperImpl.expandsToPlatformClass] without leaking a diagnostic from this pre-pass -- the real
     * mapper built afterwards re-derives every per-class diagnostic on its own, real pass.
     */
    private fun localAliasesOf(parsed: ParsedClasses): Map<ClassName, NonEmptyString> = buildMap {
        val throwaway = MetadataTypeMapperImpl(index, MetadataDiagnostics())

        fun registerAliasesOf(
            packageName: NonEmptyString?,
            fileName: NonEmptyString?,
            groupKey: NonEmptyString,
            aliases: List<KmTypeAlias>,
        ) {
            if (fileName != null && aliases.isNotEmpty()) {
                val facadeBaseName = KFileDecl(packageName, groupKey).facadeBaseName
                val packageSlash = packageName?.toString()?.replace('.', '/').orEmpty()
                for (alias in aliases) {
                    val emittable = alias.visibility == kotlin.metadata.Visibility.PUBLIC &&
                        (
                            alias.typeParameters.isEmpty() ||
                                with(throwaway) { alias.expandedType.expandsToPlatformClass() }
                        )
                    if (emittable) {
                        val key = if (packageSlash.isEmpty()) alias.name else "$packageSlash/${alias.name}"
                        this[key] = facadeBaseName
                    }
                }
            }
        }

        for ([internalName, classFile] in parsed) {
            val fileName = classFile.node.sourceFile?.toNonEmptyOrNull()
            if (fileName != null) {
                when (val metadata = classFile.metadata) {
                    is KotlinClassMetadata.FileFacade ->
                        registerAliasesOf(
                            packageNameOf(internalName, classFile),
                            fileName,
                            fileName,
                            metadata.kmPackage.typeAliases,
                        )

                    is KotlinClassMetadata.MultiFileClassPart -> {
                        val groupKey = multiFileClassPartGroupKey(
                            metadata.facadeClassName.takeIf { it.isNotBlank() }?.let(::JvmInternalName),
                            fileName,
                        )
                        registerAliasesOf(
                            packageNameOf(internalName, classFile),
                            fileName,
                            groupKey,
                            metadata.kmPackage.typeAliases,
                        )
                    }

                    else -> {}
                }
            }
        }
    }

    /** One reconstructed `KFileDecl`-in-progress, keyed by (packageName, fileName) -- accumulated across
     * possibly-several separate `.class` entries. Two real keying rules apply:
     * ordinary classes and `k=2` file facades key on their own ASM `SourceFile` attribute (e.g. several
     * top-level classes compiled from the same `.kt` file); `k=5` multi-file-class parts key on their SHARED
     * `facadeClassName`'s simple name + `".kt"`, so every part of one `@file:JvmMultifileClass` facade lands
     * in the SAME group regardless of each part's own, differing `SourceFile`. */
    private data class FileGroupKey(val packageName: NonEmptyString?, val fileName: NonEmptyString)

    private class FileGroup(val packageName: NonEmptyString?, val fileName: NonEmptyString) {
        val classes = mutableListOf<KClassDecl>()
        val functions = mutableListOf<KFunctionDecl>()
        val properties = mutableListOf<KPropertyDecl>()
        val typeAliases = mutableListOf<KTypeAliasDecl>()
        var facadeInternalName: JvmInternalName? = null
    }

    companion {
        /** Convenience: index [target] plus [classpath] (transitive resolve-only roots), then extract. */
        public fun extractFrom(target: Path, classpath: List<Path> = []): MetadataExtractionResult {
            val index = ClasspathIndex.of(listOf(target) + classpath)
            return MetadataModuleExtractor(index).extract(target)
        }
    }
}

/** Public top-level `typealias` declarations only, mirroring `IrModuleExtractor`'s
 * `decl.visibility.toKVisibility() == KVisibility.PUBLIC` guard. Forced by real Arrow's OWN generic
 * `typealias EitherNel<A, B> = Either<NonEmptyList<A>, B>` / `typealias IorNel<A, B> = Ior<NonEmptyList<A>, B>`,
 * the first fixture to exercise a GENERIC top-level typealias here, and it surfaced a genuine, previously-unexercised bug: a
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
private fun MetadataTypeMapper.publicTypeAliases(aliases: List<KmTypeAlias>): List<KTypeAliasDecl> = aliases
    .asSequence()
    .filter { it.visibility.toKotlin() == KVisibility.PUBLIC }
    .map { alias ->
        context(TypeParameterScope.EMPTY.push(alias.typeParameters)) {
            KTypeAliasDecl(
                name = NES(alias.name),
                target = alias.expandedType.toKotlin(),
                typeParameterNames = alias.typeParameters.map { it.name },
                location = location,
                expandsToPlatformClass = alias.expandedType.expandsToPlatformClass(),
            )
        }
    }.toList()
