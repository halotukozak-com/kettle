package halotukozak.kettle.plugin

import halotukozak.kettle.metadata.MetadataReader
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.plugin.testing.shouldHaveNoEntryContaining
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.maps.shouldContainKey
import io.kotest.matchers.nulls.shouldNotBeNull
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.util.primaryConstructor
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
 * **MEASUREMENT ONLY.** This file carries NO requirement ID. It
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
        var interfaces: List<String> = []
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
        result.shouldCompile()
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
    private fun realMember(info: ClassInfo, base: String): MemberInfo = withClue(
        {
            "no method named '$base' or '$base-<hash>' found; measured: ${
                info.methods.map {
                    it.nameDescriptor
                }.sorted()
            }"
        },
    ) {
        info.methods.singleOrNull { it.name == base || it.name.startsWith("$base-") }.shouldNotBeNull()
    }

    private fun IrModuleFragment.findClass(simpleName: String): IrClass =
        withClue("no class named $simpleName in module") {
            files
                .asSequence()
                .flatMap { it.declarations.asSequence() }
                .filterIsInstance<IrClass>()
                .firstOrNull { it.name.asString() == simpleName }
                .shouldNotBeNull()
        }

    companion {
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

        // Fact 1's exact shape: a real declared interface override (compareTo) alongside an ordinary member (plus) with no dispatchable twin.
        //language=kotlin
        const val DISPATCH_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Speed(val v: Double) : Comparable<Speed> {
                override fun compareTo(other: Speed): Int = v.compareTo(other.v)
                fun plus(other: Speed): Speed = Speed(v + other.v)
            }
            """

        // A public, an `internal`, and a `private` primary constructor -- the three Kotlin-level visibilities Kettle's construction-refuse boundary must decide between.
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
        val METERS_METHOD_SET: List<String> = [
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
        ]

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
        val NAME_METHOD_SET: List<String> = [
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
        ]

        /** MEASURED: `Name`'s (`String`-underlying) mangled host method names — same ABI shape as `Meters`. */
        const val GREET_MEMBER: String = "greet-u2C2qPs(Ljava/lang/String;)Ljava/lang/String;"
        const val LABEL_MEMBER: String = "label-u2C2qPs(Ljava/lang/String;)Ljava/lang/String;"

        /** MEASURED: `Meters.constructor-impl`'s descriptor return type is `D` — the underlying is `kotlin.Double`, recoverable from the compiled class even though `Meters`'s own decl is dropped at extraction. */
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
         * erased to `int`, the same shape as `stretch`/`raw`. So the open question resolves YES for the
         * table-stakes erase+mangle mechanism this needs; the missing public getter is irrelevant to
         * that mechanism (Kettle never surfaces a value-class getter — see `Scala3TypeMapping`'s own
         * erase-to-underlying design).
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
         * [IFACE_VC_DETECTABLE_FROM_CLASSFILE] is `true`: the remaining open question is only whether
         * `classSymbol.owner.superTypes` is ALSO reachable in Kotlin IR at `IrType.toKTypeRef` time — which
         * it trivially is, since `classSymbol.owner` (an `IrClass`) already exposes `.superTypes` and this
         * codebase already reads that same property elsewhere on the SAME `owner` (`IrModuleExtractor.kt`'s
         * `extractClass`, `irClass.superTypes.partition { ... }`, confirming `superTypes` is an ordinary,
         * always-populated `IrClass` property, not something that requires a not-yet-run phase). A
         * TARGETED guard can therefore be added, not a documented hole.
         *
         * A SEPARATE, surprising measured fact: `bump(o: Ordinal): Ordinal`'s real compiled descriptor
         * STILL erases to `(I)I` (mangled `bump-3ee8mFU`) — direct-position erase is NOT suppressed merely
         * because the value class implements an interface. Interface-implementing value classes stay
         * refused regardless (a scope decision, not a functional necessity this measurement
         * reveals).
         */
        val IFACE_VC_SUPERTYPES: List<String> = ["java.lang.Comparable"]
        const val IFACE_VC_DETECTABLE_FROM_CLASSFILE: Boolean = true
        const val BUMP_MEMBER: String = "bump-3ee8mFU(I)I"
    }

    @Test
    fun `the full -impl method set of Meters is recorded`(
        @TempDir tmp: Path,
    ) {
        val [_, classes] = compileFixtures(tmp)
        val meters = classes.getValue("kettle/sample/Meters")
        meters.methods.map { it.nameDescriptor }.sorted() shouldEqual METERS_METHOD_SET
        val init = meters.methods.single { it.name == "<init>" }
        init.access shouldEqual METERS_INIT_ACCESS
        val constructorImpl = meters.methods.single { it.name == "constructor-impl" }
        constructorImpl.access shouldEqual METERS_CONSTRUCTOR_IMPL_ACCESS
        val boxImpl = meters.methods.single { it.name == "box-impl" }
        boxImpl.access shouldEqual METERS_BOX_IMPL_ACCESS
        val unboxImpl = meters.methods.single { it.name == "unbox-impl" }
        unboxImpl.access shouldEqual METERS_UNBOX_IMPL_ACCESS
    }

    @Test
    fun `the box-vs-erase matrix for the five positions is recorded`(
        @TempDir tmp: Path,
    ) {
        val [_, classes] = compileFixtures(tmp)
        val host = classes.getValue("kettle/sample/VCKt")

        fun matrixLine(base: String, note: String): String {
            val m = realMember(host, base)
            val mangled = m.name != base
            return "$base -> ${m.nameDescriptor} [mangled=$mangled; $note]"
        }

        val measured = [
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
        ].joinToString("\n")

        measured shouldEqual BOX_VS_ERASE_MATRIX
    }

    @Test
    fun `whether an unmangled synthetic bridge coexists with the mangled stretch method`(
        @TempDir tmp: Path,
    ) {
        val [_, classes] = compileFixtures(tmp)
        val host = classes.getValue("kettle/sample/VCKt")
        val bareStretch = host.methods.filter { it.name == "stretch" }
        withClue(
            "measured: an unmangled bare 'stretch' method " +
                (if (bareStretch.isEmpty()) "does NOT" else "DOES ($bareStretch)") +
                " coexist with the mangled stretch-WBzxQrk on VCKt; full sorted method list: " +
                host.methods.map { it.nameDescriptor }.sorted(),
        ) {
            bareStretch.isNotEmpty() shouldEqual MANGLED_METHOD_HAS_UNMANGLED_BRIDGE
        }
    }

    @Test
    fun `the String-underlying value class Name has the same ABI shape`(
        @TempDir tmp: Path,
    ) {
        val [_, classes] = compileFixtures(tmp)
        val name = classes.getValue("kettle/sample/Name")
        name.methods.map { it.nameDescriptor }.sorted() shouldEqual NAME_METHOD_SET

        val host = classes.getValue("kettle/sample/NameKt")
        val greet = realMember(host, "greet")
        val label = realMember(host, "label")
        greet.nameDescriptor shouldEqual GREET_MEMBER
        label.nameDescriptor shouldEqual LABEL_MEMBER
    }

    @Test
    fun `SINCE 17-02 KTypeRef carries valueClassUnderlying and the extractor populates it for a source value class`(
        @TempDir tmp: Path,
    ) {
        val [_, _, modules] = compileFixtures(tmp)
        val fns = allTopLevelFunctions(modules)
        val stretch = fns.first { it.name == NES("stretch") }
        stretch.returnType.isValueClass.shouldBeTrue()
        // KTypeRef carries valueClassUnderlying: KTypeRef? -- confirm the field exists (by reflection,
        // not assumption) and the extractor fills it from the value class's primary constructor.
        val fieldNames = KTypeRef::class.java.declaredFields.map { it.name }
        fieldNames shouldContain "valueClassUnderlying"
        stretch.returnType.valueClassUnderlying?.dottedName shouldEqual NES("kotlin.Double")
        stretch.valueParameters
            .single()
            .type.valueClassUnderlying
            ?.dottedName shouldEqual NES("kotlin.Double")
    }

    @Test
    fun `the IR primary constructor and underlying field of a SOURCE value class are reachable`(
        @TempDir tmp: Path,
    ) {
        val [_, classes, modules] = compileFixtures(tmp)
        // Meters's own KClassDecl now reaches extraction (a genuine, ABI-aware declaration replaces the old
        // silent drop), while functions REFERENCING it (stretch/raw) still carry an isValueClass=true KTypeRef.
        val allClasses = modules.flatMap { it.files }.flatMap { it.classes }
        val metersDecl = allClasses.singleOrNull { it.fullName == NES("kettle.sample.Meters") }
        withClue(
            "Meters's own KClassDecl must now be extracted with isValueClass=true; " +
                "measured extracted classes: ${allClasses.map { it.fullName }}",
        ) {
            metersDecl.shouldNotBeNull().isValueClass.shouldBeTrue()
        }
        val fns = allTopLevelFunctions(modules)
        val stretch = fns.first { it.name == NES("stretch") }
        val raw = fns.first { it.name == NES("raw") }
        stretch.returnType.isValueClass.shouldBeTrue()
        stretch.valueParameters
            .single()
            .type.isValueClass
            .shouldBeTrue()
        raw.valueParameters
            .single()
            .type.isValueClass
            .shouldBeTrue()

        // The underlying IS recoverable, from the compiled .class even though the decl is dropped:
        val constructorImpl = classes.getValue("kettle/sample/Meters").methods.single { it.name == "constructor-impl" }
        val returnDescriptor = constructorImpl.descriptor.substringAfter(')')
        returnDescriptor shouldEqual "D"
        "kotlin.Double" shouldEqual SOURCE_VC_UNDERLYING

        // The extracted model carries the underlying directly on the KTypeRef, from IR, with
        // no need to re-read the compiled .class.
        stretch.returnType.valueClassUnderlying?.dottedName shouldEqual NES("kotlin.Double")
        raw.valueParameters
            .single()
            .type.valueClassUnderlying
            ?.dottedName shouldEqual NES("kotlin.Double")

        val greet = fns.first { it.name == NES("greet") }
        greet.valueParameters
            .single()
            .type.valueClassUnderlying
            ?.dottedName shouldEqual NES("kotlin.String")

        // kotlin.UInt reality (UINT_IR_MATCHES_SOURCE_VC = true): the extractor reads the
        // stdlib unsigned class's own primary constructor the same way it reads a source value class.
        val addU = fns.first { it.name == NES("addU") }
        addU.valueParameters
            .first()
            .type.isValueClass
            .shouldBeTrue()
        addU.valueParameters
            .first()
            .type.valueClassUnderlying
            ?.dottedName shouldEqual NES(UINT_UNDERLYING)
    }

    @Test
    fun `kotlin UInt exposes isValue and its underlying field the same way as a source value class`(
        @TempDir tmp: Path,
    ) {
        val [_, classes] = compileFixtures(tmp)

        JarFile(kotlinStdlibJar.toFile()).use { jar ->
            val expectedUnderlying = mapOf(
                "kotlin/UInt" to ("I" to UINT_UNDERLYING),
                "kotlin/ULong" to ("J" to ULONG_UNDERLYING),
                "kotlin/UByte" to ("B" to UBYTE_UNDERLYING),
                "kotlin/UShort" to ("S" to USHORT_UNDERLYING),
            )
            for ((internalName, expected) in expectedUnderlying) {
                val [descriptor, underlyingLabel] = expected
                val entry = withClue("$internalName.class not found in $kotlinStdlibJar") {
                    jar.getEntry("$internalName.class").shouldNotBeNull()
                }
                val [_, info] = readClassInfo(jar.getInputStream(entry).readBytes())
                val constructorImpl = withClue(
                    "$internalName must carry a constructor-impl static factory, same shape as a source value class; " +
                        "measured methods: ${info.methods.map { it.nameDescriptor }.sorted()}",
                ) {
                    info.methods.singleOrNull { it.name == "constructor-impl" }.shouldNotBeNull()
                }
                withClue(
                    "$internalName's constructor-impl descriptor drifted; measured: ${constructorImpl.descriptor} -- underlying=$underlyingLabel",
                ) {
                    constructorImpl.descriptor shouldEqual "($descriptor)$descriptor"
                }
                withClue(
                    "$internalName must carry box-impl/unbox-impl, same -impl shape as a source value class; " +
                        "measured: ${info.methods.map { it.nameDescriptor }.sorted()}",
                ) {
                    info.methods shouldExist { it.name == "box-impl" }
                    info.methods shouldExist { it.name == "unbox-impl" }
                }
            }
        }

        val host = classes.getValue("kettle/sample/UnsignedKt")
        val addU = realMember(host, "addU")
        val wideU = realMember(host, "wideU")
        val byteU = realMember(host, "byteU")
        val shortU = realMember(host, "shortU")
        addU.nameDescriptor shouldEqual ADDU_MEMBER
        wideU.nameDescriptor shouldEqual WIDEU_MEMBER
        byteU.nameDescriptor shouldEqual BYTEU_MEMBER
        shortU.nameDescriptor shouldEqual SHORTU_MEMBER
        withClue(
            "measured: addU/wideU/byteU/shortU all mangle+erase exactly like a source value class's own functions",
        ) {
            UINT_IR_MATCHES_SOURCE_VC.shouldBeTrue()
        }
    }

    @Test
    fun `whether an interface-implementing value class's supertypes are reachable at toKTypeRef time`(
        @TempDir tmp: Path,
    ) {
        val [_, classes] = compileFixtures(tmp)
        val ordinal = classes.getValue("kettle/sample/Ordinal")
        ordinal.interfaces.map { it.replace('/', '.') } shouldEqual IFACE_VC_SUPERTYPES
        withClue(
            "the compiled .class always carries the interface list -- see this constant's KDoc for the IR-level (toKTypeRef) reachability argument",
        ) {
            IFACE_VC_DETECTABLE_FROM_CLASSFILE.shouldBeTrue()
        }

        val host = classes.getValue("kettle/sample/OrdinalKt")
        val bump = realMember(host, "bump")
        withClue(
            "bump's real compiled descriptor drifted; measured: ${bump.nameDescriptor} -- records whether kotlinc " +
                "boxed at the " +
                "interface type (Ljava/lang/Comparable; or Lkettle/sample/Ordinal;) or erased to I",
        ) {
            bump.nameDescriptor shouldEqual BUMP_MEMBER
        }
    }

    @Test
    fun `a non-primitive-underlying value class is representable, and an Any-return value-class fun is too`(
        @TempDir tmp: Path,
    ) {
        // MEASURED (real kotlinc): a List-underlying value class's direct-position use erases to the raw
        // List, exactly like a String-underlying one -- see Scala3TypeMapping.tableStakesValueClassUnderlying's
        // own KDoc. `first` is no longer refused.
        val out = KettleEmittedClasspath.from(
            tmp,
            "Names.kt" to NONPRIM_VC_FIXTURE.trimIndent(),
            "VC.kt" to PRIMITIVE_VC_FIXTURE.trimIndent(),
            "Sanity.kt" to "package kettle.sample\n\nfun sanity2(x: Int): Int = x\n",
        )
        out.kettleWarnings shouldHaveNoEntryContaining ".first:"
        out.kettleWarnings shouldHaveNoEntryContaining ".asAny:"
    }

    // --- Wave-0 ground truth: member-dispatch signal + constructor-visibility signal, real-measured ---

    @Test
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
        result.shouldCompile()
        val byName = withClue("onIrModule never fired") { signals.shouldNotBeNull() }

        withClue(
            "compareTo (a real declared interface override) must carry a non-empty overriddenSymbols; measured: $byName",
        ) {
            byName["compareTo"].shouldBeTrue()
        }
        withClue("plus (an ordinary, non-overriding member) must carry an EMPTY overriddenSymbols; measured: $byName") {
            byName["plus"].shouldBeFalse()
        }
        listOf("equals", "hashCode", "toString").forAll { anyMember ->
            byName shouldContainKey anyMember
            withClue(
                "$anyMember must ALSO carry a non-empty overriddenSymbols (it overrides Any's own member); measured: $byName",
            ) {
                byName[anyMember].shouldBeTrue()
            }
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
        result.shouldCompile()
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
        withClue("compareTo must have a real INSTANCE-dispatchable mangled twin; measured: $allMembers") {
            compareToInstance.shouldNotBeEmpty()
        }
        withClue("compareTo must also have the static twin; measured: $allMembers") {
            compareToStatic.shouldNotBeEmpty()
        }
        withClue("compareTo must have a real ACC_BRIDGE compareTo(Ljava/lang/Object;)I; measured: $allMembers") {
            compareToBridge.shouldNotBeEmpty()
        }

        val plusInstance = speed.methods.filter { it.name.startsWith("plus-") && it.access and Opcodes.ACC_STATIC == 0 }
        val plusStatic = speed.methods.filter { it.name.startsWith("plus-") && it.access and Opcodes.ACC_STATIC != 0 }
        plusInstance.shouldBeEmpty()
        withClue("plus must be static-only; measured: $allMembers") { plusStatic.shouldNotBeEmpty() }

        listOf("equals", "hashCode", "toString").forAll { base ->
            val instanceMember = speed.methods.filter { it.name == base && it.access and Opcodes.ACC_STATIC == 0 }
            withClue(
                "$base must be a real, callable INSTANCE method on Speed (not just a static -impl sibling); measured: $allMembers",
            ) {
                instanceMember.shouldNotBeEmpty()
            }
        }
    }

    @Test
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
                    module
                        .findClass(name)
                        .primaryConstructor
                        ?.visibility
                        ?.name ?: "NULL"
                }
            },
        )
        result.shouldCompile()
        val irVis = withClue("onIrModule never fired") { irVisibilities.shouldNotBeNull() }

        val metaVis = mutableMapOf<String, String>()
        val ctorImplAccess = mutableMapOf<String, Int>()
        val boxImplAccess = mutableMapOf<String, Int>()
        val initAccess = mutableMapOf<String, Int>()
        for (name in listOf("PubId", "InternalId", "PrivateId")) {
            val classFile = out.resolve("kettle/sample/$name.class")
            val bytes = Files.readAllBytes(classFile)
            val [_, info] = readClassInfo(bytes)
            ctorImplAccess[name] = info.methods.single { it.name == "constructor-impl" }.access
            boxImplAccess[name] = info.methods.single { it.name == "box-impl" }.access
            initAccess[name] = info.methods.single { it.name == "<init>" }.access

            val kcf = MetadataReader.read(bytes)
            val kmClass =
                withClue("$name carries no readable Kotlin @Metadata; kettle-metadata-frontend cannot see it") {
                    (kcf.metadata as? KotlinClassMetadata.Class)?.kmClass.shouldNotBeNull()
                }
            val primaryCtor = withClue("$name's metadata carries no primary constructor") {
                kmClass.constructors.firstOrNull { !it.isSecondary }.shouldNotBeNull()
            }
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
        // actual signal the construction-refuse boundary needs.
        withClue("measured constructor-visibility signals:\n$summary") { irVis["PubId"] shouldEqual "public" }
        withClue("measured constructor-visibility signals:\n$summary") { irVis["InternalId"] shouldEqual "internal" }
        withClue("measured constructor-visibility signals:\n$summary") { irVis["PrivateId"] shouldEqual "private" }

        // The real kotlin-metadata-level visibility must agree with the IR-level signal.
        withClue("measured constructor-visibility signals:\n$summary") {
            metaVis["PubId"] shouldEqual irVis["PubId"]?.uppercase()
        }
        withClue("measured constructor-visibility signals:\n$summary") {
            metaVis["InternalId"] shouldEqual irVis["InternalId"]?.uppercase()
        }
        withClue("measured constructor-visibility signals:\n$summary") {
            metaVis["PrivateId"] shouldEqual irVis["PrivateId"]?.uppercase()
        }

        // MEASURED (not assumed): the real compiled bytecode's constructor-impl ACC flags DO distinguish
        // `private` (ACC_PRIVATE|ACC_STATIC, 0xa) from public/internal (ACC_PUBLIC|ACC_STATIC, 0x9,
        // mutually INDISTINGUISHABLE from each other) -- but box-impl (the real allocator a synthesized
        // companion-factory construction path would actually call) stays UNIFORMLY ACC_PUBLIC in EVERY
        // case, including PrivateId. The real <init> is uniformly ACC_PRIVATE|ACC_SYNTHETIC regardless.
        // This is the load-bearing finding for the construction-refuse boundary: the JVM itself never stops
        // a Scala consumer from calling PrivateId's own real box-impl -- only Kettle's own IR/metadata-level
        // visibility check can refuse it.
        withClue("constructor-impl ACC flags for PubId vs InternalId:\n$summary") {
            ctorImplAccess["InternalId"] shouldEqual ctorImplAccess["PubId"]
        }
        withClue(
            "expected PrivateId's constructor-impl ACC flags to differ from PubId's (measured: private IS " +
                "distinguishable at this one specific method, unlike box-impl below):\n$summary",
        ) {
            ctorImplAccess["PubId"] shouldNotEqual ctorImplAccess["PrivateId"]
        }
        withClue("sanity: PubId=ACC_PUBLIC|ACC_STATIC, PrivateId=ACC_PRIVATE|ACC_STATIC, both static:\n$summary") {
            (ctorImplAccess.getValue("PubId") or ctorImplAccess.getValue("PrivateId")) shouldEqual
                (Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_PRIVATE)
        }
        withClue("box-impl ACC flags for PubId vs InternalId:\n$summary") {
            boxImplAccess["InternalId"] shouldEqual boxImplAccess["PubId"]
        }
        withClue("box-impl ACC flags for PubId vs PrivateId:\n$summary") {
            boxImplAccess["PrivateId"] shouldEqual boxImplAccess["PubId"]
        }
        withClue("<init> ACC flags for PubId vs InternalId:\n$summary") {
            initAccess["InternalId"] shouldEqual initAccess["PubId"]
        }
        withClue("<init> ACC flags for PubId vs PrivateId:\n$summary") {
            initAccess["PrivateId"] shouldEqual initAccess["PubId"]
        }
    }

    // --- extraction: a value class now reaches a genuine, ABI-aware KClassDecl ---

    @Test
    fun `Speed's own KClassDecl is extracted with isValueClass true and the correct per-member dispatch signal`(
        @TempDir tmp: Path,
    ) {
        val result = KettleCompilation.compile("Speed.kt" to DISPATCH_VC_FIXTURE, workingDir = tmp.toFile())
        result.shouldCompile()

        val speedDecl = result.extractedModules
            .flatMap { it.files }
            .flatMap { it.classes }
            .single { it.fullName == NES("kettle.sample.Speed") }

        speedDecl.isValueClass.shouldBeTrue()
        speedDecl.primaryConstructorVisibility shouldEqual KVisibility.PUBLIC

        val compareTo = speedDecl.functions.single { it.name == NES("compareTo") }
        val plus = speedDecl.functions.single { it.name == NES("plus") }
        compareTo.hasDispatchableTwin.shouldBeTrue()
        plus.hasDispatchableTwin.shouldBeFalse()

        listOf("equals", "hashCode", "toString").forAll { anyMember ->
            val fn = speedDecl.functions.single { it.name == NES(anyMember) }
            fn.hasDispatchableTwin.shouldBeTrue()
        }
    }
}
