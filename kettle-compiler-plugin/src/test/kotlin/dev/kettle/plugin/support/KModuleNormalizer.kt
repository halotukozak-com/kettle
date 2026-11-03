@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.plugin.support

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KClassShape
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.util.Name

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Normalizes two `KModule` trees so the ONLY differences that survive are genuine fidelity divergences
 * between the IR front-end (`IrModuleExtractor`, the ORACLE) and the metadata front-end
 * (`MetadataModuleExtractor`). Every normalization below is justified by a specific, measured
 * divergence -- do not add one without a concrete justification.
 */
object KModuleNormalizer {
    /**
     * `KSourceLocation.line` -> 0 on BOTH sides: `@Metadata`
     * carries no source positions at all; `line = 0` is a legal value (`KSourceLocation.init{}` only
     * requires `line >= 0`) and already renders as the bare file name.
     *
     * `KFunctionDecl.jvmMethodName`/`KPropertyDecl.jvmGetterName`/`.jvmFieldName` -> null on BOTH sides:
     * these JVM-ABI facts are deliberately scoped to
     * the metadata path only -- `IrModuleExtractor` never computes them, by design, not by omission -- so
     * this differential harness (which compares the IR oracle against the metadata path) must neutralize
     * this KNOWN, DELIBERATE asymmetry the same way it already tolerates the location-line one, rather than
     * reporting it as a spurious fidelity divergence.
     *
     * Deterministic ordering: `KModule.files` sorted by `(packageName, fileName)`; within a file `classes`
     * by `simpleName`, `topLevelFunctions` by `(name, valueParameters.size)`, `topLevelProperties` by
     * `name`, `topLevelTypeAliases` by `name`; within a class `superInterfaces` by `dottedName`, `functions`
     * by `(name, valueParameters.size)`, `properties` by `name`, `nested` by `simpleName`,
     * `secondaryConstructors` by `params.size`. Deliberately NOT sorted anywhere: `primaryConstructorParams`,
     * `valueParameters`, `typeParameters`, `enumEntries` -- their order IS semantic (componentN order /
     * ordinal / declaration-site variance position).
     */
    fun normalize(module: KModule): KModule = KModule(
        files = module.files.map(::normalizeFile).sortedWith(
            compareBy({
                it.packageName?.toString()
            }, { it.fileName.toString() }),
        ),
    )

    private fun normalizeFile(file: KFileDecl): KFileDecl = file.copy(
        classes = file.classes.map(::normalizeClass).sortedBy { it.simpleName.toString() },
        topLevelFunctions = file.topLevelFunctions.map(::normalizeFunction).sortedWith(
            compareBy(
                {
                    it.name.toString()
                },
                { it.valueParameters.size },
            ),
        ),
        topLevelProperties = file.topLevelProperties.map(::normalizeProperty).sortedBy { it.name.toString() },
        topLevelTypeAliases = file.topLevelTypeAliases.map(::normalizeTypeAlias).sortedBy { it.name.toString() },
    )

    private fun normalizeClass(decl: KClassDecl): KClassDecl = decl.copy(
        // Only the metadata path reads class-file attributes; the IR path never populates this field.
        shape = decl.shape.withoutPermittedSubclasses(),
        superInterfaces = decl.superInterfaces.sortedBy { it.dottedName },
        functions = decl.functions.map(::normalizeFunction).sortedWith(
            compareBy(
                {
                    it.name.toString()
                },
                { it.valueParameters.size },
            ),
        ),
        properties = decl.properties.map(::normalizeProperty).sortedBy { it.name.toString() },
        // `primaryConstructorParams`/`enumEntries` are NOT touched here -- see this object's own KDoc.
        nested = decl.nested.map(::normalizeClass).sortedBy { it.simpleName.toString() },
        secondaryConstructors = decl.secondaryConstructors
            .map {
                it.copy(location = it.location.zeroLine())
            }.sortedBy { it.params.size },
        location = decl.location.zeroLine(),
    )

    private fun KClassShape.withoutPermittedSubclasses(): KClassShape = when (this) {
        is KPlainClass -> copy(permittedSubclasses = [])
        is KInterface -> copy(permittedSubclasses = [])
        else -> this
    }

    private fun normalizeFunction(fn: KFunctionDecl): KFunctionDecl =
        fn.copy(location = fn.location.zeroLine(), jvmMethodName = null)

    private fun normalizeProperty(prop: KPropertyDecl): KPropertyDecl =
        prop.copy(location = prop.location.zeroLine(), jvmGetterName = null, jvmFieldName = null)

    private fun normalizeTypeAlias(alias: KTypeAliasDecl): KTypeAliasDecl =
        alias.copy(location = alias.location.zeroLine())

    private fun KSourceLocation.zeroLine(): KSourceLocation = copy(line = 0)

    /**
     * A human-readable, construct-attributed diff: e.g. "kettle.core.Shapes.kt.Point.sum: returnType
     * kotlin.Int vs kotlin.Long". Walks both [normalize]-d trees POSITIONALLY -- both sides are two
     * extractions of the SAME compile, so after [normalize]'s deterministic ordering every matching pair of
     * constructs sits at the same index. This is what lets a single perturbed field surface as exactly ONE
     * line, never a cascade of spurious "present in actual only" noise for its unperturbed neighbours.
     */
    fun describe(expected: KModule, actual: KModule): List<String> {
        val e = normalize(expected)
        val a = normalize(actual)
        if (e.files.size != a.files.size) {
            return ["KModule.files: ${e.files.size} files vs ${a.files.size} files"]
        }
        return e.files.zip(a.files).flatMap { [ef, af] -> describeFile(ef, af) }
    }

    private fun fileLabel(f: KFileDecl): String =
        if (f.packageName == null) f.fileName.toString() else "${f.packageName}.${f.fileName}"

    private fun describeFile(e: KFileDecl, a: KFileDecl): List<String> {
        val label = fileLabel(e)
        val diffs = mutableListOf<String>()
        if (e.packageName != a.packageName) diffs += "$label: packageName ${e.packageName} vs ${a.packageName}"
        if (e.fileName != a.fileName) diffs += "$label: fileName ${e.fileName} vs ${a.fileName}"
        if (e.jvmFacadeInternalName != a.jvmFacadeInternalName) {
            diffs += "$label: jvmFacadeInternalName ${e.jvmFacadeInternalName} vs ${a.jvmFacadeInternalName}"
        }
        diffs += describeClasses(label, e.classes, a.classes)
        diffs += describeFunctions(label, e.topLevelFunctions, a.topLevelFunctions)
        diffs += describeProperties(label, e.topLevelProperties, a.topLevelProperties)
        diffs += describeTypeAliases(label, e.topLevelTypeAliases, a.topLevelTypeAliases)
        return diffs
    }

    private fun describeClasses(
        label: String,
        expected: List<KClassDecl>,
        actual: List<KClassDecl>,
    ): List<String> {
        if (expected.size != actual.size) return ["$label: ${expected.size} classes vs ${actual.size} classes"]
        return expected.zip(actual).flatMap { [ec, ac] -> describeClass(label, ec, ac) }
    }

    private fun describeClass(
        label: String,
        e: KClassDecl,
        a: KClassDecl,
    ): List<String> {
        val classLabel = "$label.${e.simpleName}"
        val diffs = mutableListOf<String>()
        diffs += diffFieldLists(classLabel, classFields(e), classFields(a))
        if (e.superInterfaces.map { it.dottedName } != a.superInterfaces.map { it.dottedName }) {
            diffs += "$classLabel: superInterfaces ${e.superInterfaces} vs ${a.superInterfaces}"
        }
        diffs += describeFunctions(classLabel, e.functions, a.functions)
        diffs += describeProperties(classLabel, e.properties, a.properties)
        diffs += describeClasses(classLabel, e.nested, a.nested)
        return diffs
    }

    private fun describeFunctions(
        label: String,
        expected: List<KFunctionDecl>,
        actual: List<KFunctionDecl>,
    ): List<String> {
        if (expected.size != actual.size) {
            return ["$label: ${expected.size} functions vs ${actual.size} functions"]
        }
        return expected.zip(actual).flatMap { [ef, af] ->
            diffFieldLists("$label.${ef.name}", functionFields(ef), functionFields(af))
        }
    }

    private fun describeProperties(
        label: String,
        expected: List<KPropertyDecl>,
        actual: List<KPropertyDecl>,
    ): List<String> {
        if (expected.size != actual.size) {
            return ["$label: ${expected.size} properties vs ${actual.size} properties"]
        }
        return expected.zip(actual).flatMap { [ep, ap] ->
            diffFieldLists("$label.${ep.name}", propertyFields(ep), propertyFields(ap))
        }
    }

    private fun describeTypeAliases(
        label: String,
        expected: List<KTypeAliasDecl>,
        actual: List<KTypeAliasDecl>,
    ): List<String> {
        if (expected.size != actual.size) {
            return ["$label: ${expected.size} typealiases vs ${actual.size} typealiases"]
        }
        return expected.zip(actual).flatMap { [et, at] ->
            diffFieldLists("$label.${et.name}", typeAliasFields(et), typeAliasFields(at))
        }
    }

    private fun diffFieldLists(
        label: String,
        expected: List<Pair<String, Any?>>,
        actual: List<Pair<String, Any?>>,
    ): List<String> = expected.indices.mapNotNull { i ->
        val [name, ev] = expected[i]
        val av = actual[i].second
        ifOrNull(ev != av) { "$label: $name $ev vs $av" }
    }

    // Deliberately EXCLUDES `functions`/`properties`/`nested`/`superInterfaces` -- those are recursed into
    // separately by `describeClass` so a divergence inside one of them is attributed to THAT construct, not
    // reported as a whole-class blob diff.
    private fun classFields(c: KClassDecl): List<Pair<String, Any?>> = [
        "simpleName" to c.simpleName,
        "kind" to c.kind,
        "typeParameters" to c.typeParameters,
        "superClass" to c.superClass,
        "isData" to c.isData,
        "primaryConstructorParams" to c.primaryConstructorParams,
        "enumEntries" to c.enumEntries,
        "isSealed" to c.isSealed,
        "sealedSubclasses" to c.sealedSubclasses,
        "isCompanion" to c.isCompanion,
        "isAbstract" to c.isAbstract,
        "visibility" to c.visibility,
        "isValueClass" to c.isValueClass,
        "isInner" to c.isInner,
        "isOuterGeneric" to c.isOuterGeneric,
        "secondaryConstructors" to c.secondaryConstructors,
    ]

    private fun functionFields(fn: KFunctionDecl): List<Pair<String, Any?>> = [
        "name" to fn.name,
        "returnType" to fn.returnType,
        "typeParameters" to fn.typeParameters,
        "valueParameters" to fn.valueParameters,
        "extensionReceiver" to fn.extensionReceiver,
        "contextParameters" to fn.contextParameters,
        "hasParameterClause" to fn.hasParameterClause,
        "isAbstract" to fn.isAbstract,
        "visibility" to fn.visibility,
        "skippedParameterKinds" to fn.skippedParameterKinds,
        "jvmOwnerInternalName" to fn.jvmOwnerInternalName,
        "isOperator" to fn.isOperator,
        "isSuspend" to fn.isSuspend,
    ]

    private fun propertyFields(p: KPropertyDecl): List<Pair<String, Any?>> = [
        "name" to p.name,
        "type" to p.type,
        "isMutable" to p.isMutable,
        "isAbstract" to p.isAbstract,
        "visibility" to p.visibility,
        "jvmOwnerInternalName" to p.jvmOwnerInternalName,
    ]

    private fun typeAliasFields(t: KTypeAliasDecl): List<Pair<String, Any?>> = [
        "name" to t.name,
        "target" to t.target,
        "typeParameterNames" to t.typeParameterNames,
    ]
}

/**
 * Self-test for [KModuleNormalizer] -- kept in this file (not `DifferentialEquivalenceTest`) so that class's
 * own test count stays exactly 4 (its own acceptance criterion, EXTRACT-05).
 */
class KModuleNormalizerTest {
    private fun point(line: Int = 1) = KClassDecl(
        packageName = Name("kettle.core"),
        simpleName = Name("Point"),
        shape = KPlainClass(),
        superClass = KTypeRef(packageName = Name("kotlin"), simpleName = Name("Any")),
        functions = [
            KFunctionDecl(
                name = Name("sum"),
                returnType = KTypeRef(packageName = Name("kotlin"), simpleName = Name("Int")),
                location = KSourceLocation(Name("Shapes.kt"), line),
            ),
        ],
        properties = [
            KPropertyDecl(name = Name("y"), type = KTypeRef.INT),
            KPropertyDecl(name = Name("x"), type = KTypeRef.INT),
        ],
        location = KSourceLocation(Name("Shapes.kt"), line),
    )

    private fun moduleOf(vararg classes: KClassDecl) = KModule(
        files = [KFileDecl(packageName = Name("kettle.core"), fileName = Name("Shapes.kt"), classes = classes.toList())],
    )

    @Test
    fun `normalizing the same KModule twice yields equal results`() {
        val module = moduleOf(point())
        assertEquals(KModuleNormalizer.normalize(module), KModuleNormalizer.normalize(module))
    }

    @Test
    fun `two KModules differing only in declaration order normalize to equal values`() {
        val greeter = KClassDecl(packageName = Name("kettle.core"), simpleName = Name("Greeter"), shape = KInterface())
        val a = moduleOf(point(), greeter)
        val b = moduleOf(greeter, point().copy(properties = point().properties.reversed()))
        assertEquals(KModuleNormalizer.normalize(a), KModuleNormalizer.normalize(b))
    }

    @Test
    fun `two KModules differing only in KSourceLocation-line normalize to equal values with no reported divergence`() {
        val a = moduleOf(point(line = 1))
        val b = moduleOf(point(line = 42))
        assertEquals(KModuleNormalizer.normalize(a), KModuleNormalizer.normalize(b))
        val diff = KModuleNormalizer.describe(a, b)
        assertTrue(diff.isEmpty(), "expected no divergence, got: $diff")
    }
}
