@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter.Result.Ok
import halotukozak.kettle.emitter.reified.ReifiedClassVariantRewriter.Result.Skip
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.util.CheckClassAdapter
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.net.URLClassLoader
import java.util.function.Supplier
import kotlin.coroutines.Continuation
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import org.objectweb.asm.Type as AsmType

private const val HOSTS = "halotukozak.kettle.emitter.reified.CloneHosts"
private const val KTYPE = "Lkotlin/reflect/KType;"
private const val HOST_INTERNAL = "halotukozak/kettle/emitter/reified/CloneHosts"
private const val CLASS_TAG = "Lscala/reflect/ClassTag;"
private const val ORIGINAL_ROUTE = "halotukozak/kettle/emitter/reified/CloneHosts\$route\$1"

/**
 * Proves the cloner on real kotlinc output: the suspend lambdas and anonymous classes of the inline functions in
 * `CloneHosts` are rewritten into variants that take a `KType` (or a `ClassTag`), loaded and run on a real JVM.
 */
class AnonymousClassClonerTest {
    private val hostsClass: Class<*> = Class.forName(HOSTS)
    private val hostBytes: ByteArray = bytesOf(JvmInternalName(HOSTS.replace('.', '/'))).shouldNotBeNull()

    private fun bytesOf(name: JvmInternalName): ByteArray? =
        javaClass.classLoader.getResourceAsStream("$name.class")?.use { it.readBytes() }

    private fun hostOnly(name: JvmInternalName): ByteArray? =
        bytesOf(name).takeIf { name.toString().startsWith(HOSTS.replace('.', '/')) }

    private fun hostDescriptor(name: String): String =
        AsmType.getMethodDescriptor(hostsClass.declaredMethods.single { it.name == name })

    /** The host descriptor with one evidence parameter per entry of [evidence] after its own parameters. */
    private fun variantDescriptor(name: String, evidence: List<String>): String {
        val host = hostDescriptor(name)
        val at = host.lastIndexOf(')')
        return host.substring(0, at) + evidence.joinToString("") + host.substring(at)
    }

    private fun rewrite(
        name: String,
        reified: List<String>,
        kTypeParameters: Set<String> = emptySet(),
        hostClassBytes: (JvmInternalName) -> ByteArray? = ::hostOnly,
    ): ReifiedClassVariantRewriter.Result = ReifiedClassVariantRewriter.rewrite(
        hostBytes,
        NES(name),
        Descriptor(hostDescriptor(name)),
        reified.map { NES(it) },
        hostClassBytes = hostClassBytes,
        externalClassBytes = ::bytesOf,
        kTypeParameters = kTypeParameters.mapTo(mutableSetOf()) { NES(it) },
    )

    private class Variant(val facade: Any, val result: Ok) {
        fun clone(suffix: String): Class<*> =
            facade.javaClass.classLoader.loadClass("halotukozak.kettle.emitter.reified.CloneHosts$suffix")
    }

    private fun variant(
        name: String,
        reified: List<String>,
        evidence: List<String>,
        parent: ClassLoader = javaClass.classLoader,
    ): Variant {
        val kTypes = reified.filterIndexed { index, _ -> evidence[index] == KTYPE }.toSet()
        val result = rewrite(name, reified, kTypes)
        result.shouldBeInstanceOf<Ok>()
        val facade = loadVariantFacade(
            name,
            variantDescriptor(name, evidence),
            result.ops,
            Opcode.ARETURN,
            result.extraClasses,
            parent,
            javaClass.classLoader,
        )
        return Variant(facade, result)
    }

    private fun Any.call(name: String, vararg args: Any?): Any? =
        javaClass.methods.single { it.name == name }.invoke(this, *args)

    private fun tag(cls: Class<*>): Any {
        val companion = Class.forName("scala.reflect.ClassTag\$").getField("MODULE\$").get(null)
        return companion.javaClass.methods
            .single { it.name == "apply" }
            .invoke(companion, cls)
    }

    private fun kTypeOf(cls: Class<*>, vararg arguments: KType): KType = when {
        arguments.isEmpty() ->
            kotlin.jvm.internal.Reflection
                .typeOf(cls)

        else -> kotlin.jvm.internal.Reflection.typeOf(
            cls,
            *arguments.map { kotlin.reflect.KTypeProjection.invariant(it) }.toTypedArray(),
        )
    }

    private val userType = kTypeOf(CloneUser::class.java)
    private val listOfUser = kTypeOf(List::class.java, userType)
    private val body: suspend (Any?) -> String = { "body" }

    @Test
    fun `a suspend lambda that suspends twice is cloned and answers like the inlined original`() {
        val cloned = variant("route", listOf("T"), listOf(KTYPE))

        val lambda = cloned.facade.call("route", body, listOfUser).shouldNotBeNull()

        val expected = driveSuspend(route<List<CloneUser>> { "body" }, listOf(CloneUser()))
        driveSuspend(lambda, listOf(CloneUser())) shouldEqual expected
        val string = driveSuspend(cloned.facade.call("route", body, kTypeOf(String::class.java)).shouldNotBeNull(), "s")
        string shouldEqual driveSuspend(route<String> { "body" }, "s")
    }

    @Test
    fun `the unrewritten original of that lambda throws the reified call error`() {
        val error = shouldThrow<Throwable> {
            val original = hostsClass.getMethod("route", Function2::class.java).invoke(null, body).shouldNotBeNull()
            driveSuspend(original, listOf(CloneUser()))
        }

        generateSequence(error) { it.cause }
            .last()
            .shouldBeInstanceOf<UnsupportedOperationException>()
            .message
            .shouldNotBeNull() shouldContain "reified type parameter"
    }

    @Test
    fun `the clone re-creates itself and every class it names is a clone`() {
        val cloned = variant("route", listOf("T"), listOf(KTYPE))
        val lambda = cloned.facade.call("route", body, listOfUser).shouldNotBeNull()

        lambda.javaClass.name shouldEndWith "CloneHosts\$route\$1\$ct"
        val created = lambda.javaClass
            .getMethod("create", Any::class.java, Continuation::class.java)
            .invoke(lambda, listOf(CloneUser()), null)
            .shouldNotBeNull()
        created.javaClass.name shouldEndWith "CloneHosts\$route\$1\$ct"

        val bytes = cloned.result.extraClasses.getValue(JvmInternalName("$ORIGINAL_ROUTE\$ct"))
        val names = ClassNode().also { ClassReader(bytes).accept(it, 0) }.referencedClasses()
        names shouldContain "$ORIGINAL_ROUTE\$ct"
        names.filter { it == ORIGINAL_ROUTE }.shouldBeEmpty()
    }

    @Test
    fun `the forInline state machine of a suspend lambda is kept and refers to no original class`() {
        val cloned = variant("route", listOf("T"), listOf(KTYPE))
        val bytes = cloned.result.extraClasses.getValue(JvmInternalName("$ORIGINAL_ROUTE\$ct"))
        val node = ClassNode().also { ClassReader(bytes).accept(it, 0) }

        node.methods.map { it.name } shouldContain "invokeSuspend\$\$forInline"
        val forInline = node.methods.single { it.name == "invokeSuspend\$\$forInline" }
        val references = forInline.instructions.mapNotNull {
            when (it) {
                is TypeInsnNode -> it.desc
                is MethodInsnNode -> it.owner
                is FieldInsnNode -> it.owner
                else -> null
            }
        }
        references shouldContain "$ORIGINAL_ROUTE\$ct"
        references.filter { it == ORIGINAL_ROUTE }.shouldBeEmpty()
    }

    @Test
    fun `the cloned classes pass the bytecode checker and no longer call the reification intrinsics`() {
        val cloned = variant("route", listOf("T"), listOf(KTYPE))

        for ((name, bytes) in cloned.result.extraClasses) {
            val output = StringWriter()
            CheckClassAdapter.verify(ClassReader(bytes), javaClass.classLoader, false, PrintWriter(output))
            "$name: $output".trim() shouldEqual "$name:"
            val text = String(bytes, Charsets.ISO_8859_1)
            (text.contains("reifiedOperationMarker")) shouldEqual false
            (text.contains("needClassReification")) shouldEqual false
        }
    }

    @Test
    fun `a suspend lambda holding only an is-check and a class literal gets no KType parameter`() {
        for (evidence in listOf(CLASS_TAG, KTYPE)) {
            val cloned = variant("routeClass", listOf("T"), listOf(evidence))
            val lambda = cloned.facade
                .call(
                    "routeClass",
                    if (evidence == KTYPE) listOfUser else tag(List::class.java),
                ).shouldNotBeNull()

            driveSuspend(lambda, listOf(CloneUser())) shouldEqual "true:List"
            driveSuspend(lambda, "s") shouldEqual "false:List"
            cloned
                .clone("\$routeClass\$1\$ct")
                .declaredConstructors
                .single()
                .parameterTypes
                .toList() shouldContainExactly
                listOf(Continuation::class.java, Class::class.java, Class::class.java)
            cloned.result.kTypeParameters shouldContainExactly emptyList()
        }
    }

    @Test
    fun `a suspend lambda holding a typeOf marker takes the KType after the raw and boxed classes`() {
        val cloned = variant("route", listOf("T"), listOf(KTYPE))

        cloned
            .clone("\$route\$1\$ct")
            .declaredConstructors
            .single()
            .parameterTypes
            .toList() shouldContainExactly
            listOf(
                Function2::class.java,
                Continuation::class.java,
                Class::class.java,
                Class::class.java,
                KType::class.java,
            )
        cloned.result.kTypeParameters shouldContainExactly listOf(NES("T"))
    }

    @Test
    fun `two reified parameters keep their own KType through the state machine`() {
        val cloned = variant("routePair", listOf("A", "B"), listOf(KTYPE, KTYPE))
        val lambda = cloned.facade.call("routePair", kTypeOf(String::class.java), listOfUser).shouldNotBeNull()

        driveSuspend(lambda, listOf(CloneUser())) shouldEqual
            driveSuspend(routePair<String, List<CloneUser>>(), listOf(CloneUser()))
        driveSuspend(lambda, "s") shouldEqual driveSuspend(routePair<String, List<CloneUser>>(), "s")
    }

    @Test
    fun `a chain of anonymous classes passes the KType down to the innermost marker`() {
        val cloned = variant("chain", listOf("T"), listOf(KTYPE))
        val clones = cloned.result.extraClasses.keys
            .map { it.toString() }

        clones shouldContainExactlyInAnyOrder listOf(
            "halotukozak/kettle/emitter/reified/CloneHosts\$chain\$1\$ct",
            "halotukozak/kettle/emitter/reified/CloneHosts\$chain\$1\$get\$1\$ct",
            "halotukozak/kettle/emitter/reified/CloneHosts\$chain\$1\$get\$1\$get\$1\$ct",
        )
        for (suffix in listOf("\$chain\$1\$ct", "\$chain\$1\$get\$1\$ct", "\$chain\$1\$get\$1\$get\$1\$ct")) {
            cloned.clone(suffix).declaredFields.map { it.name } shouldContain "kettle\$ktype\$0"
        }
        val outer = cloned.facade.call("chain", listOfUser) as Supplier<*>
        val type = ((outer.get() as Supplier<*>).get() as Supplier<*>).get()
        type shouldEqual typeOf<List<CloneUser>>()
        val plain = cloned.facade.call("chain", userType) as Supplier<*>
        ((plain.get() as Supplier<*>).get() as Supplier<*>).get() shouldEqual typeOf<CloneUser>()
    }

    @Test
    fun `a suspend lambda reached through an anonymous class is cloned with the KType handed down`() {
        val cloned = variant("objectOverRoute", listOf("T"), listOf(KTYPE))
        val supplier = cloned.facade.call("objectOverRoute", listOfUser) as Supplier<*>

        driveSuspend(supplier.get().shouldNotBeNull()) shouldEqual typeOf<List<CloneUser>>().toString()
    }

    @Test
    fun `a suspend lambda holding a safe cast answers the value or null like the inlined original`() {
        val cloned = variant("routeSafe", listOf("T"), listOf(KTYPE))
        val lambda = cloned.facade.call("routeSafe", userType).shouldNotBeNull()
        val user = CloneUser()

        driveSuspend(lambda, user) shouldEqual user
        driveSuspend(lambda, "s") shouldEqual null
    }

    @Test
    fun `an anonymous class holding a safe cast is cloned and keeps the null semantics`() {
        val cloned = variant("safeMatcher", listOf("T"), listOf(CLASS_TAG))
        val matcher = cloned.facade.call("safeMatcher", tag(CloneUser::class.java)) as Probe

        matcher.probe(CloneUser()).toString() shouldContain "hit:"
        matcher.probe("s") shouldEqual "miss"
        matcher.probe(null) shouldEqual "miss"
    }

    @Test
    fun `a suspend lambda holding a nullable is-check and its negation accepts null like the inlined original`() {
        val cloned = variant("routeNullableIs", listOf("T"), listOf(CLASS_TAG))
        val lambda = cloned.facade.call("routeNullableIs", tag(String::class.java)).shouldNotBeNull()

        driveSuspend(lambda, null) shouldEqual "true:false"
        driveSuspend(lambda, "s") shouldEqual "true:false"
        driveSuspend(lambda, 1) shouldEqual "false:true"
    }

    @Test
    fun `an anonymous class holding a nullable is-check in a when is cloned and keeps the null semantics`() {
        val cloned = variant("nullableIsMatcher", listOf("T"), listOf(CLASS_TAG))
        val matcher = cloned.facade.call("nullableIsMatcher", tag(Integer.TYPE)) as Probe

        matcher.probe(null) shouldEqual "in"
        matcher.probe(3) shouldEqual "in"
        matcher.probe("s") shouldEqual "out"
    }

    /** `route$1` after [change], answered to the rewriter in place of the compiled class. */
    private fun refusalOf(change: (ClassNode) -> Unit): String {
        val original = JvmInternalName(ORIGINAL_ROUTE)
        val node = ClassNode().also { ClassReader(bytesOf(original).shouldNotBeNull()).accept(it, 0) }
        change(node)
        val changed = org.objectweb.asm
            .ClassWriter(0)
            .also { node.accept(it) }
            .toByteArray()
        val result = rewrite(
            "route",
            listOf("T"),
            setOf("T"),
            hostClassBytes = { if (it == original) changed else hostOnly(it) },
        )
        return result.shouldBeInstanceOf<Skip>().reason
    }

    @Test
    fun `the continuations of a suspend collect in nested anonymous classes are cloned and filter by the reified type`() {
        val cloned = variant("keepInstances", listOf("R"), listOf(KTYPE))
        val source = sourceOf("a", 1, "b", 2.0)

        val filtered = cloned.facade.call("keepInstances", source, kTypeOf(String::class.java)).shouldNotBeNull()

        collectAll(filtered as CloneSource) shouldContainExactly listOf("a", "b")
        val originals = cloned.result.extraClasses.values.flatMap { bytes ->
            ClassNode()
                .also { ClassReader(bytes).accept(it, 0) }
                .referencedClasses()
                .filter { it.startsWith("$HOST_INTERNAL\$keepInstances") && !it.endsWith("\$ct") }
        }
        originals.shouldBeEmpty()
    }

    @Test
    fun `a combine over an array factory and a suspend transform in an anonymous source is cloned and builds a typed array`() {
        val cloned = variant("combineAll", listOf("T"), listOf(CLASS_TAG))
        val sources = listOf(typedSourceOf("a"), typedSourceOf("b"))
        val transform = arrayDescriber()

        val combined = cloned.facade.call("combineAll", sources, transform, tag(String::class.java)).shouldNotBeNull()

        collectTyped(combined as TypedSource<*>) shouldContainExactly listOf("String[]a+b")
    }

    @Test
    fun `a suspend lambda with a second constructor is refused`() {
        val reason = refusalOf { node ->
            node.methods.add(MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null))
        }

        reason shouldContain "suspend lambda"
        reason shouldContain "constructor"
    }

    @Test
    fun `a suspend lambda whose create does not instantiate itself is refused`() {
        val reason = refusalOf { node ->
            node.methods.filter { it.name == "create" }.forEach { create ->
                create.instructions.forEach { insn ->
                    if (insn is TypeInsnNode && insn.opcode == Opcodes.NEW) insn.desc = "$ORIGINAL_ROUTE\$other"
                }
            }
        }

        reason shouldContain "suspend lambda"
        reason shouldContain "create"
    }

    private fun ClassNode.referencedClasses(): List<String> = buildList {
        add(name)
        for (method in methods) {
            for (insn in method.instructions) {
                when (insn) {
                    is TypeInsnNode -> add(insn.desc)
                    is MethodInsnNode -> add(insn.owner)
                    is FieldInsnNode -> add(insn.owner)
                    else -> {}
                }
            }
        }
    }

    private fun isolatedLoader(withKotlinReflect: Boolean): URLClassLoader {
        val stdlib = Unit::class.java.protectionDomain.codeSource.location
        val classes = hostsClass.protectionDomain.codeSource.location
        val reflect = System
            .getProperty("kettle.kotlinReflect.jar")
            .shouldNotBeNull()
            .split(File.pathSeparator)
            .filter { it.contains("kotlin-reflect") }
            .map { File(it).toURI().toURL() }
        reflect.size shouldEqual 1
        val urls = listOf(stdlib, classes) + if (withKotlinReflect) reflect else emptyList()
        return URLClassLoader(urls.toTypedArray(), ClassLoader.getPlatformClassLoader())
    }

    /** The nullable `typeOf` of a cloned lambda, run in an isolated loader, against kotlinc's own `typeOf<T?>()` there. */
    private fun nullableInLoader(withKotlinReflect: Boolean): List<Pair<Any?, Any?>> {
        val loader = isolatedLoader(withKotlinReflect)
        val hosts = loader.loadClass(HOSTS)
        val cloned = variant("routeNullable", listOf("T"), listOf(KTYPE), parent = loader)

        fun static(name: String, vararg args: Any?): Any? =
            hosts.methods.first { it.name == name && it.parameterCount == args.size }.invoke(null, *args)
        return listOf(
            "stringType" to "nullableStringType",
            "listOfUserType" to "nullableListOfUserType",
        ).map { (evidence, expected) ->
            val lambda = cloned.facade.call("routeNullable", static(evidence)).shouldNotBeNull()
            static("driveSuspend", lambda, emptyArray<Any?>()) to static(expected)
        }
    }

    @Test
    fun `a nullable typeOf in a cloned lambda equals kotlinc typeOf without kotlin-reflect`() {
        val rows = nullableInLoader(withKotlinReflect = false)

        for ((actual, expected) in rows) {
            actual shouldEqual expected
            expected shouldEqual actual
            actual.hashCode() shouldEqual expected.hashCode()
            expected.shouldNotBeNull().javaClass.name shouldContain "TypeReference"
        }
    }

    @Test
    fun `a nullable typeOf in a cloned lambda equals kotlinc typeOf with kotlin-reflect`() {
        val rows = nullableInLoader(withKotlinReflect = true)

        for ((actual, expected) in rows) {
            actual shouldEqual expected
            expected shouldEqual actual
            actual.hashCode() shouldEqual expected.hashCode()
            expected.shouldNotBeNull().javaClass.name shouldNotContain "TypeReference"
        }
    }
}
