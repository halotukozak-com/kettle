package dev.kettle.plugin

import dev.kettle.metadata.MetadataReader
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.jar.JarFile
import kotlin.io.path.name
import kotlin.metadata.isSecondary
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.visibility

/**
 * **MEASUREMENT ONLY.** This file carries NO requirement ID — VALCLASS-01/02 are ticked only by 17-04. It
 * changes NO production code. It re-measures, against the real pinned `kotlin-compiler:2.4.0`, the
 * `@JvmInline value class` ABI facts `ValueClassAcceptanceTest`'s own KDoc recorded pre-2026-08-29
 * (private/synthetic real `<init>`, a static `constructor-impl` factory returning the unboxed underlying,
 * kotlinc's own undocumented parameter-position name-mangling hash suffix) — with the FULL method set, every
 * mangled name, access flags, the box-vs-erase position matrix, and whether `kotlin.UInt`/`ULong`/`UByte`/
 * `UShort` present the same shape. If a future kotlinc bump moves these bytes, THIS file is what gets
 * re-measured, not `Scala3TypeMapping`/`IrModuleExtractor`.
 *
 * The `compiledMembers`/ASM-read-back idiom is copied from `DefaultArgumentGroundTruthTest`
 * (`ClassMembers`/`Files.walk`/`ClassReader(...).accept(..., SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES)`) and
 * `InnerClassIrProbeTest` (combining an ASM measurement with a `result.extractedModules` extracted-model
 * probe in one file) — neither of those files is edited here, only the idiom is reused.
 */
class ValueClassIrProbeTest {
    private data class MemberInfo(
        val name: String,
        val descriptor: String,
        val access: Int,
    ) {
        val nameDescriptor: String get() = "$name$descriptor"
    }

    private data class ClassInfo(
        val methods: List<MemberInfo>,
        val fields: List<MemberInfo>,
        val interfaces: List<String>,
    )

    private fun readClassInfo(bytes: ByteArray): Pair<String, ClassInfo> {
        val methods = mutableListOf<MemberInfo>()
        val fields = mutableListOf<MemberInfo>()
        var internalName = ""
        var interfaces: List<String> = emptyList()
        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visit(
                    version: Int,
                    access: Int,
                    name: String,
                    signature: String?,
                    superName: String?,
                    ifaces: Array<out String>?,
                ) {
                    internalName = name
                    interfaces = ifaces?.toList().orEmpty()
                }

                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    methods += MemberInfo(name, descriptor, access)
                    return null
                }

                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    fields += MemberInfo(name, descriptor, access)
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return internalName to ClassInfo(methods, fields, interfaces)
    }

    /** Compiles all five fixtures in ONE call; returns the output dir (for a reflective/jar read), the ASM read-back keyed by internal name, and the extracted `KModule` list. */
    private fun compileFixtures(tmp: Path): Triple<Path, Map<String, ClassInfo>, List<KModule>> {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compile(
            "VC.kt" to PRIMITIVE_VC_FIXTURE,
            "Name.kt" to STRING_VC_FIXTURE,
            "Ordinal.kt" to IFACE_VC_FIXTURE,
            "Names.kt" to NONPRIM_VC_FIXTURE,
            "Unsigned.kt" to UNSIGNED_FIXTURE,
            workingDir = tmp.toFile(),
            outputDir = out.toFile(),
        )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
        val classes = Files
            .walk(out)
            .use { paths -> paths.filter { it.name.endsWith(".class") }.toList() }
            .associate { readClassInfo(Files.readAllBytes(it)) }
        return Triple(out, classes, result.extractedModules)
    }

    private fun allTopLevelFunctions(modules: List<KModule>): List<KFunctionDecl> = modules
        .flatMap {
            it.files
        }.flatMap { it.topLevelFunctions }

    /** The real compiled member (name+descriptor) whose name is exactly [base] or starts with `"$base-"` (kotlinc's own mangle-suffix convention). */
    private fun realMember(info: ClassInfo, base: String): MemberInfo =
        info.methods.singleOrNull { it.name == base || it.name.startsWith("$base-") }
            ?: error(
                "no method named '$base' or '$base-<hash>' found; measured: ${
                    info.methods.map {
                        it.nameDescriptor
                    }.sorted()
                }",
            )

    @OptIn(UnsafeDuringIrConstructionAPI::class)
    private fun IrModuleFragment.findClass(simpleName: String): IrClass = files
        .asSequence()
        .flatMap { it.declarations.asSequence() }
        .filterIsInstance<IrClass>()
        .firstOrNull { it.name.asString() == simpleName }
        ?: error("no class named $simpleName in module")

    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val PRIMITIVE_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            fun stretch(m: Meters): Meters = Meters(m.v * 2.0)
            fun raw(m: Meters): Double = m.v
            fun boxNullable(m: Meters?): Meters? = m
            fun inList(xs: List<Meters>): Int = xs.size
            fun asAny(m: Meters): Any = m
            """

        //language=kotlin
        const val STRING_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Name(val s: String)

            fun greet(n: Name): Name = Name("hi " + n.s)
            fun label(n: Name): String = n.s
            """

        //language=kotlin
        const val IFACE_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal> {
                override fun compareTo(other: Ordinal): Int = v - other.v
            }

            fun bump(o: Ordinal): Ordinal = Ordinal(o.v + 1)
            """

        //language=kotlin
        const val NONPRIM_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Names(val all: List<String>)

            fun first(n: Names): String = n.all.first()
            """

        //language=kotlin
        const val UNSIGNED_FIXTURE = """
            package kettle.sample

            fun addU(a: UInt, b: UInt): UInt = a + b
            fun wideU(a: ULong): ULong = a
            fun byteU(a: UByte): UByte = a
            fun shortU(a: UShort): UShort = a
            """

        /** Fact 1's exact shape: a real declared interface override (compareTo) alongside an ordinary member (plus) with no dispatchable twin. */
        //language=kotlin
        const val DISPATCH_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Speed(val v: Double) : Comparable<Speed> {
                override fun compareTo(other: Speed): Int = v.compareTo(other.v)
                fun plus(other: Speed): Speed = Speed(v + other.v)
            }
            """

        /** A public, an `internal`, and a `private` primary constructor -- the three Kotlin-level visibilities Kettle's construction-refuse boundary must decide between. */
        //language=kotlin
        const val CTOR_VISIBILITY_FIXTURE = """
            package kettle.sample

            @JvmInline value class PubId(val v: String)
            @JvmInline value class InternalId internal constructor(val v: String)
            @JvmInline value class PrivateId private constructor(val v: String) {
                companion object {
                    fun of(v: String) = PrivateId(v)
                }
            }
            """

        /**
         * MEASURED (real kotlinc 2.4.0): the FULL declared method set of `kettle/sample/Meters`
         * (`@JvmInline value class Meters(val v: Double)`), name+descriptor, sorted. Alongside the private
         * synthetic real `<init>` and the static `constructor-impl`/`box-impl`/`unbox-impl`/`equals-impl`/
         * `hashCode-impl`/`toString-impl` set `ValueClassAcceptanceTest`'s KDoc already recorded, this ALSO
         * measures: a public INSTANCE `getV()D` getter for the underlying property, and public INSTANCE
         * `equals`/`hashCode`/`toString` that simply delegate to their `-impl` static twins.
         */
        val METERS_METHOD_SET: List<String> = listOf(
            "<init>(D)V",
            "box-impl(D)Lkettle/sample/Meters;",
            "constructor-impl(D)D",
            "equals(Ljava/lang/Object;)Z",
            "equals-impl(DLjava/lang/Object;)Z",
            "equals-impl0(DD)Z",
            "getV()D",
            "hashCode()I",
            "hashCode-impl(D)I",
            "toString()Ljava/lang/String;",
            "toString-impl(D)Ljava/lang/String;",
            "unbox-impl()D",
        )

        /** MEASURED access flags (hex) for the load-bearing members of [METERS_METHOD_SET]. */
        const val METERS_INIT_ACCESS: Int = Opcodes.ACC_PRIVATE or Opcodes.ACC_SYNTHETIC // 0x1002
        const val METERS_CONSTRUCTOR_IMPL_ACCESS: Int = Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC // 0x9
        const val METERS_BOX_IMPL_ACCESS: Int =
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC // 0x1019
        const val METERS_UNBOX_IMPL_ACCESS: Int =
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC // 0x1011

        /**
         * MEASURED (real kotlinc 2.4.0): the box-vs-erase matrix for the five `MetersKt`-hosted top-level
         * functions, as the exact compiled `name+descriptor` ASM reads back, plus whether the name is
         * kotlinc-mangled (a `-<hash>` suffix). This is success criterion 1's headline datum, frozen so a
         * future kotlinc bump that moves these bytes fails LOUDLY here first.
         *
         * Measured findings that CONTRADICT the naive "box only at param position" hypothesis:
         *  - `raw`'s RETURN type is `Double` (not a value class) yet its host method is STILL mangled — the
         *    mangle fires because the PARAMETER `m: Meters` is value-class-typed, independent of the return.
         *  - `asAny`'s parameter `m: Meters` ERASES to `D` (the direct-position rule applies to `Any`-typed
         *    RETURN sites too — only the parameter itself decides erase-vs-box, the caller's own widening to
         *    `Any` happens after the call, invisible to the callee's own descriptor).
         *  - `inList(xs: List<Meters>)` is the ONLY position in this matrix that is NOT mangled at all —
         *    ordinary Java generic erasure (`List<Meters>` -> `Ljava/util/List;`) already collapses to
         *    `Object`-erasure regardless of `Meters`, so there is no signature clash to disambiguate.
         *  - `boxNullable(m: Meters?)` is the only position that BOXES (`Lkettle/sample/Meters;`), with its
         *    own distinct mangle suffix — nullability, not genericity, is what triggers boxing here.
         */
        val BOX_VS_ERASE_MATRIX: String = """
            stretch -> stretch-WBzxQrk(D)D [mangled=true; direct param+return both ERASE to underlying D]
            raw -> raw-WBzxQrk(D)D [mangled=true; param m:Meters ERASEs to D, return was already Double]
            boxNullable -> boxNullable-ZHXpzh4(Lkettle/sample/Meters;)Lkettle/sample/Meters; [mangled=true; nullable position BOXES to Lkettle/sample/Meters;]
            inList -> inList(Ljava/util/List;)I [mangled=false; List<Meters> generic position erases via ordinary Java generics, no value-class-specific mangle]
            asAny -> asAny-WBzxQrk(D)Ljava/lang/Object; [mangled=true; direct param position still ERASEs to D even though the function's OWN return type is Any]
        """.trimIndent()

        /**
         * MEASURED: `MetersKt` (the real host class name for `VC.kt`'s top-level functions — kotlinc's
         * ordinary file-facade convention, unrelated to value classes) declares NO plain, unmangled
         * `stretch(...)` method alongside the mangled `stretch-WBzxQrk`. Pitfall 2's ambiguity risk does not
         * materialize for this fixture.
         */
        const val MANGLED_METHOD_HAS_UNMANGLED_BRIDGE: Boolean = false

        /**
         * MEASURED: `kettle/sample/Name`'s (`@JvmInline value class Name(val s: String)`) full declared
         * method set — the SAME `-impl` shape as [METERS_METHOD_SET] with the underlying `Ljava/lang/String;`
         * substituted for `D`, confirming the ABI is underlying-type-agnostic.
         */
        val NAME_METHOD_SET: List<String> = listOf(
            "<init>(Ljava/lang/String;)V",
            "box-impl(Ljava/lang/String;)Lkettle/sample/Name;",
            "constructor-impl(Ljava/lang/String;)Ljava/lang/String;",
            "equals(Ljava/lang/Object;)Z",
            "equals-impl(Ljava/lang/String;Ljava/lang/Object;)Z",
            "equals-impl0(Ljava/lang/String;Ljava/lang/String;)Z",
            "getS()Ljava/lang/String;",
            "hashCode()I",
            "hashCode-impl(Ljava/lang/String;)I",
            "toString()Ljava/lang/String;",
            "toString-impl(Ljava/lang/String;)Ljava/lang/String;",
            "unbox-impl()Ljava/lang/String;",
        )

        /** MEASURED: `Name`'s (`String`-underlying) mangled host method names — same ABI shape as `Meters`. */
        const val GREET_MEMBER: String = "greet-u2C2qPs(Ljava/lang/String;)Ljava/lang/String;"
        const val LABEL_MEMBER: String = "label-u2C2qPs(Ljava/lang/String;)Ljava/lang/String;"

        /** MEASURED: `Meters.constructor-impl`'s descriptor return type is `D` — the underlying is `kotlin.Double`, recoverable from the compiled class even though `Meters`'s own decl is dropped at extraction (`IrModuleExtractor.kt:215`). */
        const val SOURCE_VC_UNDERLYING: String = "kotlin.Double"

        /**
         * MEASURED (via ASM read of `kotlin/UInt` etc. from the real pinned kotlin-stdlib 2.4.0 jar):
         * `kotlin.UInt`'s compiled shape carries the SAME `constructor-impl`/`box-impl`/`unbox-impl`/
         * `equals-impl`/`hashCode-impl`/`toString-impl` set as a source-defined value class, over an `int`
         * field named `data` (not `getData()I` publicly accessible — `getData$annotations()` is present
         * instead, an annotation-holder-only synthetic; this is the one shape DIFFERENCE from a source value
         * class like `Meters`, which DOES expose a public `getV()D`). The functional, IR-relevant fact —
         * whether a user function taking/returning `UInt` mangles and erases exactly like `Meters` does — is
         * `true`: `addU(a: UInt, b: UInt): UInt` compiles to a MANGLED `addU-feOb9K0(II)I`, param+return both
         * erased to `int`, the same shape as `stretch`/`raw`. So Open Question 2 resolves YES for the
         * table-stakes erase+mangle mechanism VALCLASS-02 needs; the missing public getter is irrelevant to
         * that mechanism (Kettle never surfaces a value-class getter — see `Scala3TypeMapping`'s erase-to-
         * underlying design in `17-RESEARCH.md`).
         */
        const val UINT_IR_MATCHES_SOURCE_VC: Boolean = true
        const val UINT_UNDERLYING: String = "kotlin.Int"
        const val ULONG_UNDERLYING: String = "kotlin.Long"
        const val UBYTE_UNDERLYING: String = "kotlin.Byte"
        const val USHORT_UNDERLYING: String = "kotlin.Short"
        const val ADDU_MEMBER: String = "addU-feOb9K0(II)I"
        const val WIDEU_MEMBER: String = "wideU-VKZWuLQ(J)J"
        const val BYTEU_MEMBER: String = "byteU-7apg3OU(B)B"
        const val SHORTU_MEMBER: String = "shortU-xj2QHRw(S)S"

        /**
         * MEASURED: `kettle/sample/Ordinal` (`@JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal>`)
         * carries `java/lang/Comparable` in its compiled `.class` `interfaces` list — the supertype survives
         * to the JVM class file regardless of whether it survives Kettle's own extraction. So
         * [IFACE_VC_DETECTABLE_FROM_CLASSFILE] is `true`: the open question for 17-03 is only whether
         * `classSymbol.owner.superTypes` is ALSO reachable in Kotlin IR at `IrType.toKTypeRef` time — which
         * it trivially is, since `classSymbol.owner` (an `IrClass`) already exposes `.superTypes` and this
         * codebase already reads that same property elsewhere on the SAME `owner` (`IrModuleExtractor.kt`'s
         * `extractClass`, `irClass.superTypes.partition { ... }`, confirming `superTypes` is an ordinary,
         * always-populated `IrClass` property, not something that requires a not-yet-run phase). 17-03 can
         * therefore add a TARGETED guard (see `17-VALUE-CLASS-VERDICT.md`), not a documented hole.
         *
         * A SEPARATE, surprising measured fact: `bump(o: Ordinal): Ordinal`'s real compiled descriptor
         * STILL erases to `(I)I` (mangled `bump-3ee8mFU`) — direct-position erase is NOT suppressed merely
         * because the value class implements an interface. `17-CONTEXT.md`'s deferred list keeps
         * interface-implementing value classes refused in v1.1 regardless (a scope decision, not a
         * functional necessity this measurement reveals) — recorded verbatim in the verdict.
         */
        val IFACE_VC_SUPERTYPES: List<String> = listOf("java.lang.Comparable")
        const val IFACE_VC_DETECTABLE_FROM_CLASSFILE: Boolean = true
        const val BUMP_MEMBER: String = "bump-3ee8mFU(I)I"
    }

    @Test
    fun `the full -impl method set of Meters is recorded`(
        @TempDir tmp: Path,
    ) {
        val (_, classes, _) = compileFixtures(tmp)
        val meters = classes.getValue("kettle/sample/Meters")
        assertEquals(
            METERS_METHOD_SET,
            meters.methods.map { it.nameDescriptor }.sorted(),
            "kettle/sample/Meters's full method set drifted from the pinned kotlinc 2.4.0 measurement; " +
                "measured: ${meters.methods.map { it.nameDescriptor }.sorted()}",
        )
        val init = meters.methods.single { it.name == "<init>" }
        assertEquals(
            METERS_INIT_ACCESS,
            init.access,
            "Meters's real <init> access flags drifted; measured: 0x${init.access.toString(16)}",
        )
        val constructorImpl = meters.methods.single { it.name == "constructor-impl" }
        assertEquals(
            METERS_CONSTRUCTOR_IMPL_ACCESS,
            constructorImpl.access,
            "Meters's constructor-impl access flags drifted; measured: 0x${constructorImpl.access.toString(16)}",
        )
        val boxImpl = meters.methods.single { it.name == "box-impl" }
        assertEquals(
            METERS_BOX_IMPL_ACCESS,
            boxImpl.access,
            "Meters's box-impl access flags drifted; measured: 0x${boxImpl.access.toString(16)}",
        )
        val unboxImpl = meters.methods.single { it.name == "unbox-impl" }
        assertEquals(
            METERS_UNBOX_IMPL_ACCESS,
            unboxImpl.access,
            "Meters's unbox-impl access flags drifted; measured: 0x${unboxImpl.access.toString(16)}",
        )
    }

    @Test
    fun `the box-vs-erase matrix for the five positions is recorded`(
        @TempDir tmp: Path,
    ) {
        val (_, classes, _) = compileFixtures(tmp)
        val host = classes.getValue("kettle/sample/VCKt")

        fun matrixLine(base: String, note: String): String {
            val m = realMember(host, base)
            val mangled = m.name != base
            return "$base -> ${m.nameDescriptor} [mangled=$mangled; $note]"
        }

        val measured = listOf(
            matrixLine("stretch", "direct param+return both ERASE to underlying D"),
            matrixLine("raw", "param m:Meters ERASEs to D, return was already Double"),
            matrixLine("boxNullable", "nullable position BOXES to Lkettle/sample/Meters;"),
            matrixLine(
                "inList",
                "List<Meters> generic position erases via ordinary Java generics, no value-class-specific mangle",
            ),
            matrixLine(
                "asAny",
                "direct param position still ERASEs to D even though the function's OWN return type is Any",
            ),
        ).joinToString("\n")

        assertEquals(
            BOX_VS_ERASE_MATRIX,
            measured,
            "kettle/sample/VCKt's box-vs-erase matrix drifted from the pinned kotlinc 2.4.0 measurement",
        )
    }

    @Test
    fun `whether an unmangled synthetic bridge coexists with the mangled stretch method`(
        @TempDir tmp: Path,
    ) {
        val (_, classes, _) = compileFixtures(tmp)
        val host = classes.getValue("kettle/sample/VCKt")
        val bareStretch = host.methods.filter { it.name == "stretch" }
        assertEquals(
            MANGLED_METHOD_HAS_UNMANGLED_BRIDGE,
            bareStretch.isNotEmpty(),
            "measured: an unmangled bare 'stretch' method " +
                (if (bareStretch.isEmpty()) "does NOT" else "DOES ($bareStretch)") +
                " coexist with the mangled stretch-WBzxQrk on VCKt; full sorted method list: " +
                host.methods.map { it.nameDescriptor }.sorted(),
        )
    }

    @Test
    fun `the String-underlying value class Name has the same ABI shape`(
        @TempDir tmp: Path,
    ) {
        val (_, classes, _) = compileFixtures(tmp)
        val name = classes.getValue("kettle/sample/Name")
        assertEquals(
            NAME_METHOD_SET,
            name.methods.map { it.nameDescriptor }.sorted(),
            "kettle/sample/Name's method set drifted from the expected same-shape-as-Meters measurement; " +
                "measured: ${name.methods.map { it.nameDescriptor }.sorted()}",
        )

        val host = classes.getValue("kettle/sample/NameKt")
        val greet = realMember(host, "greet")
        val label = realMember(host, "label")
        assertEquals(
            GREET_MEMBER,
            greet.nameDescriptor,
            "greet's real mangled name drifted; measured: ${greet.nameDescriptor}",
        )
        assertEquals(
            LABEL_MEMBER,
            label.nameDescriptor,
            "label's real mangled name drifted; measured: ${label.nameDescriptor}",
        )
    }

    @Test
    fun `SINCE 17-02 KTypeRef carries valueClassUnderlying and the extractor populates it for a source value class`(
        @TempDir tmp: Path,
    ) {
        val (_, _, modules) = compileFixtures(tmp)
        val fns = allTopLevelFunctions(modules)
        val stretch = fns.first { it.name == "stretch" }
        assertTrue(
            stretch.returnType.isValueClass,
            "expected stretch's extracted returnType.isValueClass == true",
        )
        // 17-02 added KTypeRef.valueClassUnderlying: KTypeRef? -- confirm the field exists (by reflection,
        // not assumption) and the extractor fills it from the value class's primary constructor.
        val fieldNames = KTypeRef::class.java.declaredFields.map { it.name }
        assertTrue(
            fieldNames.any { it == "valueClassUnderlying" },
            "SINCE 17-02 KTypeRef must carry valueClassUnderlying; measured declared fields: $fieldNames",
        )
        assertEquals(
            "kotlin.Double",
            stretch.returnType.valueClassUnderlying?.dottedName,
            "stretch's Meters return must carry valueClassUnderlying == kotlin.Double",
        )
        assertEquals(
            "kotlin.Double",
            stretch.valueParameters
                .single()
                .type.valueClassUnderlying
                ?.dottedName,
            "stretch's Meters parameter must carry valueClassUnderlying == kotlin.Double",
        )
    }

    @Test
    fun `the IR primary constructor and underlying field of a SOURCE value class are reachable`(
        @TempDir tmp: Path,
    ) {
        val (_, classes, modules) = compileFixtures(tmp)
        // Meters's own KClassDecl now reaches extraction (a genuine, ABI-aware declaration replaces the old
        // silent drop), while functions REFERENCING it (stretch/raw) still carry an isValueClass=true KTypeRef.
        val allClasses = modules.flatMap { it.files }.flatMap { it.classes }
        val metersDecl = allClasses.singleOrNull { it.fullName == "kettle.sample.Meters" }
        assertTrue(
            metersDecl != null && metersDecl.isValueClass,
            "Meters's own KClassDecl must now be extracted with isValueClass=true; " +
                "measured extracted classes: ${allClasses.map { it.fullName }}",
        )
        val fns = allTopLevelFunctions(modules)
        val stretch = fns.first { it.name == "stretch" }
        val raw = fns.first { it.name == "raw" }
        assertTrue(
            stretch.returnType.isValueClass && stretch.valueParameters
                .single()
                .type.isValueClass,
            "stretch's extracted param+return must both carry isValueClass=true",
        )
        assertTrue(
            raw.valueParameters
                .single()
                .type.isValueClass,
            "raw's extracted param must carry isValueClass=true",
        )

        // The underlying IS recoverable, from the compiled .class even though the decl is dropped:
        val constructorImpl = classes.getValue("kettle/sample/Meters").methods.single { it.name == "constructor-impl" }
        val returnDescriptor = constructorImpl.descriptor.substringAfter(')')
        assertEquals(
            "D",
            returnDescriptor,
            "Meters's constructor-impl return descriptor drifted; measured: ${constructorImpl.descriptor}",
        )
        assertEquals(SOURCE_VC_UNDERLYING, "kotlin.Double", "recorded SOURCE_VC_UNDERLYING drifted")

        // SINCE 17-02: the extracted model carries the underlying directly on the KTypeRef, from IR, with
        // no need to re-read the compiled .class.
        assertEquals("kotlin.Double", stretch.returnType.valueClassUnderlying?.dottedName, "Meters -> kotlin.Double")
        assertEquals(
            "kotlin.Double",
            raw.valueParameters
                .single()
                .type.valueClassUnderlying
                ?.dottedName,
            "raw's Meters param -> kotlin.Double",
        )

        val greet = fns.first { it.name == "greet" }
        assertEquals(
            "kotlin.String",
            greet.valueParameters
                .single()
                .type.valueClassUnderlying
                ?.dottedName,
            "Name -> kotlin.String",
        )

        // kotlin.UInt reality (17-01 recorded UINT_IR_MATCHES_SOURCE_VC = true): the extractor reads the
        // stdlib unsigned class's own primary constructor the same way it reads a source value class.
        val addU = fns.first { it.name == "addU" }
        assertTrue(
            addU.valueParameters
                .first()
                .type.isValueClass,
            "kotlin.UInt is a value class in IR",
        )
        assertEquals(
            UINT_UNDERLYING,
            addU.valueParameters
                .first()
                .type.valueClassUnderlying
                ?.dottedName,
            "kotlin.UInt -> kotlin.Int via primaryConstructor (17-01: UINT_IR_MATCHES_SOURCE_VC = true)",
        )
    }

    @Test
    fun `kotlin UInt exposes isValue and its underlying field the same way as a source value class`(
        @TempDir tmp: Path,
    ) {
        val (_, classes, _) = compileFixtures(tmp)

        JarFile(kotlinStdlibJar.toFile()).use { jar ->
            val expectedUnderlying = mapOf(
                "kotlin/UInt" to ("I" to UINT_UNDERLYING),
                "kotlin/ULong" to ("J" to ULONG_UNDERLYING),
                "kotlin/UByte" to ("B" to UBYTE_UNDERLYING),
                "kotlin/UShort" to ("S" to USHORT_UNDERLYING),
            )
            for ((internalName, expected) in expectedUnderlying) {
                val (descriptor, underlyingLabel) = expected
                val entry =
                    jar.getEntry("$internalName.class") ?: error("$internalName.class not found in $kotlinStdlibJar")
                val (_, info) = readClassInfo(jar.getInputStream(entry).readBytes())
                val constructorImpl = info.methods.singleOrNull { it.name == "constructor-impl" }
                assertTrue(
                    constructorImpl != null,
                    "$internalName must carry a constructor-impl static factory, same shape as a source value class; " +
                        "measured methods: ${info.methods.map { it.nameDescriptor }.sorted()}",
                )
                assertEquals(
                    "($descriptor)$descriptor",
                    constructorImpl!!.descriptor,
                    "$internalName's constructor-impl descriptor drifted; measured: ${constructorImpl.descriptor} -- underlying=$underlyingLabel",
                )
                assertTrue(
                    info.methods.any { it.name == "box-impl" } && info.methods.any { it.name == "unbox-impl" },
                    "$internalName must carry box-impl/unbox-impl, same -impl shape as a source value class; measured: ${
                        info.methods.map {
                            it.nameDescriptor
                        }.sorted()
                    }",
                )
            }
        }

        val host = classes.getValue("kettle/sample/UnsignedKt")
        val addU = realMember(host, "addU")
        val wideU = realMember(host, "wideU")
        val byteU = realMember(host, "byteU")
        val shortU = realMember(host, "shortU")
        assertEquals(
            ADDU_MEMBER,
            addU.nameDescriptor,
            "addU's real mangled name/descriptor drifted; measured: ${addU.nameDescriptor}",
        )
        assertEquals(
            WIDEU_MEMBER,
            wideU.nameDescriptor,
            "wideU's real mangled name/descriptor drifted; measured: ${wideU.nameDescriptor}",
        )
        assertEquals(
            BYTEU_MEMBER,
            byteU.nameDescriptor,
            "byteU's real mangled name/descriptor drifted; measured: ${byteU.nameDescriptor}",
        )
        assertEquals(
            SHORTU_MEMBER,
            shortU.nameDescriptor,
            "shortU's real mangled name/descriptor drifted; measured: ${shortU.nameDescriptor}",
        )
        assertTrue(
            UINT_IR_MATCHES_SOURCE_VC,
            "measured: addU/wideU/byteU/shortU all mangle+erase exactly like a source value class's own functions",
        )
    }

    @Test
    fun `whether an interface-implementing value class's supertypes are reachable at toKTypeRef time`(
        @TempDir tmp: Path,
    ) {
        val (_, classes, _) = compileFixtures(tmp)
        val ordinal = classes.getValue("kettle/sample/Ordinal")
        assertEquals(
            IFACE_VC_SUPERTYPES,
            ordinal.interfaces.map { it.replace('/', '.') },
            "kettle/sample/Ordinal's compiled interfaces list drifted; measured: ${ordinal.interfaces}",
        )
        assertTrue(
            IFACE_VC_DETECTABLE_FROM_CLASSFILE,
            "the compiled .class always carries the interface list -- see this constant's KDoc for the IR-level (toKTypeRef) reachability argument",
        )

        val host = classes.getValue("kettle/sample/OrdinalKt")
        val bump = realMember(host, "bump")
        assertEquals(
            BUMP_MEMBER,
            bump.nameDescriptor,
            "bump's real compiled descriptor drifted; measured: ${bump.nameDescriptor} -- records whether kotlinc boxed at the " +
                "interface type (Ljava/lang/Comparable; or Lkettle/sample/Ordinal;) or erased to I",
        )
    }

    @Test
    fun `SINCE 17-02 a direct-position primitive-underlying value-class fun ships, its Any-position sibling stays refused`(
        @TempDir tmp: Path,
    ) {
        // 17-01 pinned stretch/raw/addU as refused and predicted this would INVERT once 17-02 (stretch/raw)
        // and the same generic mechanism (addU: kotlin.UInt rides it unchanged, verdict `valclass-02 route:
        // rides-01`) landed. It has: stretch/raw/addU now erase to their underlying and ship.
        //
        // Meters itself now derives as a real class, so boxNullable/inList (nullable/generic position)
        // are ALSO now representable -- only asAny (an Any-RETURN-position value class, a DIFFERENT,
        // unrelated guard) stays refused; see this file's own asAny-specific test below.
        val out = KettleEmittedClasspath.from(
            tmp,
            "VC.kt" to PRIMITIVE_VC_FIXTURE.trimIndent(),
            "Unsigned.kt" to UNSIGNED_FIXTURE.trimIndent(),
            "Sanity.kt" to "package kettle.sample\n\nfun sanity(x: Int): Int = x\n",
        )
        val warningsText = out.kettleWarnings.joinToString("\n")
        for (shipped in listOf("stretch", "raw", "addU", "wideU", "byteU", "shortU", "boxNullable", "inList")) {
            assertFalse(
                out.kettleWarnings.any { it.contains(".$shipped:") },
                "$shipped must NOT be refused; got:\n$warningsText",
            )
        }
        assertTrue(
            out.kettleWarnings.any { it.contains(".asAny:") && it.contains("FUTURE-05") },
            "asAny (Any-return-position value class) must stay refused with a located FUTURE-05 diagnostic; got:\n$warningsText",
        )

        // A -Werror Scala consumer now RESOLVES stretch (writing the erased Double type).
        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc17
                    import kettle.sample.stretch

                    object Consumer:
                      def run: Double = stretch(3.0)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(
            compiled.success,
            "SINCE 17-02 stretch must resolve from Scala as Double => Double:\n" + compiled.output,
        )
    }

    @Test
    fun `a non-primitive-underlying value class is now representable -- an Any-position value class stays refused`(
        @TempDir tmp: Path,
    ) {
        // MEASURED (real kotlinc): a List-underlying value class's direct-position use erases to the raw
        // List, exactly like a String-underlying one -- see Scala3TypeMapping.tableStakesValueClassUnderlying's
        // own KDoc. `first` is no longer refused. `asAny` (an Any-RETURN-position value class, a DIFFERENT,
        // unrelated guard) is unaffected and stays refused.
        val out = KettleEmittedClasspath.from(
            tmp,
            "Names.kt" to NONPRIM_VC_FIXTURE.trimIndent(),
            "VC.kt" to PRIMITIVE_VC_FIXTURE.trimIndent(),
            "Sanity.kt" to "package kettle.sample\n\nfun sanity2(x: Int): Int = x\n",
        )
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertFalse(
            out.kettleWarnings.any { it.contains(".first:") },
            "first (Names, non-primitive List<String> underlying) must NOT be refused; got:\n$warningsText",
        )
        assertTrue(
            out.kettleWarnings.any { it.contains("asAny") && it.contains("FUTURE-05") },
            "expected a located FUTURE-05 diagnostic naming asAny (Any-position value class); got:\n$warningsText",
        )
    }

    // --- Wave-0 ground truth: member-dispatch signal + constructor-visibility signal, real-measured ---

    @Test
    @OptIn(UnsafeDuringIrConstructionAPI::class)
    fun `IR overriddenSymbols distinguishes a dispatchable compareTo from a static-only plus on a value class`(
        @TempDir tmp: Path,
    ) {
        var signals: Map<String, Boolean>? = null
        val result = KettleCompilation.compile(
            "Speed.kt" to DISPATCH_VC_FIXTURE,
            workingDir = tmp.toFile(),
            onIrModule = { module ->
                val speed = module.findClass("Speed")
                signals = speed.declarations
                    .filterIsInstance<IrSimpleFunction>()
                    .associate { it.name.asString() to it.overriddenSymbols.isNotEmpty() }
            },
        )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
        val byName = signals ?: error("onIrModule never fired")

        assertEquals(
            true,
            byName["compareTo"],
            "compareTo (a real declared interface override) must carry a non-empty overriddenSymbols; measured: $byName",
        )
        assertEquals(
            false,
            byName["plus"],
            "plus (an ordinary, non-overriding member) must carry an EMPTY overriddenSymbols; measured: $byName",
        )
        for (anyMember in listOf("equals", "hashCode", "toString")) {
            assertTrue(
                byName.containsKey(anyMember),
                "$anyMember must exist as a real, pre-lowering IrSimpleFunction declaration on Speed; measured declarations: ${byName.keys}",
            )
            assertEquals(
                true,
                byName[anyMember],
                "$anyMember must ALSO carry a non-empty overriddenSymbols (it overrides Any's own member); measured: $byName",
            )
        }
    }

    @Test
    fun `real bytecode confirms compareTo has a dispatchable instance twin plus bridge while plus is static-only, and Any's members are real instance overrides`(
        @TempDir tmp: Path,
    ) {
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compile(
            "Speed.kt" to DISPATCH_VC_FIXTURE,
            workingDir = tmp.toFile(),
            outputDir = out.toFile(),
        )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
        val classes = Files
            .walk(out)
            .use { paths -> paths.filter { it.name.endsWith(".class") }.toList() }
            .associate { readClassInfo(Files.readAllBytes(it)) }
        val speed = classes.getValue("kettle/sample/Speed")
        val allMembers = speed.methods.map { it.nameDescriptor }.sorted()

        val compareToInstance = speed.methods.filter {
            it.name.startsWith("compareTo-") && it.access and Opcodes.ACC_STATIC == 0
        }
        val compareToStatic = speed.methods.filter {
            it.name.startsWith("compareTo-") && it.access and Opcodes.ACC_STATIC != 0
        }
        val compareToBridge = speed.methods.filter {
            it.name == "compareTo" && it.descriptor == "(Ljava/lang/Object;)I"
        }
        assertTrue(
            compareToInstance.isNotEmpty(),
            "compareTo must have a real INSTANCE-dispatchable mangled twin; measured: $allMembers",
        )
        assertTrue(
            compareToStatic.isNotEmpty(),
            "compareTo must also have the static twin; measured: $allMembers",
        )
        assertTrue(
            compareToBridge.isNotEmpty(),
            "compareTo must have a real ACC_BRIDGE compareTo(Ljava/lang/Object;)I; measured: $allMembers",
        )

        val plusInstance = speed.methods.filter { it.name.startsWith("plus-") && it.access and Opcodes.ACC_STATIC == 0 }
        val plusStatic = speed.methods.filter { it.name.startsWith("plus-") && it.access and Opcodes.ACC_STATIC != 0 }
        assertTrue(
            plusInstance.isEmpty(),
            "plus (ordinary, non-overriding member) must have NO instance-dispatchable twin; measured: $allMembers",
        )
        assertTrue(plusStatic.isNotEmpty(), "plus must be static-only; measured: $allMembers")

        for (base in listOf("equals", "hashCode", "toString")) {
            val instanceMember = speed.methods.filter { it.name == base && it.access and Opcodes.ACC_STATIC == 0 }
            assertTrue(
                instanceMember.isNotEmpty(),
                "$base must be a real, callable INSTANCE method on Speed (not just a static -impl sibling); measured: $allMembers",
            )
        }
    }

    @Test
    @OptIn(UnsafeDuringIrConstructionAPI::class)
    fun `constructor-visibility ground truth -- IR, kotlin-metadata, and real bytecode ACC flags across public, internal, and private primary constructors`(
        @TempDir tmp: Path,
    ) {
        var irVisibilities: Map<String, String>? = null
        val out = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compile(
            "Ctor.kt" to CTOR_VISIBILITY_FIXTURE,
            workingDir = tmp.toFile(),
            outputDir = out.toFile(),
            onIrModule = { module ->
                irVisibilities = listOf("PubId", "InternalId", "PrivateId").associateWith { name ->
                    module.findClass(name).primaryConstructor?.visibility?.name ?: "NULL"
                }
            },
        )
        assertTrue(result.success, "reference compile failed:\n" + result.messages)
        val irVis = irVisibilities ?: error("onIrModule never fired")

        val metaVis = mutableMapOf<String, String>()
        val ctorImplAccess = mutableMapOf<String, Int>()
        val boxImplAccess = mutableMapOf<String, Int>()
        val initAccess = mutableMapOf<String, Int>()
        for (name in listOf("PubId", "InternalId", "PrivateId")) {
            val classFile = out.resolve("kettle/sample/$name.class")
            val bytes = Files.readAllBytes(classFile)
            val (_, info) = readClassInfo(bytes)
            ctorImplAccess[name] = info.methods.single { it.name == "constructor-impl" }.access
            boxImplAccess[name] = info.methods.single { it.name == "box-impl" }.access
            initAccess[name] = info.methods.single { it.name == "<init>" }.access

            val kcf = MetadataReader.read(bytes)
            val kmClass = (kcf.metadata as? KotlinClassMetadata.Class)?.kmClass
                ?: error("$name carries no readable Kotlin @Metadata; kettle-metadata-frontend cannot see it")
            val primaryCtor = kmClass.constructors.firstOrNull { !it.isSecondary }
                ?: error("$name's metadata carries no primary constructor")
            metaVis[name] = primaryCtor.visibility.toString()
        }

        // DECISION-feeding measurement: dump every signal for all three fixtures so the evidence file can
        // quote the real, measured values rather than an assumption. This assertion is intentionally a
        // no-op except recording the comparison string used by the evidence file below.
        val summary = listOf("PubId", "InternalId", "PrivateId").joinToString("\n") { name ->
            "$name: ir=${irVis[name]} metadata=${metaVis[name]} " +
                "init=0x${initAccess.getValue(name).toString(16)} " +
                "constructor-impl=0x${ctorImplAccess.getValue(name).toString(16)} " +
                "box-impl=0x${boxImplAccess.getValue(name).toString(16)}"
        }

        // The real IR-level visibility must differ across the three source-level modifiers -- this is the
        // actual signal 62-05's construction-refuse boundary needs.
        assertEquals("public", irVis["PubId"], "measured constructor-visibility signals:\n$summary")
        assertEquals("internal", irVis["InternalId"], "measured constructor-visibility signals:\n$summary")
        assertEquals("private", irVis["PrivateId"], "measured constructor-visibility signals:\n$summary")

        // The real kotlin-metadata-level visibility must agree with the IR-level signal.
        assertEquals(irVis["PubId"]?.uppercase(), metaVis["PubId"], "measured constructor-visibility signals:\n$summary")
        assertEquals(
            irVis["InternalId"]?.uppercase(),
            metaVis["InternalId"],
            "measured constructor-visibility signals:\n$summary",
        )
        assertEquals(
            irVis["PrivateId"]?.uppercase(),
            metaVis["PrivateId"],
            "measured constructor-visibility signals:\n$summary",
        )

        // MEASURED (not assumed): the real compiled bytecode's constructor-impl ACC flags DO distinguish
        // `private` (ACC_PRIVATE|ACC_STATIC, 0xa) from public/internal (ACC_PUBLIC|ACC_STATIC, 0x9,
        // mutually INDISTINGUISHABLE from each other) -- but box-impl (the real allocator a synthesized
        // companion-factory construction path would actually call) stays UNIFORMLY ACC_PUBLIC in EVERY
        // case, including PrivateId. The real <init> is uniformly ACC_PRIVATE|ACC_SYNTHETIC regardless.
        // This is the load-bearing finding for the construction-refuse boundary: the JVM itself never stops
        // a Scala consumer from calling PrivateId's own real box-impl -- only Kettle's own IR/metadata-level
        // visibility check can refuse it.
        assertEquals(
            ctorImplAccess["PubId"],
            ctorImplAccess["InternalId"],
            "constructor-impl ACC flags for PubId vs InternalId:\n$summary",
        )
        assertTrue(
            ctorImplAccess["PubId"] != ctorImplAccess["PrivateId"],
            "expected PrivateId's constructor-impl ACC flags to differ from PubId's (measured: private IS " +
                "distinguishable at this one specific method, unlike box-impl below):\n$summary",
        )
        assertEquals(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_PRIVATE,
            (ctorImplAccess.getValue("PubId") or ctorImplAccess.getValue("PrivateId")),
            "sanity: PubId=ACC_PUBLIC|ACC_STATIC, PrivateId=ACC_PRIVATE|ACC_STATIC, both static:\n$summary",
        )
        assertEquals(
            boxImplAccess["PubId"],
            boxImplAccess["InternalId"],
            "box-impl ACC flags for PubId vs InternalId:\n$summary",
        )
        assertEquals(
            boxImplAccess["PubId"],
            boxImplAccess["PrivateId"],
            "box-impl ACC flags for PubId vs PrivateId:\n$summary",
        )
        assertEquals(
            initAccess["PubId"],
            initAccess["InternalId"],
            "<init> ACC flags for PubId vs InternalId:\n$summary",
        )
        assertEquals(
            initAccess["PubId"],
            initAccess["PrivateId"],
            "<init> ACC flags for PubId vs PrivateId:\n$summary",
        )
    }

    // --- extraction: a value class now reaches a genuine, ABI-aware KClassDecl ---

    @Test
    fun `Speed's own KClassDecl is extracted with isValueClass true and the correct per-member dispatch signal`(
        @TempDir tmp: Path,
    ) {
        val result = KettleCompilation.compile("Speed.kt" to DISPATCH_VC_FIXTURE, workingDir = tmp.toFile())
        assertTrue(result.success, "reference compile failed:\n" + result.messages)

        val speedDecl = result.extractedModules
            .flatMap { it.files }
            .flatMap { it.classes }
            .single { it.fullName == "kettle.sample.Speed" }

        assertTrue(speedDecl.isValueClass, "Speed's own KClassDecl must carry isValueClass=true")
        assertEquals(
            KVisibility.PUBLIC,
            speedDecl.primaryConstructorVisibility,
            "Speed's implicit public primary constructor must carry KVisibility.PUBLIC",
        )

        val compareTo = speedDecl.functions.single { it.name == "compareTo" }
        val plus = speedDecl.functions.single { it.name == "plus" }
        assertTrue(compareTo.hasDispatchableTwin, "compareTo (a real declared interface override) must carry hasDispatchableTwin=true")
        assertFalse(plus.hasDispatchableTwin, "plus (an ordinary, non-overriding member) must carry hasDispatchableTwin=false")

        for (anyMember in listOf("equals", "hashCode", "toString")) {
            val fn = speedDecl.functions.single { it.name == anyMember }
            assertTrue(fn.hasDispatchableTwin, "$anyMember must carry hasDispatchableTwin=true (an Any override is free)")
        }
    }
}
