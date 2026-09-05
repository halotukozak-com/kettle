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
import kotlin.metadata.jvm.JvmMetadataVersion
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.visibility

/** The front-end's public extraction result: the [KModule] plus every located refusal collected along the
 * way -- the module is always usable even when [diagnostics] is non-empty ("skip with warning, never
 * abort"). */
data class MetadataExtractionResult(
    val module: KModule,
    val diagnostics: List<MetadataDiagnostic>,
)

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
    fun extract(target: Path): MetadataExtractionResult {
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
        fun groupFor(
            packageName: String,
            fileName: String,
        ): FileGroup = groups.getOrPut(packageName to fileName) { FileGroup(packageName, fileName) }

        // Step 1: enumerate + bucket. Every entry under `target` (never a classpath-only root) is read
        // EXACTLY ONCE through MetadataReader.read -- the SAME read gives both the ClassNode (AsmClassFacts
        // facts below) and the KotlinClassMetadata (the bucketing `when`), satisfying step 4's "same pass
        // over the same already-open bytes" requirement.
        for (internalName in index.internalNames(target)) {
            val bytes = index.bytesOf(internalName) ?: continue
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
                    KSourceLocation.UNKNOWN,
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
                    if (AsmClassFacts.nestingOf(classFile.node) != null) continue
                    val decl = classExtractor.extractClass(classFile, metadata.kmClass) ?: continue
                    val fileName = AsmClassFacts.sourceFileOf(classFile.node)
                    if (fileName.isEmpty()) {
                        diagnostics.skip(internalName, "no SourceFile attribute -- cannot group into a KFileDecl", KSourceLocation.UNKNOWN)
                        continue
                    }
                    groupFor(decl.packageName, fileName).classes += decl
                }
                is KotlinClassMetadata.FileFacade -> {
                    val fileName = AsmClassFacts.sourceFileOf(classFile.node)
                    if (fileName.isEmpty()) {
                        diagnostics.skip(internalName, "no SourceFile attribute -- cannot group into a KFileDecl", KSourceLocation.UNKNOWN)
                        continue
                    }
                    val location = KSourceLocation(fileName, 0)
                    val group = groupFor(packageNameOf(internalName), fileName)
                    // The facade class's OWN internal name -- for a plain (non-multifile) file facade, that
                    // is simply this very entry's own internal name.
                    group.facadeInternalName = internalName
                    group.functions +=
                        metadata.kmPackage.functions.mapNotNull {
                            members.extractFunction(it, internalName, TypeParameterScope.EMPTY, location, owner = OwnerFacts.NONE)
                        }
                    group.properties +=
                        metadata.kmPackage.properties.mapNotNull {
                            members.extractProperty(it, internalName, TypeParameterScope.EMPTY, location, owner = OwnerFacts.NONE)
                        }
                    group.typeAliases += publicTypeAliases(metadata.kmPackage.typeAliases, types, location)
                }
                is KotlinClassMetadata.MultiFileClassPart -> {
                    val fileName = AsmClassFacts.sourceFileOf(classFile.node)
                    if (fileName.isEmpty()) {
                        diagnostics.skip(internalName, "no SourceFile attribute -- cannot group into a KFileDecl", KSourceLocation.UNKNOWN)
                        continue
                    }
                    val location = KSourceLocation(fileName, 0)
                    val facadeInternalName = metadata.facadeClassName
                    // ONE KFileDecl per part -- parts are NEVER merged with each other, each keeping its OWN
                    // SourceFile-derived fileName; only the FACADE's internal name (never the part's own),
                    // is recorded as jvmFacadeInternalName / every member's jvmOwnerInternalName (Audit 1's
                    // facade-vs-part distinction).
                    val group = groupFor(packageNameOf(internalName), fileName)
                    group.facadeInternalName = facadeInternalName
                    group.functions +=
                        metadata.kmPackage.functions.mapNotNull {
                            members.extractFunction(it, facadeInternalName, TypeParameterScope.EMPTY, location, owner = OwnerFacts.NONE)
                        }
                    group.properties +=
                        metadata.kmPackage.properties.mapNotNull {
                            members.extractProperty(it, facadeInternalName, TypeParameterScope.EMPTY, location, owner = OwnerFacts.NONE)
                        }
                    group.typeAliases += publicTypeAliases(metadata.kmPackage.typeAliases, types, location)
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
                    diagnostics.skip(internalName, "unrecognized @kotlin.Metadata kind (Blocker B clause 4)", KSourceLocation.UNKNOWN)
                }
                null -> {
                    // Per §2 clause 4: no jar-level Java-vs-stripped heuristic is attempted here -- that is
                    // explicitly Phase 22 / DJAR-04's job.
                    diagnostics.skip(internalName, "no @kotlin.Metadata -- stripped, obfuscated or not Kotlin", KSourceLocation.UNKNOWN)
                }
            }
        }

        // Step 4: merge + KFileDecl's own contract (jvmFacadeInternalName = "" when the file declares no
        // top-level function/property) + deterministic ordering.
        val files =
            groups.values
                .map { group ->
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
                }
                .sortedWith(compareBy({ it.packageName }, { it.fileName }))

        return MetadataExtractionResult(KModule(files = files), diagnostics.all)
    }

    private fun packageNameOf(internalName: String): String {
        val slash = internalName.lastIndexOf('/')
        return if (slash < 0) "" else internalName.substring(0, slash).replace('/', '.')
    }

    /** One reconstructed `KFileDecl`-in-progress, keyed by (packageName, fileName) -- accumulated across
     * possibly-several separate `.class` entries that all share the same ASM `SourceFile` attribute (e.g.
     * several top-level classes compiled from the same `.kt` file). */
    private class FileGroup(val packageName: String, val fileName: String) {
        val classes = mutableListOf<KClassDecl>()
        val functions = mutableListOf<KFunctionDecl>()
        val properties = mutableListOf<KPropertyDecl>()
        val typeAliases = mutableListOf<KTypeAliasDecl>()
        var facadeInternalName: String = ""
    }

    companion object {
        /** Convenience: index [target] plus [classpath] (transitive resolve-only roots), then extract. */
        fun extractFrom(
            target: Path,
            classpath: List<Path> = emptyList(),
        ): MetadataExtractionResult {
            val index = ClasspathIndex.of(listOf(target) + classpath)
            return MetadataModuleExtractor(index).extract(target)
        }
    }
}

/** Public top-level `typealias` declarations only (TYPEALIAS-01/02's own visibility filter, mirroring
 * `IrModuleExtractor`'s `decl.visibility.toKVisibility() == KVisibility.PUBLIC` guard) -- Phase 20's own
 * fixture set declares none (20-CONTEXT.md), so this path is implemented fully general but UNEXERCISED here. */
private fun publicTypeAliases(
    aliases: List<kotlin.metadata.KmTypeAlias>,
    types: MetadataTypeMapper,
    location: KSourceLocation,
): List<KTypeAliasDecl> =
    aliases
        .filter { types.toKVisibility(it.visibility) == KVisibility.PUBLIC }
        .map { alias ->
            KTypeAliasDecl(
                name = alias.name,
                target = types.toKTypeRef(alias.expandedType, TypeParameterScope.EMPTY, location),
                typeParameterNames = alias.typeParameters.map { it.name },
                location = location,
            )
        }
