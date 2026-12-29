package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3In
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource

class Scala3TypeMappingTest {
    @Test
    fun `kotlin Int maps to scala Int`() {
        val result = KTypeRef.INT.toScala3In([])
        result shouldEqual Scala3TypeRef.INT
    }

    @Test
    fun `kotlin Any maps to the shared OBJECT constant`() {
        val result = KTypeRef.ANY.toScala3In([])
        result shouldEqual Scala3TypeRef.OBJECT
    }

    @Test
    fun `kotlin String maps to java lang String`() {
        val result = KTypeRef.STRING.toScala3In([])
        result shouldEqual Scala3TypeRef.STRING
    }

    @Test
    fun `every builtin maps to its documented Scala 3 target`() {
        val expected = mapOf(
            "kotlin.Any" to "java.lang.Object",
            "kotlin.Unit" to "scala.Unit",
            "kotlin.Nothing" to "scala.Nothing",
            "kotlin.Int" to "scala.Int",
            "kotlin.Long" to "scala.Long",
            "kotlin.Short" to "scala.Short",
            "kotlin.Byte" to "scala.Byte",
            "kotlin.Boolean" to "scala.Boolean",
            "kotlin.Char" to "scala.Char",
            "kotlin.Float" to "scala.Float",
            "kotlin.Double" to "scala.Double",
            "kotlin.String" to "java.lang.String",
            "kotlin.CharSequence" to "java.lang.CharSequence",
            "kotlin.Comparable" to "java.lang.Comparable",
            "kotlin.Enum" to "java.lang.Enum",
            "kotlin.Throwable" to "java.lang.Throwable",
            "kotlin.Cloneable" to "java.lang.Cloneable",
            "kotlin.Number" to "java.lang.Number",
            "kotlin.Annotation" to "java.lang.annotation.Annotation",
            "kotlin.collections.Iterable" to "java.lang.Iterable",
            "kotlin.collections.MutableIterable" to "java.lang.Iterable",
            "kotlin.collections.Iterator" to "java.util.Iterator",
            "kotlin.collections.MutableIterator" to "java.util.Iterator",
            "kotlin.collections.Collection" to "java.util.Collection",
            "kotlin.collections.MutableCollection" to "java.util.Collection",
            "kotlin.collections.List" to "java.util.List",
            "kotlin.collections.MutableList" to "java.util.List",
            "kotlin.collections.Set" to "java.util.Set",
            "kotlin.collections.MutableSet" to "java.util.Set",
            "kotlin.collections.Map" to "java.util.Map",
            "kotlin.collections.MutableMap" to "java.util.Map",
            "kotlin.collections.ListIterator" to "java.util.ListIterator",
            "kotlin.collections.MutableListIterator" to "java.util.ListIterator",
            "kotlin.collections.Map.Entry" to "java.util.Map.Entry",
            "kotlin.collections.MutableMap.MutableEntry" to "java.util.Map.Entry",
        )
        Scala3TypeMapping.builtinNames shouldEqual expected.keys.mapTo(mutableSetOf()) { NES(it) }
        expected.forAll { (kotlinName, scalaName) ->
            // Two keys above are themselves nested classifiers (a dotted simpleName, e.g. "Map.Entry") --
            // "kotlin.collections" is the only multi-segment builtin package in this table, so peeling it
            // off first (when present) reconstructs the real packageName/simpleName split every front end
            // actually produces, instead of naively splitting on the LAST dot.
            val [pkg, simple] = if (kotlinName.startsWith("kotlin.collections.")) {
                "kotlin.collections" to kotlinName.removePrefix("kotlin.collections.")
            } else {
                kotlinName.substringBeforeLast('.') to kotlinName.substringAfterLast('.')
            }
            val ref = KTypeRef(NES(pkg), NES(simple))
            ref.toScala3In([]).dottedName shouldEqual NES(scalaName)
        }
    }

    @Test
    fun `user type maps identity`() {
        val result = KTypeRef(NES("com.example"), NES("Widget")).toScala3In([])
        result shouldEqual Scala3TypeRef(NES("com.example"), NES("Widget"))
    }

    @Test
    fun `a flagged object reference maps to a module singleton, the unflagged one stays an ordinary reference`() {
        val flagged = KTypeRef(NES("kettle.sample"), NES("Registry"), isObject = true).toScala3In([])
        flagged shouldEqual Scala3TypeRef.ModuleSingleton(Scala3TypeRef(NES("kettle.sample"), NES("Registry")))
        flagged.descriptor() shouldEqual Descriptor("Lkettle/sample/Registry;")

        val unflagged = KTypeRef(NES("kettle.sample"), NES("Registry")).toScala3In([])
        unflagged shouldEqual Scala3TypeRef(NES("kettle.sample"), NES("Registry"))
        unflagged.descriptor() shouldEqual Descriptor("Lkettle/sample/Registry;")
    }

    @Test
    fun `a flagged nested object reference keeps its owner chain inside the module singleton`() {
        val nested = KTypeRef(NES("kettle.sample"), NES("Outer.Inner"), isObject = true).toScala3In([])
        nested shouldEqual Scala3TypeRef.ModuleSingleton(
            Scala3TypeRef(null, NES("Inner"), owner = Scala3TypeRef(NES("kettle.sample"), NES("Outer"))),
        )
        nested.descriptor() shouldEqual Descriptor("Lkettle/sample/Outer\$Inner;")

        val deep = KTypeRef(NES("kettle.sample"), NES("Top.Deep"), isObject = true).toScala3In([])
        deep.descriptor() shouldEqual Descriptor("Lkettle/sample/Top\$Deep;")
    }

    @Test
    fun `an object reference inside a type argument stays a module singleton`() {
        val list = KTypeRef(
            NES("kotlin.collections"),
            NES("List"),
            typeArguments = [KTypeRef(NES("kettle.sample"), NES("Registry"), isObject = true)],
        ).toScala3In([])
        list.typeArguments.single() shouldEqual
            Scala3TypeRef.ModuleSingleton(Scala3TypeRef(NES("kettle.sample"), NES("Registry")))
    }

    @Test
    fun `Unit and Nothing never take the module singleton path even when flagged as objects`() {
        KTypeRef(NES("kotlin"), NES("Unit"), isObject = true).toScala3In([]) shouldEqual Scala3TypeRef.UNIT
        KTypeRef(NES("kotlin"), NES("Nothing"), isObject = true).toScala3In([]) shouldEqual Scala3TypeRef.NOTHING
    }

    @Test
    fun `a nullable Nothing maps to Null`() {
        KTypeRef(NES("kotlin"), NES("Nothing"), isNullable = true).toScala3In([]) shouldEqual Scala3TypeRef.NULL
    }

    @Test
    fun `an unflagged companion reference stays an ordinary reference`() {
        val companion = KTypeRef(NES("kettle.sample"), NES("Widget.Companion")).toScala3In([])
        companion shouldEqual Scala3TypeRef(
            null,
            NES("Companion"),
            owner = Scala3TypeRef(NES("kettle.sample"), NES("Widget")),
        )
    }

    @Test
    fun `a nullable object reference keeps the ordinary reference`() {
        val nullable = KTypeRef(NES("kettle.sample"), NES("Registry"), isObject = true, isNullable = true)
            .toScala3In([])
        nullable shouldEqual Scala3TypeRef(NES("kettle.sample"), NES("Registry"))
    }

    @Test
    fun `type parameter reference maps to typeParam`() {
        val result = KTypeRef.typeParameter(NES("T")).toScala3In([])
        result shouldEqual Scala3TypeRef.typeParam(NES("T"))
        result.isTypeParamRef.shouldBeTrue()
        result.packageName.shouldBeNull()
    }

    @Test
    fun `nullability is discarded for reference types`() {
        val nullable = KTypeRef(NES("kotlin"), NES("String"), isNullable = true).toScala3In([])
        val nonNullable = KTypeRef(NES("kotlin"), NES("String"), isNullable = false).toScala3In([])
        nullable shouldEqual nonNullable
    }

    @Test
    fun `a nullable Kotlin primitive boxes to its real java-lang wrapper class`() {
        // A nullable Int? boxes to java.lang.Integer at the real compiled JVM level, unlike a non-nullable
        // Int which stays the primitive scala.Int -- discarding nullability here would pickle a TASTY
        // signature the real compiled method does not have.
        val nullableInt = KTypeRef(NES("kotlin"), NES("Int"), isNullable = true).toScala3In([])
        nullableInt shouldEqual Scala3TypeRef.INTEGER
        val nonNullableInt = KTypeRef(NES("kotlin"), NES("Int"), isNullable = false).toScala3In([])
        nonNullableInt shouldEqual Scala3TypeRef.INT

        val nullableBoolean = KTypeRef(NES("kotlin"), NES("Boolean"), isNullable = true).toScala3In([])
        nullableBoolean shouldEqual Scala3TypeRef.BOOLEAN_BOXED

        val nullableChar = KTypeRef(NES("kotlin"), NES("Char"), isNullable = true).toScala3In([])
        nullableChar shouldEqual Scala3TypeRef.CHARACTER
    }

    // An ordinary applied type maps recursively via the pickler's APPLIEDtpt writer (appliedType()). A
    // user (non-BUILTINS) type is used here deliberately -- kotlin.collections.List is itself a BUILTINS
    // entry, covered by its own dedicated test below; this one keeps testing the generic
    // identity-preserving applied-type path.
    @Test
    fun `applied generic type maps with its argument mapped recursively`() {
        val ref = KTypeRef(NES("com.example"), NES("Box"), typeArguments = [KTypeRef.STRING])
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        val result = ref.toScala3In([])
        result.packageName shouldEqual NES("com.example")
        result.simpleName shouldEqual NES("Box")
        result.typeArguments shouldEqual listOf(Scala3TypeRef.STRING)
        result.isApplied.shouldBeTrue()
    }

    // kotlin.collections.List erases to the real java.util.List at the JVM level (Kotlin's official
    // Java-interop "mapped types" table) -- the same shape of bug kotlin.FunctionN had.
    @Test
    fun `kotlin collections List maps to the real java util List`() {
        val ref = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.STRING])
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        val result = ref.toScala3In([])
        result.packageName shouldEqual NES("java.util")
        result.simpleName shouldEqual NES("List")
        result.typeArguments shouldEqual listOf(Scala3TypeRef.STRING)
    }

    // A nested-class dotted simple name (`Either.Left`) is representable -- it maps to an owner-qualified
    // Scala3TypeRef via ownerQualified, reusing the same THIS/TYPEREF/TERMREFpkg chain Mirror.Product
    // already uses. Only a dot chain containing a non-identifier segment stays refused (the next test).
    @Test
    fun `nested-class dotted simple name maps to an owner-qualified reference`() {
        val ref = KTypeRef(NES("com.example"), NES("Outer.Inner"))
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        val result = ref.toScala3In([])
        result.simpleName shouldEqual NES("Inner")
        result.packageName.shouldBeNull()
        result.owner shouldEqual Scala3TypeRef(NES("com.example"), NES("Outer"))
        result.isNested.shouldBeTrue()
    }

    @Test
    fun `a deeper nested-class dotted simple name recurses its owner chain`() {
        val ref = KTypeRef(NES("com.example"), NES("A.B.C"))
        val result = ref.toScala3In([])
        result.simpleName shouldEqual NES("C")
        result.owner shouldEqual Scala3TypeRef(null, NES("B"), owner = Scala3TypeRef(NES("com.example"), NES("A")))
    }

    // GREEN-first pin: a Kotlin companion type reference already erases correctly through the same
    // owner-qualified chain `Either.Left` uses -- this is the reference side Plan 02's spike confirmed
    // needs zero change; only the declaration side (the companion handle itself) is new.
    @Test
    fun `a Kotlin companion type reference stays owner-qualified and erases to the real companion class`() {
        val ref = KTypeRef(NES("org.http4k.websocket"), NES("WsMessage.Companion"))
        val result = ref.toScala3In([])
        result shouldEqual
            Scala3TypeRef(
                null,
                NES("Companion"),
                owner = Scala3TypeRef(NES("org.http4k.websocket"), NES("WsMessage")),
            )
        JvmErasure.internalNameOf(result) shouldEqual JvmInternalName($$"org/http4k/websocket/WsMessage$Companion")
    }

    @Test
    fun `a nested-class reference with a non-identifier segment stays unrepresentable`() {
        val ref = KTypeRef(NES("com.example"), NES("Outer.9Inner"))
        val reason = Scala3TypeMapping.unrepresentableReason(ref)
        reason.shouldNotBeNull()
        reason shouldContain "nested-class reference"
        shouldThrow<IllegalArgumentException> { ref.toScala3In([]) }
    }

    @Test
    fun `representable references have no reason`() {
        Scala3TypeMapping.unrepresentableReason(KTypeRef.ANY).shouldBeNull()
        Scala3TypeMapping.unrepresentableReason(KTypeRef(NES("com.example"), NES("Widget"))).shouldBeNull()
        Scala3TypeMapping.unrepresentableReason(KTypeRef.typeParameter(NES("T"))).shouldBeNull()
        Scala3TypeMapping.unrepresentableReason(KTypeRef(NES("com.example"), NES("Outer.Inner"))).shouldBeNull()
    }

    @Test
    fun `toScala3 throws for an unrepresentable reference`() {
        val ref = KTypeRef(NES("kettle.sample"), NES("Outer.Weird name"))
        shouldThrow<IllegalArgumentException> { ref.toScala3In([]) }
        Scala3TypeMapping.unrepresentableReason(ref).shouldNotBeNull()
    }

    // A Kotlin function type (`kotlin.FunctionN`, the source-level marker IrModuleExtractor reads) maps
    // to the real `kotlin.jvm.functions.FunctionN` class, the one Kotlin's own backend actually lowers a
    // call site to.
    @Test
    fun `a Kotlin function type maps to the real kotlin jvm functions package`() {
        val ref = KTypeRef(
            NES("kotlin"),
            NES("Function1"),
            typeArguments = [KTypeRef.INT, KTypeRef.INT],
        )
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        val result = ref.toScala3In([])
        result.packageName shouldEqual NES("kotlin.jvm.functions")
        result.simpleName shouldEqual NES("Function1")
        result.typeArguments shouldEqual listOf(Scala3TypeRef.INT, Scala3TypeRef.INT)
    }

    @Test
    fun `a Kotlin function type of any arity maps, including zero-arg Function0`() {
        val ref = KTypeRef(NES("kotlin"), NES("Function0"), typeArguments = [KTypeRef.STRING])
        val result = ref.toScala3In([])
        result.packageName shouldEqual NES("kotlin.jvm.functions")
        result.simpleName shouldEqual NES("Function0")
    }

    private fun functionType(arity: Int): KTypeRef = KTypeRef(
        NES("kotlin"),
        NES("Function$arity"),
        typeArguments = List(arity) { KTypeRef.INT } + KTypeRef.STRING,
    )

    @Test
    fun `a Kotlin function type of arity 22 keeps its numbered class and every type argument`() {
        val result = functionType(22).toScala3In([])
        result.packageName shouldEqual NES("kotlin.jvm.functions")
        result.simpleName shouldEqual NES("Function22")
        result.typeArguments shouldEqual List(22) { Scala3TypeRef.INT } + Scala3TypeRef.STRING
    }

    // kotlin-stdlib ships Function0 .. Function22 and the single vararg `FunctionN<R>`; a function type with
    // more than 22 parameters is lowered to that one interface, so no numbered class exists above 22.
    @ParameterizedTest
    @ValueSource(ints = [23, 30, 255])
    fun `a Kotlin function type above arity 22 maps to the vararg FunctionN keeping only the result`(arity: Int) {
        val ref = functionType(arity)
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        val result = ref.toScala3In([])
        result.packageName shouldEqual NES("kotlin.jvm.functions")
        result.simpleName shouldEqual NES("FunctionN")
        result.typeArguments shouldEqual [Scala3TypeRef.STRING]
    }

    @Test
    fun `a function type above arity 22 nested as a type argument maps recursively`() {
        val ref = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [functionType(23)])
        val inner = ref.toScala3In([]).typeArguments.single()
        inner.simpleName shouldEqual NES("FunctionN")
        inner.typeArguments shouldEqual [Scala3TypeRef.STRING]
    }

    @Test
    fun `a function-type-typed argument inside another type maps recursively too`() {
        // e.g. Kotlin's `List<(Int) -> Int>` -- the function type is a TYPE ARGUMENT, not the head reference.
        val ref = KTypeRef(
            NES("kotlin.collections"),
            NES("List"),
            typeArguments = [
                KTypeRef(
                    NES("kotlin"),
                    NES("Function1"),
                    typeArguments = [KTypeRef.INT, KTypeRef.INT],
                ),
            ],
        )
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        val result = ref.toScala3In([])
        result.typeArguments.single().packageName shouldEqual NES("kotlin.jvm.functions")
        result.typeArguments.single().simpleName shouldEqual NES("Function1")
    }

    private fun functionOf(vararg arguments: KTypeRef): KTypeRef =
        KTypeRef(NES("kotlin"), NES("Function${arguments.size - 1}"), typeArguments = arguments.toList())

    @Test
    fun `a function type with an Any result keeps scala Any in the result slot`() {
        val result = functionOf(KTypeRef.INT, KTypeRef.ANY).toScala3In([])
        result.simpleName shouldEqual NES("Function1")
        result.typeArguments shouldEqual [Scala3TypeRef.INT, Scala3TypeRef.ANY]
    }

    @Test
    fun `a function type with a nullable Any result keeps scala Any in the result slot`() {
        val result = functionOf(KTypeRef.ANY.copy(isNullable = true)).toScala3In([])
        result.typeArguments shouldEqual [Scala3TypeRef.ANY]
    }

    @Test
    fun `a function type with a zero-arity Any result keeps scala Any`() {
        functionOf(KTypeRef.ANY).toScala3In([]).typeArguments shouldEqual [Scala3TypeRef.ANY]
    }

    @Test
    fun `a function type with an Any parameter keeps Object in the parameter slot`() {
        val result = functionOf(KTypeRef.ANY, KTypeRef.UNIT).toScala3In([])
        result.typeArguments.first() shouldEqual Scala3TypeRef.OBJECT
    }

    @Test
    fun `a function type with a String result is unchanged`() {
        functionOf(KTypeRef.INT, KTypeRef.STRING).toScala3In([]).typeArguments shouldEqual
            [Scala3TypeRef.INT, Scala3TypeRef.STRING]
    }

    @Test
    fun `a bare Any outside a function result slot still maps to Object`() {
        KTypeRef.ANY.toScala3In([]) shouldEqual Scala3TypeRef.OBJECT
        val list = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.ANY]).toScala3In([])
        list.typeArguments shouldEqual [Scala3TypeRef.OBJECT]
    }

    @Test
    fun `the Any result of a suspend function type keeps the Object of the coroutine protocol`() {
        val suspendType = KTypeRef.suspendFunction([KTypeRef.INT], KTypeRef.ANY, isNullable = false)
        suspendType.toScala3In([]).typeArguments.last() shouldEqual Scala3TypeRef.OBJECT
    }

    @Test
    fun `a function type above arity 22 with an Any result keeps scala Any`() {
        val arguments = List(23) { KTypeRef.INT } + KTypeRef.ANY
        val ref = KTypeRef(NES("kotlin"), NES("Function23"), typeArguments = arguments)
        ref.toScala3In([]).typeArguments shouldEqual [Scala3TypeRef.ANY]
    }

    @Test
    fun `a function type with an Any result is an Any result at every shared arity`() {
        for (arity in 0..22) {
            val parameters = List(arity) { KTypeRef.INT }
            val result = KTypeRef(NES("kotlin"), NES("Function$arity"), typeArguments = parameters + KTypeRef.ANY)
                .toScala3In([])
            result.typeArguments.last() shouldEqual Scala3TypeRef.ANY
            result.typeArguments.size shouldEqual arity + 1
        }
    }

    @Test
    fun `a non-function type named similarly is not mistaken for a Kotlin function type`() {
        // Guards isKotlinFunctionType's own package+regex check: only "kotlin" package, only "FunctionN".
        val wrongPackage = KTypeRef(NES("com.example"), NES("Function1"))
        wrongPackage.toScala3In([]) shouldEqual Scala3TypeRef(NES("com.example"), NES("Function1"))
        val wrongName = KTypeRef(NES("kotlin"), NES("FunctionLike"))
        wrongName.toScala3In([]) shouldEqual Scala3TypeRef(NES("kotlin"), NES("FunctionLike"))
    }

    // `kotlin.reflect.KFunctionN` has no `.class` file for any arity either: kotlinc erases every arity to
    // the single `kotlin.reflect.KFunction<R>`, the same bug shape `isKotlinFunctionType` already fixed for
    // `kotlin.FunctionN`.

    @Test
    fun `a kotlin reflect KFunctionN type collapses to the real arity-less KFunction`() {
        val ref = KTypeRef(
            NES("kotlin.reflect"),
            NES("KFunction1"),
            typeArguments = [KTypeRef.INT, KTypeRef.INT],
        )
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        val result = ref.toScala3In([])
        result.packageName shouldEqual NES("kotlin.reflect")
        result.simpleName shouldEqual NES("KFunction")
        result.typeArguments shouldEqual [Scala3TypeRef.INT]
    }

    @Test
    fun `a zero-arg KFunction0 collapses keeping only its return-type argument`() {
        val ref = KTypeRef(NES("kotlin.reflect"), NES("KFunction0"), typeArguments = [KTypeRef.STRING])
        val result = ref.toScala3In([])
        result.simpleName shouldEqual NES("KFunction")
        result.typeArguments shouldEqual [KTypeRef.STRING.toScala3In([])]
    }

    @Test
    fun `a KFunction1 with every slot star-projected keeps a wildcard result argument`() {
        val ref = KTypeRef(NES("kotlin.reflect"), NES("KFunction1"))
        val result = ref.toScala3In([])
        result.simpleName shouldEqual NES("KFunction")
        result.typeArguments shouldEqual [Scala3TypeRef.ANY_REF_WILDCARD]
    }

    @Test
    fun `a KFunction2 collapse keeps only the last (return-type) argument`() {
        val ref = KTypeRef(
            NES("kotlin.reflect"),
            NES("KFunction2"),
            typeArguments = [
                KTypeRef.INT,
                KTypeRef.STRING,
                KTypeRef.BOOLEAN,
            ],
        )
        val result = ref.toScala3In([])
        result.typeArguments shouldEqual [KTypeRef.BOOLEAN.toScala3In([])]
    }

    @Test
    fun `a KFunctionN nested as a type argument collapses recursively`() {
        val ref = KTypeRef(
            NES("kotlin.collections"),
            NES("List"),
            typeArguments = [
                KTypeRef(
                    NES("kotlin.reflect"),
                    NES("KFunction1"),
                    typeArguments = [KTypeRef.INT, KTypeRef.INT],
                ),
            ],
        )
        val result = ref.toScala3In([])
        val inner = result.typeArguments.single()
        inner.simpleName shouldEqual NES("KFunction")
        inner.typeArguments shouldEqual [Scala3TypeRef.INT]
    }

    @Test
    fun `KFunctionN collapse negative controls -- KPropertyN, already-arity-less KFunction and a lookalike package stay unchanged`() {
        val property = KTypeRef(
            NES("kotlin.reflect"),
            NES("KProperty1"),
            typeArguments = [KTypeRef(NES("kettle.sample"), NES("X")), KTypeRef.INT],
        )
        val propertyResult = property.toScala3In([])
        propertyResult.simpleName shouldEqual NES("KProperty1")
        propertyResult.typeArguments shouldHaveSize 2

        val alreadyArityLess = KTypeRef(
            NES("kotlin.reflect"),
            NES("KFunction"),
            typeArguments = [KTypeRef.INT, KTypeRef.INT],
        )
        val arityLessResult = alreadyArityLess.toScala3In([])
        arityLessResult.simpleName shouldEqual NES("KFunction")
        arityLessResult.typeArguments shouldHaveSize 2

        val otherPackage = KTypeRef(
            NES("other.pkg"),
            NES("KFunction1"),
            typeArguments = [KTypeRef.INT, KTypeRef.INT],
        )
        val otherPackageResult = otherPackage.toScala3In([])
        otherPackageResult.packageName shouldEqual NES("other.pkg")
        otherPackageResult.simpleName shouldEqual NES("KFunction1")
    }

    // A table-stakes @JvmInline value class erases to its underlying primitive/String at a direct
    // non-nullable parameter/return position -- via tableStakesValueClassUnderlying, not toScala3, so the
    // unrepresentableReason refusal chain is unaffected and every non-table-stakes shape stays refused.

    private fun meters(nullable: Boolean = false, underlying: KTypeRef = KTypeRef.DOUBLE) = KTypeRef(
        NES("kettle.sample"),
        NES("Meters"),
        isValueClass = true,
        isNullable = nullable,
        valueClassUnderlying = underlying,
    )

    @Test
    fun `a primitive-underlying value class erases to its underlying Scala type`() {
        Scala3TypeMapping.tableStakesValueClassUnderlying(meters()) shouldEqual Scala3TypeRef.DOUBLE
    }

    @Test
    fun `a String-underlying value class erases exactly as toScala3 maps kotlin String`() {
        val name =
            KTypeRef(NES("kettle.sample"), NES("Name"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)
        Scala3TypeMapping.tableStakesValueClassUnderlying(name) shouldEqual KTypeRef.STRING.toScala3In([])
    }

    @Test
    fun `a nullable value class does not erase`() {
        Scala3TypeMapping.tableStakesValueClassUnderlying(meters(nullable = true)).shouldBeNull()
    }

    @Test
    fun `a value class with a non-primitive but representable underlying erases too`() {
        // MEASURED (real kotlinc): `value class Names(val all: List<String>)` used at a direct position
        // (`fun first(n: Names): String`) compiles to a mangled host taking the raw `List<String>` --
        // constructor-impl is identity for ANY representable reference-typed underlying, not only String.
        val names = KTypeRef(
            NES("kettle.sample"),
            NES("Names"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef(
                NES("kotlin.collections"),
                NES("List"),
                typeArguments = [KTypeRef.STRING],
            ),
        )
        Scala3TypeMapping.tableStakesValueClassUnderlying(names) shouldEqual
            KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.STRING]).toScala3In([])
    }

    @Test
    fun `a value class whose underlying is itself a value class walks the chain to the root Int`() {
        val nested = KTypeRef(
            NES("kettle.sample"),
            NES("Outer"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef(
                NES("kettle.sample"),
                NES("Inner"),
                isValueClass = true,
                valueClassUnderlying = KTypeRef.INT,
            ),
        )
        Scala3TypeMapping.tableStakesValueClassUnderlying(nested) shouldEqual KTypeRef.INT.toScala3In([])
    }

    @Test
    fun `a nested value class with an interface-implementing intermediate level erases to the root Int`() {
        val comparableInner = KTypeRef(
            NES("kettle.sample"),
            NES("Inner"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.INT,
            valueClassHasExtraSupertype = true,
        )
        val nested = KTypeRef(
            NES("kettle.sample"),
            NES("Outer"),
            isValueClass = true,
            valueClassUnderlying = comparableInner,
        )
        Scala3TypeMapping.tableStakesValueClassUnderlying(nested) shouldEqual KTypeRef.INT.toScala3In([])
    }

    @Test
    fun `an ordinary reference never erases`() {
        Scala3TypeMapping.tableStakesValueClassUnderlying(KTypeRef.INT).shouldBeNull()
        Scala3TypeMapping.tableStakesValueClassUnderlying(KTypeRef(NES("com.example"), NES("Widget"))).shouldBeNull()
    }

    @Test
    fun `a single-level value class is representable at every position, once it derives as a real class`() {
        Scala3TypeMapping.unrepresentableReason(meters()).shouldBeNull()
        Scala3TypeMapping.unrepresentableConstruct(meters()).shouldBeNull()
        // a value class at a type-argument position is now representable too -- List<Meters> falls through
        // to the ordinary applied-type argument recursion, same as List<AnyOrdinaryClass>
        val listOfMeters = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [meters()])
        Scala3TypeMapping.unrepresentableReason(listOfMeters).shouldBeNull()
        // a nullable value class is representable too -- boxed via its own derived class, not erased
        Scala3TypeMapping.unrepresentableReason(meters().copy(isNullable = true)).shouldBeNull()
    }

    @Test
    fun `a single-level or nested interface-implementing value class is representable`() {
        val ordinal = KTypeRef(
            NES("kettle.sample"),
            NES("Ordinal"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.INT,
            valueClassHasExtraSupertype = true,
        )
        Scala3TypeMapping.unrepresentableReason(ordinal).shouldBeNull()
        val nestedOverOrdinal = KTypeRef(
            NES("kettle.sample"),
            NES("Wrapper"),
            isValueClass = true,
            valueClassUnderlying = ordinal,
        )
        Scala3TypeMapping.unrepresentableReason(nestedOverOrdinal).shouldBeNull()
        Scala3TypeMapping.unrepresentableConstruct(nestedOverOrdinal).shouldBeNull()
    }

    @Test
    fun `a value class declaring its own type parameter stays refused`() {
        val genericBox = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.typeParameter(NES("T"))],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        Scala3TypeMapping.unrepresentableReason(genericBox).shouldNotBeNull()
        Scala3TypeMapping.unrepresentableConstruct(genericBox) shouldEqual
            halotukozak.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS
    }

    // `kotlin.UInt`/`ULong`/`UByte`/`UShort` ride the same table-stakes value-class mechanism unchanged --
    // their IR carries the same single-primitive-underlying shape a source value class does, so
    // `tableStakesValueClassUnderlying` erases them with no unsigned-specific code path.

    @Test
    fun `the four unsigned primitives erase to their signed Scala underlying via the same table-stakes path`() {
        val cases = mapOf(
            "UInt" to ("kotlin.Int" to Scala3TypeRef.INT),
            "ULong" to ("kotlin.Long" to Scala3TypeRef.LONG),
            "UByte" to ("kotlin.Byte" to Scala3TypeRef.BYTE),
            "UShort" to ("kotlin.Short" to Scala3TypeRef.SHORT),
        )
        cases.forAll { [name, expectation] ->
            val [underlyingName, expected] = expectation
            val ref = KTypeRef(
                NES("kotlin"),
                NES(name),
                isValueClass = true,
                valueClassUnderlying = KTypeRef(NES("kotlin"), NES(underlyingName.substringAfter('.'))),
                // The real stdlib types implement `Comparable<T>` -- the iface-impl guard must not
                // refuse them for that.
                valueClassHasExtraSupertype = true,
            )
            Scala3TypeMapping.tableStakesValueClassUnderlying(ref) shouldEqual expected
        }
    }

    @Test
    fun `a nullable unsigned-primitive value class does not erase`() {
        val nullableUInt = KTypeRef(
            NES("kotlin"),
            NES("UInt"),
            isValueClass = true,
            isNullable = true,
            valueClassUnderlying = KTypeRef.INT,
        )
        Scala3TypeMapping.tableStakesValueClassUnderlying(nullableUInt).shouldBeNull()
    }

    // The still-refused deep-cut guards, each proven with a fixture-shaped ref reaching the real predicate.

    @Test
    fun `a single-level interface-implementing value class erases at a direct position -- iface-impl guard targeted`() {
        // MEASURED (real kotlinc): a hand-built `value class Ordinal(val v: Int) : Comparable<Ordinal>`
        // used at a direct position (`fun bump(o: Ordinal): Int`) still compiles to a mangled host taking
        // the raw Int -- interface implementation does not change single-level direct-position erasure.
        val ordinal = KTypeRef(
            NES("kettle.sample"),
            NES("Ordinal"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.INT,
            valueClassHasExtraSupertype = true,
        )
        Scala3TypeMapping.tableStakesValueClassUnderlying(ordinal) shouldEqual Scala3TypeRef.INT
        // A value class with no extra supertype still erases too.
        val plainOrdinal = ordinal.copy(valueClassHasExtraSupertype = false)
        Scala3TypeMapping.tableStakesValueClassUnderlying(plainOrdinal) shouldEqual Scala3TypeRef.INT
    }

    @Test
    fun `kotlin Result is representable as a direct reference`() {
        val result = KTypeRef(NES("kotlin"), NES("Result"), typeArguments = [KTypeRef.INT], isValueClass = true)
        Scala3TypeMapping.unrepresentableReason(result).shouldBeNull()
        Scala3TypeMapping.unrepresentableConstruct(result).shouldBeNull()
        // Still never erases at a table-stakes position -- it must stay a real, identifiable class, not
        // silently widen to its Any underlying.
        Scala3TypeMapping.tableStakesValueClassUnderlying(result).shouldBeNull()
    }

    @Test
    fun `kotlin Result is representable as a nullable reference`() {
        val nullableResult = KTypeRef(
            NES("kotlin"),
            NES("Result"),
            typeArguments = [KTypeRef.INT],
            isValueClass = true,
            isNullable = true,
        )
        Scala3TypeMapping.unrepresentableReason(nullableResult).shouldBeNull()
        Scala3TypeMapping.unrepresentableConstruct(nullableResult).shouldBeNull()
    }

    @Test
    fun `kotlin Result is representable as a generic-argument reference`() {
        val result = KTypeRef(NES("kotlin"), NES("Result"), typeArguments = [KTypeRef.INT], isValueClass = true)
        val listOfResult = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [result])
        Scala3TypeMapping.unrepresentableReason(listOfResult).shouldBeNull()
        Scala3TypeMapping.unrepresentableConstruct(listOfResult).shouldBeNull()
    }

    @Test
    fun `kotlin Result does not erase even with its real Any-underlying populated`() {
        // Regression: kotlin.Result's own underlying (Any?) is, by itself, representable -- widening
        // tableStakesValueClassUnderlying's allowlist to "any representable underlying" must not silently
        // erase Result to Object; it must stay refused, unconditionally, via its own dedicated exclusion.
        val result = KTypeRef(
            NES("kotlin"),
            NES("Result"),
            typeArguments = [KTypeRef.INT],
            isValueClass = true,
            valueClassUnderlying = KTypeRef(NES("kotlin"), NES("Any"), isNullable = true),
        )
        Scala3TypeMapping.tableStakesValueClassUnderlying(result).shouldBeNull()
    }

    @Test
    fun `a different generic value class stays refused at the reference level -- narrow-scoping guard`() {
        // Proves the kotlin.Result relaxation is scoped to its own name, not generalized to every value
        // class declaring its own type parameter -- a concrete instantiation of a DIFFERENT such class
        // (not kotlin.Result) must still refuse, mirroring Result<Int>'s own shape exactly.
        val boxOfInt = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.INT],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val reason = Scala3TypeMapping.unrepresentableReason(boxOfInt)
        reason.shouldNotBeNull()
        Scala3TypeMapping.unrepresentableConstruct(boxOfInt) shouldEqual
            halotukozak.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS
    }

    // Kotlin's 8 JVM-primitive-array types are compiler "magic" types with no `.class` file anywhere --
    // without a mapping entry they pickle a `TYPEREF <X>Array -> TERMREFpkg kotlin` reference real dotc
    // cannot resolve, which poisons every overload of a same-named method group under dotc's
    // overload-completion semantics. They map to `scala.Array[<element>]` via the Scala3TypeRef.array
    // factory, driven from a single table so a future ninth entry cannot be added without a test.

    @ParameterizedTest
    @MethodSource("primitiveArrayTable")
    fun `every Kotlin primitive-array type maps to scala Array of its element primitive`(
        kotlinSimpleName: String,
        elementSimpleName: String,
    ) {
        val result = KTypeRef(NES("kotlin"), NES(kotlinSimpleName)).toScala3In([])
        result shouldEqual
            Scala3TypeRef(
                NES("scala"),
                NES("Array"),
                typeArguments = [Scala3TypeRef(NES("scala"), NES(elementSimpleName))],
            )
        result.simpleName shouldEqual NES("Array")
        result.packageName shouldEqual NES("scala")
        result.isApplied.shouldBeTrue()
        result shouldEqual Scala3TypeRef.array(Scala3TypeRef(NES("scala"), NES(elementSimpleName)))
    }

    @ParameterizedTest
    @MethodSource("primitiveArrayDescriptorTable")
    fun `every Kotlin primitive-array type erases to its exact bracketed JVM descriptor`(
        kotlinSimpleName: String,
        descriptor: String,
    ) {
        val mapped = KTypeRef(NES("kotlin"), NES(kotlinSimpleName)).toScala3In([])
        mapped.descriptor() shouldEqual Descriptor(descriptor)
    }

    @ParameterizedTest
    @MethodSource("primitiveArrayTable")
    fun `no primitive-array type gains a new unrepresentableReason refusal`(kotlinSimpleName: String,) {
        Scala3TypeMapping.unrepresentableReason(KTypeRef(NES("kotlin"), NES(kotlinSimpleName))).shouldBeNull()
    }

    @Test
    fun `the primitive-array table has exactly the eight JVM-primitive-array names`() {
        Scala3TypeMapping.primitiveArrayNames shouldEqual
            setOf(
                "kotlin.ByteArray",
                "kotlin.IntArray",
                "kotlin.LongArray",
                "kotlin.ShortArray",
                "kotlin.FloatArray",
                "kotlin.DoubleArray",
                "kotlin.CharArray",
                "kotlin.BooleanArray",
            ).mapTo(mutableSetOf()) { NES(it) }
    }

    @Test
    fun `pre-existing mappings are unchanged - a primitive scalar is not array-mapped`() {
        // kotlin.Byte is the SCALAR, distinct from kotlin.ByteArray.
        KTypeRef.BYTE.toScala3In([]) shouldEqual Scala3TypeRef.BYTE
        KTypeRef.STRING.toScala3In([]) shouldEqual Scala3TypeRef.STRING
        val listOfString = KTypeRef(
            NES("kotlin.collections"),
            NES("List"),
            typeArguments = [KTypeRef.STRING],
        ).toScala3In([])
        listOfString.dottedName shouldEqual NES("java.util.List")
        listOfString.typeArguments shouldEqual listOf(Scala3TypeRef.STRING)
        KTypeRef(NES("kotlin"), NES("Int"), isNullable = true).toScala3In([]) shouldEqual Scala3TypeRef.INTEGER
    }

    @Test
    fun `a type named like a primitive array but in another package is not array-mapped`() {
        // The lookup is keyed on the full dottedName, not the simple name.
        KTypeRef(NES("com.example"), NES("ByteArray")).toScala3In([]) shouldEqual
            Scala3TypeRef(NES("com.example"), NES("ByteArray"))
    }

    // Generic `kotlin.Array<T>` is a genuinely distinct shape from the eight primitive specializations: its
    // element is a full recursive KTypeRef mapped through toScala3 rather than looked up in a fixed table.
    // It maps to scala.Array[<mapped element>]; a star projection maps to an upper-bounded wildcard element.

    @Test
    fun `generic kotlin Array maps to scala Array with its element mapped recursively`() {
        val ref = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STRING])
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        ref.toScala3In([]) shouldEqual Scala3TypeRef(NES("scala"), NES("Array"), [Scala3TypeRef.STRING])
    }

    @Test
    fun `generic kotlin Array of a parametrized element keeps the element's own arguments`() {
        val element = KTypeRef(
            NES("kotlin"),
            NES("Pair"),
            typeArguments = [KTypeRef.STRING, KTypeRef.INT],
        )
        val ref = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [element])
        ref.toScala3In([]) shouldEqual Scala3TypeRef(NES("scala"), NES("Array"), [element.toScala3In([])])
    }

    @Test
    fun `a star projected kotlin Array maps to scala Array of an AnyRef upper-bounded wildcard`() {
        val ref = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STAR_PROJECTION])
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        ref.toScala3In([]) shouldEqual Scala3TypeRef.array(Scala3TypeRef.ANY_REF_WILDCARD)
    }

    @Test
    fun `a star projected kotlin Array erases to an Object array`() {
        val ref = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STAR_PROJECTION])
        ref.toScala3In([]).descriptor() shouldEqual Descriptor("[Ljava/lang/Object;")
    }

    @Test
    fun `a star projected kotlin Array nested in another generic keeps its wildcard`() {
        val ref = KTypeRef(
            NES("kotlin.collections"),
            NES("List"),
            typeArguments = [KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STAR_PROJECTION])],
        )
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        ref.toScala3In([]).typeArguments shouldEqual listOf(Scala3TypeRef.array(Scala3TypeRef.ANY_REF_WILDCARD))
    }

    @Test
    fun `a star projected argument of a non-Array class keeps the applied type with a wildcard argument`() {
        val ref = KTypeRef(NES("kettle.core"), NES("Shelf"), typeArguments = [KTypeRef.STAR_PROJECTION])
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        ref.toScala3In([]) shouldEqual
            Scala3TypeRef(NES("kettle.core"), NES("Shelf"), [Scala3TypeRef.ANY_REF_WILDCARD])
        ref.toScala3In([]).descriptor() shouldEqual Descriptor("Lkettle/core/Shelf;")
    }

    @Test
    fun `a wildcard next to a real argument keeps both slots in order`() {
        val ref = KTypeRef(
            NES("kettle.core"),
            NES("Pairing"),
            typeArguments = [KTypeRef.STRING, KTypeRef.STAR_PROJECTION],
        )
        ref.toScala3In([]).typeArguments shouldEqual [Scala3TypeRef.STRING, Scala3TypeRef.ANY_REF_WILDCARD]
    }

    @Test
    fun `a kotlin Map with a trailing wildcard maps to a two-argument java util Map`() {
        val ref = KTypeRef(
            NES("kotlin.collections"),
            NES("Map"),
            typeArguments = [KTypeRef.STRING, KTypeRef.STAR_PROJECTION],
        )
        Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        ref.toScala3In([]) shouldEqual
            Scala3TypeRef(NES("java.util"), NES("Map"), [Scala3TypeRef.STRING, Scala3TypeRef.ANY_REF_WILDCARD])
        ref.toScala3In([]).descriptor() shouldEqual Descriptor("Ljava/util/Map;")
    }

    @Test
    fun `a kotlin Array carrying no type argument is an internal invariant failure`() {
        shouldThrow<IllegalStateException> { KTypeRef(NES("kotlin"), NES("Array")).toScala3In([]) }
    }

    @Test
    fun `a kotlin Array of an unrepresentable element stays refused`() {
        val unrepresentable = KTypeRef(NES("kettle.sample"), NES("Outer.`weird name`"))
        val ref = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [unrepresentable])
        Scala3TypeMapping.unrepresentableReason(ref).shouldNotBeNull()
    }

    @Test
    fun `a generic value class as a type argument is representable while a direct position stays refused`() {
        val boxOfInt = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.INT],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val listOfBox = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [boxOfInt])
        Scala3TypeMapping.unrepresentableReason(listOfBox).shouldBeNull()
        val arrayOfBox = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [boxOfInt])
        Scala3TypeMapping.unrepresentableReason(arrayOfBox).shouldBeNull()
        Scala3TypeMapping.unrepresentableConstruct(boxOfInt) shouldEqual
            halotukozak.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS
    }

    @Test
    fun `toScala3 maps a type-argument chain 20000 deep on a 256 KiB stack`() {
        val ref = deepList(DEPTH, KTypeRef.INT)
        onSmallStack(STACK_BYTES) {
            var node: Scala3TypeRef = ref.toScala3In([])
            var depth = 0
            while (node.typeArguments.isNotEmpty()) {
                node = node.typeArguments.single()
                depth++
            }
            depth shouldEqual DEPTH
            node.simpleName.toString() shouldEqual "Int"
        }
    }

    @Test
    fun `unrepresentableReason accepts a representable chain 20000 deep on a 256 KiB stack`() {
        val ref = deepList(DEPTH, KTypeRef.INT)
        onSmallStack(STACK_BYTES) {
            Scala3TypeMapping.unrepresentableReason(ref).shouldBeNull()
        }
    }

    @Test
    fun `unrepresentableReason refuses a chain 20000 deep with an unrepresentable leaf`() {
        val boxLeaf = KTypeRef(NES("kettle.sample"), NES("Box.`weird name`"))
        val ref = deepList(DEPTH, boxLeaf)
        onSmallStack(STACK_BYTES) {
            Scala3TypeMapping.unrepresentableReason(ref).shouldNotBeNull() shouldContain "Box"
        }
    }

    private fun deepList(depth: Int, leaf: KTypeRef): KTypeRef = (1..depth).fold(leaf) { argument, _ ->
        KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [argument])
    }

    companion {
        fun primitiveArrayDescriptorTable(): List<Array<Any>> =
            primitiveArrayTable().map { (kotlinSimpleName, _, descriptor) -> arrayOf(kotlinSimpleName, descriptor) }

        fun primitiveArrayTable(): List<Array<Any>> = [
            arrayOf("ByteArray", "Byte", "[B"),
            arrayOf("IntArray", "Int", "[I"),
            arrayOf("LongArray", "Long", "[J"),
            arrayOf("ShortArray", "Short", "[S"),
            arrayOf("FloatArray", "Float", "[F"),
            arrayOf("DoubleArray", "Double", "[D"),
            arrayOf("CharArray", "Char", "[C"),
            arrayOf("BooleanArray", "Boolean", "[Z"),
        ]
    }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 20000
