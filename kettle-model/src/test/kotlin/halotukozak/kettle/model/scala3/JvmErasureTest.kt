package halotukozak.kettle.model.scala3

import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.JvmErasure.internalNameOf
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

/**
 * Pins two pieces of [JvmErasure] that neither of its callers tests by itself. `hostAliases` is consulted
 * ahead of the ordinary primitive/reference tables and is forwarded through alias expansion --
 * kettle-tasty-emitter's `JvmDescriptors` is the only caller that ever passes a non-empty one (its
 * `kotlincHost` flag). And only `scala.Array` itself erases to a JVM array descriptor: a type from another
 * package that shares the simple name `Array` keeps its own class descriptor. [JvmErasureBoundsTest] and
 * kettle-tasty-emitter's own `JvmDescriptorsTest` already pin the ordinary (empty-hostAliases) erasure
 * table row by row.
 */
class JvmErasureTest {
    @Test
    fun `hostAliases overrides the ordinary reference-alias table`() {
        Scala3TypeRef.NOTHING.descriptor() shouldEqual Descriptor("Lscala/runtime/Nothing$;")
        Scala3TypeRef.NOTHING.descriptor(
            emptyMap(),
            mapOf(NES("scala.Nothing") to Descriptor("Ljava/lang/Void;")),
        ) shouldEqual
            Descriptor("Ljava/lang/Void;")
    }

    @Test
    fun `hostAliases is forwarded through alias expansion`() {
        val aliasToNothing = Scala3TypeRef(NES("p"), NES("Never"), aliasExpansion = Scala3TypeRef.NOTHING)
        aliasToNothing.descriptor(emptyMap(), mapOf(NES("scala.Nothing") to Descriptor("Ljava/lang/Void;"))) shouldEqual
            Descriptor("Ljava/lang/Void;")
    }

    @Test
    fun `a row hostAliases does not name falls through to the ordinary tables unchanged`() {
        Scala3TypeRef.NULL.descriptor(
            emptyMap(),
            mapOf(NES("scala.Nothing") to Descriptor("Ljava/lang/Void;")),
        ) shouldEqual
            Descriptor("Lscala/runtime/Null$;")
    }

    @Test
    fun `a type named Array outside package scala erases to its own class descriptor`() {
        val userArray = Scala3TypeRef(NES("com.example"), NES("Array"), typeArguments = [Scala3TypeRef.INT])
        userArray.descriptor() shouldEqual Descriptor("Lcom/example/Array;")
    }

    // --- internalNameOf, every Scala3TypeRef shape ---

    @Test
    fun `internalNameOf for a top-level ref is the slash-joined package and simple name`() {
        val ref = Scala3TypeRef(NES("java.util"), NES("List"))
        JvmErasure.internalNameOf(ref) shouldEqual JvmInternalName("java/util/List")
    }

    @Test
    fun `internalNameOf for a two-level nested ref dollar-joins through the owner chain`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))
        val mid = Scala3TypeRef(null, NES("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, NES("Leaf"), owner = mid)
        JvmErasure.internalNameOf(leaf) shouldEqual JvmInternalName($$"a/b/Root$Mid$Leaf")
    }

    @Test
    fun `internalNameOf for an alias ref is its expansion's internal name`() {
        val alias = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        JvmErasure.internalNameOf(alias) shouldEqual JvmInternalName("java/lang/String")
    }

    @Test
    fun `internalNameOf for a type-param ref is the bare name`() {
        JvmErasure.internalNameOf(Scala3TypeRef.typeParam(NES("T"))) shouldEqual JvmInternalName("T")
    }

    // --- descriptor, every Scala3TypeRef shape ---

    @Test
    fun `descriptor for a top-level reference type is its class descriptor`() {
        Scala3TypeRef.STRING.descriptor() shouldEqual Descriptor("Ljava/lang/String;")
    }

    @Test
    fun `descriptor for a top-level primitive type is its one-letter code`() {
        Scala3TypeRef.INT.descriptor() shouldEqual Descriptor("I")
    }

    @Test
    fun `descriptor for a two-level nested ref is its dollar-joined class descriptor`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))
        val mid = Scala3TypeRef(null, NES("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, NES("Leaf"), owner = mid)
        leaf.descriptor() shouldEqual Descriptor($$"La/b/Root$Mid$Leaf;")
    }

    @Test
    fun `descriptor for an alias ref is its expansion's descriptor`() {
        val alias = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        alias.descriptor() shouldEqual Descriptor("Ljava/lang/String;")
    }

    @Test
    fun `descriptor for an unbounded type-param ref falls back to Object`() {
        Scala3TypeRef.typeParam(NES("T")).descriptor() shouldEqual Descriptor("Ljava/lang/Object;")
    }

    @Test
    fun `descriptor for a bounded type-param ref is the bound's descriptor`() {
        val ref = Scala3TypeRef.typeParam(NES("T"))
        ref.descriptor(typeParamBounds = mapOf(NES("T") to Scala3TypeRef.STRING)) shouldEqual
            Descriptor("Ljava/lang/String;")
    }

    @Test
    fun `descriptor for an applied non-array ref drops its type arguments`() {
        val ref = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])
        ref.descriptor() shouldEqual Descriptor("Ljava/util/List;")
    }

    @Test
    fun `descriptor for scala Array keeps its element type as an array descriptor`() {
        Scala3TypeRef.array(Scala3TypeRef.INT).descriptor() shouldEqual Descriptor("[I")
    }

    @Test
    fun `descriptor for scala Array of an AnyRef upper-bounded wildcard is an Object array`() {
        Scala3TypeRef.array(Scala3TypeRef.ANY_REF_WILDCARD).descriptor() shouldEqual Descriptor("[Ljava/lang/Object;")
    }

    @Test
    fun `a function type with an Any result erases to the same descriptor as one with an Object result`() {
        val functions = NES("kotlin.jvm.functions")
        val withAny = Scala3TypeRef(functions, NES("Function1"), typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.ANY])
        val withObject =
            Scala3TypeRef(functions, NES("Function1"), typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.OBJECT])
        withAny.descriptor() shouldEqual withObject.descriptor()
        withAny.descriptor() shouldEqual Descriptor("Lkotlin/jvm/functions/Function1;")
        Scala3TypeRef.array(withAny).descriptor() shouldEqual Scala3TypeRef.array(withObject).descriptor()
    }

    @Test
    fun `descriptor for a bare wildcard is its upper bound's descriptor`() {
        Scala3TypeRef.ANY_REF_WILDCARD.descriptor() shouldEqual Descriptor("Ljava/lang/Object;")
    }

    // --- `X.type` of a Kotlin object erases to the object's own class ---

    private val registry = Scala3TypeRef(NES("kettle.sample"), NES("Registry"))
    private val outerInner =
        Scala3TypeRef(null, NES("Inner"), owner = Scala3TypeRef(NES("kettle.sample"), NES("Outer")))
    private val topDeep = Scala3TypeRef(null, NES("Deep"), owner = Scala3TypeRef(NES("kettle.sample"), NES("Top")))

    @Test
    fun `an object singleton erases to the object's class`() {
        Scala3TypeRef.ModuleSingleton(registry).descriptor() shouldEqual Descriptor("Lkettle/sample/Registry;")
        Scala3TypeRef.ModuleSingleton(outerInner).descriptor() shouldEqual Descriptor("Lkettle/sample/Outer\$Inner;")
        Scala3TypeRef.ModuleSingleton(topDeep).descriptor() shouldEqual Descriptor("Lkettle/sample/Top\$Deep;")
    }

    @Test
    fun `a Scala module singleton erases to the module class`() {
        Scala3TypeRef.ModuleSingleton(registry, isScalaModule = true).descriptor() shouldEqual
            Descriptor("Lkettle/sample/Registry$;")
        Scala3TypeRef.ModuleSingleton(outerInner, isScalaModule = true).descriptor() shouldEqual
            Descriptor("Lkettle/sample/Outer\$Inner$;")
    }

    @Test
    fun `viewing objects as host classes keeps the object's own class at every depth`() {
        val singleton = Scala3TypeRef.ModuleSingleton(registry)
        singleton.withObjectsAsHostClasses().descriptor() shouldEqual Descriptor("Lkettle/sample/Registry;")
        Scala3TypeRef.array(singleton).withObjectsAsHostClasses().descriptor() shouldEqual
            Descriptor("[Lkettle/sample/Registry;")
        Scala3TypeRef.ModuleSingleton(outerInner).withObjectsAsHostClasses().descriptor() shouldEqual
            Descriptor("Lkettle/sample/Outer\$Inner;")
        Scala3TypeRef.INT.withObjectsAsHostClasses() shouldEqual Scala3TypeRef.INT
    }

    @Test
    fun `an array nested two thousand levels deep still erases`() {
        val depth = 2_000
        val nested = (1..depth).fold(Scala3TypeRef.INT) { element, _ -> Scala3TypeRef.array(element) }
        nested.descriptor() shouldEqual Descriptor("[".repeat(depth) + "I")
    }

    @Test
    fun `descriptor follows an array element chain 20000 deep on a 256 KiB stack`() {
        val ref = (1..DEPTH).fold(Scala3TypeRef.INT) { element, _ ->
            Scala3TypeRef(NES("scala"), NES("Array"), typeArguments = [element])
        }
        onSmallStack(STACK_BYTES) {
            ref.descriptor().toString() shouldEqual "[".repeat(DEPTH) + "I"
        }
    }

    @Test
    fun `internalNameOf follows an owner chain 20000 deep on a 256 KiB stack`() {
        val ref = (1..DEPTH).fold(Scala3TypeRef(NES("p"), NES("Root"))) { owner, _ ->
            Scala3TypeRef.Nested(owner, NES("a"))
        }
        onSmallStack(STACK_BYTES) {
            internalNameOf(ref).toString() shouldEqual "p/Root" + "\$a".repeat(DEPTH)
        }
    }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 20000
