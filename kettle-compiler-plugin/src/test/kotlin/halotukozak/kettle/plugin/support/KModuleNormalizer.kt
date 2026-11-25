@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.plugin.support

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeAliasDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asExtension
import halotukozak.kettle.util.dot
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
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
            compareBy({ it.packageName }, { it.fileName }),
        ),
    )

    private fun normalizeFile(file: KFileDecl): KFileDecl = file.copy(
        classes = file.classes.map { it.normalizeClass() }.sortedBy { it.simpleName },
        topLevelFunctions = file.topLevelFunctions.map(::normalizeFunction).sortedWith(
            compareBy({ it.name }, { it.valueParameters.size }),
        ),
        topLevelProperties = file.topLevelProperties.map(::normalizeProperty).sortedBy { it.name },
        topLevelTypeAliases = file.topLevelTypeAliases.map(::normalizeTypeAlias).sortedBy { it.name },
    )

    private val normalizeClassFunction = DeepRecursiveFunction<KClassDecl, KClassDecl> { decl ->
        decl.copy(
            // Only the metadata path reads class-file attributes; the IR path never populates this field.
            shape = decl.shape.withoutPermittedSubclasses(),
            superInterfaces = decl.superInterfaces.sortedBy { it.dottedName },
            functions = decl.functions
                .map(::normalizeFunction)
                .sortedWith(compareBy({ it.name }, { it.valueParameters.size })),
            properties = decl.properties.map(::normalizeProperty).sortedBy { it.name },
            // `primaryConstructorParams`/`enumEntries` are NOT touched here -- see this object's own KDoc.
            nested = decl.nested.map { callRecursive(it) }.sortedBy { it.simpleName },
            secondaryConstructors = decl.secondaryConstructors
                .map {
                    it.copy(location = it.location.zeroLine())
                }.sortedBy { it.params.size },
            location = decl.location.zeroLine(),
        )
    }

    private val normalizeClass: KClassDecl.() -> KClassDecl = normalizeClassFunction.asExtension()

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

    private fun fileLabel(f: KFileDecl) = f.packageName.let { if (it == null) f.fileName else it dot f.fileName }

    private fun describeFile(e: KFileDecl, a: KFileDecl): List<String> = buildList {
        val label = fileLabel(e)
        if (e.packageName != a.packageName) this += "$label: packageName ${e.packageName} vs ${a.packageName}"
        if (e.fileName != a.fileName) this += "$label: fileName ${e.fileName} vs ${a.fileName}"
        if (e.jvmFacadeInternalName != a.jvmFacadeInternalName) {
            this += "$label: jvmFacadeInternalName ${e.jvmFacadeInternalName} vs ${a.jvmFacadeInternalName}"
        }
        this += describeClasses(label, e.classes, a.classes)
        this += describeFunctions(label, e.topLevelFunctions, a.topLevelFunctions)
        this += describeProperties(label, e.topLevelProperties, a.topLevelProperties)
        this += describeTypeAliases(label, e.topLevelTypeAliases, a.topLevelTypeAliases)
    }

    private fun describeClasses(
        label: NonEmptyString,
        expected: List<KClassDecl>,
        actual: List<KClassDecl>,
    ): List<String> = if (expected.size != actual.size) {
        ["$label: ${expected.size} classes vs ${actual.size} classes"]
    } else {
        expected.zip(actual).flatMap { [ec, ac] -> describeClass(label, ec, ac) }
    }

    private fun describeClass(
        label: NonEmptyString,
        e: KClassDecl,
        a: KClassDecl,
    ): List<String> = buildList {
        val classLabel = label dot e.simpleName
        this += diffFieldLists(classLabel, classFields(e), classFields(a))
        if (e.superInterfaces.map { it.dottedName } != a.superInterfaces.map { it.dottedName }) {
            this += "$classLabel: superInterfaces ${e.superInterfaces} vs ${a.superInterfaces}"
        }
        this += describeFunctions(classLabel, e.functions, a.functions)
        this += describeProperties(classLabel, e.properties, a.properties)
        this += describeClasses(classLabel, e.nested, a.nested)
    }

    private fun describeFunctions(
        label: NonEmptyString,
        expected: List<KFunctionDecl>,
        actual: List<KFunctionDecl>,
    ): List<String> = if (expected.size != actual.size) {
        ["$label: ${expected.size} functions vs ${actual.size} functions"]
    } else {
        expected.zip(actual).flatMap { [ef, af] ->
            diffFieldLists(label dot ef.name, functionFields(ef), functionFields(af))
        }
    }

    private fun describeProperties(
        label: NonEmptyString,
        expected: List<KPropertyDecl>,
        actual: List<KPropertyDecl>,
    ): List<String> = if (expected.size != actual.size) {
        ["$label: ${expected.size} properties vs ${actual.size} properties"]
    } else {
        expected.zip(actual).flatMap { [ep, ap] ->
            diffFieldLists(label dot ep.name, propertyFields(ep), propertyFields(ap))
        }
    }

    private fun describeTypeAliases(
        label: NonEmptyString,
        expected: List<KTypeAliasDecl>,
        actual: List<KTypeAliasDecl>,
    ): List<String> = if (expected.size != actual.size) {
        ["$label: ${expected.size} typealiases vs ${actual.size} typealiases"]
    } else {
        expected.zip(actual).flatMap { [et, at] ->
            diffFieldLists(label dot et.name, typeAliasFields(et), typeAliasFields(at))
        }
    }

    private fun diffFieldLists(
        label: NonEmptyString,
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
 * own test count stays exactly 4 (its own acceptance criterion).
 */
class KModuleNormalizerTest {
    private fun point(line: Int = 1) = KClassDecl(
        packageName = NES("kettle.core"),
        simpleName = NES("Point"),
        shape = KPlainClass(),
        superClass = KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any")),
        functions = [
            KFunctionDecl(
                name = NES("sum"),
                returnType = KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int")),
                location = KSourceLocation(NES("Shapes.kt"), line),
            ),
        ],
        properties = [
            KPropertyDecl(name = NES("y"), type = KTypeRef.INT),
            KPropertyDecl(name = NES("x"), type = KTypeRef.INT),
        ],
        location = KSourceLocation(NES("Shapes.kt"), line),
    )

    private fun moduleOf(vararg classes: KClassDecl) = KModule(
        files = [KFileDecl(packageName = NES("kettle.core"), fileName = NES("Shapes.kt"), classes = classes.toList())],
    )

    @Test
    fun `normalizing the same KModule twice yields equal results`() {
        val module = moduleOf(point())
        KModuleNormalizer.normalize(module) shouldEqual KModuleNormalizer.normalize(module)
    }

    @Test
    fun `two KModules differing only in declaration order normalize to equal values`() {
        val greeter = KClassDecl(packageName = NES("kettle.core"), simpleName = NES("Greeter"), shape = KInterface())
        val a = moduleOf(point(), greeter)
        val b = moduleOf(greeter, point().copy(properties = point().properties.reversed()))
        KModuleNormalizer.normalize(b) shouldEqual KModuleNormalizer.normalize(a)
    }

    @Test
    fun `two KModules differing only in KSourceLocation-line normalize to equal values with no reported divergence`() {
        val a = moduleOf(point(line = 1))
        val b = moduleOf(point(line = 42))
        KModuleNormalizer.normalize(b) shouldEqual KModuleNormalizer.normalize(a)
        val diff = KModuleNormalizer.describe(a, b)
        diff.shouldBeEmpty()
    }
}
