package halotukozak.kettle.mapper

import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.intermediate.UnsupportedFeature
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort
import halotukozak.kettle.util.toNonEmpty

/**
 * One Scala 3 source unit plus what the emitter needs to know about its class files.
 *
 * [kettleMustCreateRootClassFile] is true only for the `<FileBase>$package` facade: kotlinc emits
 * `TopsKt.class` and never `Tops$package.class`, so Kettle has to author that carrier itself. For every
 * other unit kotlinc produces a class file whose name already matches [Scala3SourceUnit.rootName], which
 * the emitter patches with the TASTY attribute rather than replacing.
 */
public data class MappedUnit(val unit: Scala3SourceUnit, val kettleMustCreateRootClassFile: Boolean)

/**
 * Everything one Kotlin module maps to, plus every declaration that could not be mapped.
 *
 * [unsupported] exists so an unsupported declaration is DIAGNOSABLE — a category, a declaration
 * identity, a source location, and a reason — rather than a bare string. The compiler plugin reports each
 * rendered line as a warning. Non-public declarations are omitted without a diagnostic: they are
 * intentionally not part of the exported API surface.
 */
public class MappedModule(public val units: List<MappedUnit>, public val unsupported: List<UnsupportedFeature>) {
    /** Backward-compatible rendered diagnostics; existing callers read this and are unaffected. */
    public val diagnostics: List<String> get() = unsupported.map { it.render() }
}

/** Fresh [KotlinToScala3Mapper] instance per call -- [KotlinToScala3Mapper.unsupported]/
 * [KotlinToScala3Mapper.topLevelDeclsByFullName] are per-mapping-run state, never shared across calls or
 * callers. */
public fun KModule.mapped(features: KettleFeatures = KettleFeatures.DEFAULT): MappedModule =
    with(KotlinToScala3Mapper(features)) { this@mapped.mapModule() }

/**
 * Turns the language-neutral [KModule] the IR extractor produces into the [Scala3SourceUnit] values the
 * TASTY pickler consumes. This is the seam the pipeline's module boundary is built around.
 *
 * Kotlin's and Scala 3's shapes are close enough at this feature tier that most of this is structural
 * re-labelling; the real work is the variance flag, the class/trait/object split, companion renaming, the
 * `$package` facade, and refusing anything `Scala3TreePickler` cannot pickle. Nothing here knows about
 * Kotlin IR or about TASTY tag numbers.
 *
 * Data classes and enum classes are where the work stops being relabelling: [CaseClassSynthesis] invents
 * the Scala 3 case-class member set (`copy`/`equals`/`hashCode`/`productN`/`unapply`/...) fresh from a data
 * class's primary-constructor parameters, and [EnumSynthesis] invents the enum root/companion shape
 * (`@Child` annotations, case vals, `values`/`valueOf`/`fromOrdinal`/`ordinal`, `Mirror.Sum`) fresh from an
 * enum class's entries — Kotlin's own synthetic members are never reused.
 *
 * [SealedHierarchySynthesis] is applied uniformly to a sealed root AND to an intermediate sealed node (no
 * root-detection anywhere): a Kotlin sealed class/interface maps to a Scala 3 `sealed trait`/`sealed
 * abstract class` carrying one `@Child` per direct subclass, UNLESS any subclass cannot itself be emitted
 * — nested inside another class body, or otherwise unrepresentable — in which case the hierarchy is
 * emitted as an ordinary open type with a diagnostic, rather than risk a Scala 3 consumer trusting a
 * false-safe exhaustive `match`.
 *
 * Every refusal is recorded through [refuse] as a categorised, located [UnsupportedFeature] rather than a
 * free-text string — the reusable, NOT-Arrow-specific "skip with warning, never abort the module" registry.
 * Behaviour is unchanged: `mapNotNull`-and-continue is still what skips one declaration and lets the rest
 * of the module emit; this only makes WHY diagnosable.
 */
public class KotlinToScala3Mapper(internal val features: KettleFeatures = KettleFeatures.DEFAULT) {
    companion {
        /**
         * Operator alias table: Kotlin `operator` function name -> the Scala 3 method name a caller needs
         * to invoke via operator/indexing syntax. Measured by javap (real kotlinc 2.4.0): the compiled JVM
         * method name for an `operator fun` is ALWAYS the plain Kotlin name (`plus`, `get`, `invoke`, ...) --
         * `operator` never mangles the bytecode name. Scala 3 instead dispatches purely on the METHOD NAME:
         * a SYMBOLIC name (`+`, `-`, ...) for infix/prefix operator syntax, or the fixed names `apply`/
         * `update` for indexing/call syntax (`a(i)`, `a(i) = v`, `a(x)`). Unary operators use Scala's own
         * `unary_X` convention, distinct from infix `X`.
         */
        internal val OPERATOR_ALIAS_MAP: Map<NonEmptyString, NonEmptyString> = listOf(
            "plus" to "+",
            "minus" to "-",
            "times" to "*",
            "div" to "/",
            "rem" to "%",
            "unaryPlus" to "unary_+",
            "unaryMinus" to "unary_-",
            "not" to "unary_!",
            "get" to "apply",
            "invoke" to "apply",
            "set" to "update",
        ).associate { [key, value] -> NES(key) to NES(value) }

        /** The Scala value types that erase to a JVM primitive; an `Array` of one is a JVM primitive array. */
        internal val SCALA_PRIMITIVE_NAMES: Set<NonEmptyString> = [
            "Int", "Long", "Short", "Byte", "Boolean", "Char", "Float", "Double", "Unit",
        ].map { NES(it) }.toSet()

        /**
         * Caps the omittable-subset overloads synthesized per function or constructor at either
         * enumeration site. Over the cap, the shipped trailing-suffix-plus-single-drop set is kept
         * unchanged, so a pathological signature never gains new overloads or new diagnostics.
         */
        internal const val MAX_DEFAULT_SUBSET_CANDIDATES: Int = 64
    }

    internal val unsupported: MutableList<UnsupportedFeature> = []

    /** Dot-qualified Kotlin names (`pkg.Widget.Companion.Row`) of the declarations hosted for a Kotlin companion as
     * `Companion$Row` on the outer object; a reference to one names the hosted class directly, since the derived
     * companion handle is a class and cannot serve as a type prefix. */
    internal val companionHostedNames: MutableSet<NonEmptyString> = []

    /** Dot-qualified names (e.g. `"pkg.Outer.E"`) of nested `object`/`enum class` declarations whose own
     * mapping failed and so were never hosted. Consulted by [refuseAndAbortIfUnrepresentable] so any OTHER
     * declaration referencing such a nested type is refused too, instead of silently carrying a dangling
     * reference to a type that was never written anywhere. */
    internal val refusedNestedTypeNames: MutableSet<NonEmptyString> = []

    /** Dot-qualified Kotlin names (e.g. `"pkg.Outer.State.Closed"`) of nested classes and objects that were
     * hosted successfully so far. A sealed class declared inside another class may list a child only when that
     * child is in this set, so a `@Child` never points at a declaration that was not emitted. */
    internal val hostedNestedNames: MutableSet<NonEmptyString> = []

    /** Whether [child] is top-level or a nested declaration already hosted by this mapper. */
    internal fun isEmittableChild(child: KSealedSubclass): Boolean =
        child.isTopLevel || child.type.dottedName in hostedNestedNames

    /** Every top-level class in the module being mapped, keyed by [KClassDecl.fullName] — built once per
     * [mapModule] call so [sealedChildMappingFailureReason] can look up a sealed subclass's own declaration,
     * which may live in a different file than its sealed parent. */
    internal var topLevelDeclsByFullName: Map<NonEmptyString, KClassDecl> = emptyMap()

    /** The qualified name of every top-level function and property in the module being mapped. A class sharing one
     * keeps a companion module, since the member is re-homed into it. */
    internal var topLevelMemberNames: Set<NonEmptyString> = emptySet()

    context(location: KSourceLocation)
    internal fun refuse(
        construct: UnsupportedConstruct,
        kind: String,
        fullName: NonEmptyString,
        reason: String?,
    ): Nothing? {
        if (reason != null) {
            unsupported += UnsupportedFeature(construct, kind.toNonEmpty(), fullName, reason.toNonEmpty(), location)
        }
        return null
    }

    context(_: BreakContext, location: KSourceLocation)
    internal fun refuseAndAbort(
        construct: UnsupportedConstruct,
        kind: String,
        fullName: NonEmptyString,
        reason: String,
    ): Nothing {
        unsupported += UnsupportedFeature(construct, kind.toNonEmpty(), fullName, reason.toNonEmpty(), location)
        abort()
    }

    context(_: BreakContext, location: KSourceLocation)
    internal fun refuseAndAbortIfUnrepresentable(
        ref: KTypeRef,
        kind: String,
        fullName: NonEmptyString,
        genericValueClassBridged: Boolean = false,
        direct: Boolean = true,
    ) {
        when (val info = Scala3TypeMapping.unrepresentableInfo(ref, genericValueClassBridged, direct)) {
            is Scala3TypeMapping.UnrepresentableInfo -> refuseAndAbort(info.construct, kind, fullName, info.reason)

            else -> {
                if (ref.dottedName in refusedNestedTypeNames) {
                    refuseAndAbort(
                        UnsupportedConstruct.NESTED_TYPE_REFERENCE,
                        kind,
                        fullName,
                        "references ${ref.dottedName}, a nested enum class/object Kettle already refused as not " +
                            "representable; the reference cannot be emitted either",
                    )
                }
            }
        }
    }
}
