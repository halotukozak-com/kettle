package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.scala3.JvmErasure
import dev.kettle.model.scala3.JvmErasure.descriptor
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

class Scala3TypeMappingTest {
    @Test
    fun `kotlin Int maps to scala Int`() {
        val result = KTypeRef.INT.toScala3()
        assertEquals(Scala3TypeRef.INT, result)
    }

    @Test
    fun `kotlin Any maps to the shared OBJECT constant`() {
        val result = KTypeRef.ANY.toScala3()
        assertEquals(Scala3TypeRef.OBJECT, result)
    }

    @Test
    fun `kotlin String maps to java lang String`() {
        val result = KTypeRef.STRING.toScala3()
        assertEquals(Scala3TypeRef.STRING, result)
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
        assertEquals(
            expected.keys.mapTo(mutableSetOf()) { NES(it) },
            Scala3TypeMapping.builtinNames,
            "the builtin table drifted",
        )
        expected.forEach { (kotlinName, scalaName) ->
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
            assertEquals(NES(scalaName), ref.toScala3().dottedName, "mapping for $kotlinName")
        }
    }

    @Test
    fun `user type maps identity`() {
        val result = KTypeRef(NES("com.example"), NES("Widget")).toScala3()
        assertEquals(Scala3TypeRef(NES("com.example"), NES("Widget")), result)
    }

    @Test
    fun `type parameter reference maps to typeParam`() {
        val result = KTypeRef.typeParameter(NES("T")).toScala3()
        assertEquals(Scala3TypeRef.typeParam(NES("T")), result)
        result.isTypeParamRef.shouldBeTrue()
        assertNull(result.packageName)
    }

    @Test
    fun `nullability is discarded for reference types`() {
        val nullable = KTypeRef(NES("kotlin"), NES("String"), isNullable = true).toScala3()
        val nonNullable = KTypeRef(NES("kotlin"), NES("String"), isNullable = false).toScala3()
        assertEquals(nonNullable, nullable)
    }

    @Test
    fun `FIDELITY-03 -- a nullable Kotlin primitive boxes to its real java-lang wrapper class`() {
        // A nullable Int? boxes to java.lang.Integer at the real compiled JVM level, unlike a non-nullable
        // Int which stays the primitive scala.Int -- discarding nullability here would pickle a TASTY
        // signature the real compiled method does not have.
        val nullableInt = KTypeRef(NES("kotlin"), NES("Int"), isNullable = true).toScala3()
        assertEquals(Scala3TypeRef.INTEGER, nullableInt)
        val nonNullableInt = KTypeRef(NES("kotlin"), NES("Int"), isNullable = false).toScala3()
        assertEquals(Scala3TypeRef.INT, nonNullableInt)

        val nullableBoolean = KTypeRef(NES("kotlin"), NES("Boolean"), isNullable = true).toScala3()
        assertEquals(Scala3TypeRef.BOOLEAN_BOXED, nullableBoolean)

        val nullableChar = KTypeRef(NES("kotlin"), NES("Char"), isNullable = true).toScala3()
        assertEquals(Scala3TypeRef.CHARACTER, nullableChar)
    }

    // An ordinary applied type maps recursively via the pickler's APPLIEDtpt writer (appliedType()). A
    // user (non-BUILTINS) type is used here deliberately -- kotlin.collections.List is itself a BUILTINS
    // entry, covered by its own dedicated test below; this one keeps testing the generic
    // identity-preserving applied-type path.
    @Test
    fun `applied generic type maps with its argument mapped recursively`() {
        val ref = KTypeRef(NES("com.example"), NES("Box"), typeArguments = [KTypeRef.STRING])
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals(NES("com.example"), result.packageName)
        assertEquals(NES("Box"), result.simpleName)
        assertEquals(listOf(Scala3TypeRef.STRING), result.typeArguments)
        result.isApplied.shouldBeTrue()
    }

    // kotlin.collections.List erases to the real java.util.List at the JVM level (Kotlin's official
    // Java-interop "mapped types" table) -- the same shape of bug kotlin.FunctionN had.
    @Test
    fun `kotlin collections List maps to the real java util List`() {
        val ref = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.STRING])
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals(NES("java.util"), result.packageName)
        assertEquals(NES("List"), result.simpleName)
        assertEquals(listOf(Scala3TypeRef.STRING), result.typeArguments)
    }

    // A nested-class dotted simple name (`Either.Left`) is representable -- it maps to an owner-qualified
    // Scala3TypeRef via ownerQualified, reusing the same THIS/TYPEREF/TERMREFpkg chain Mirror.Product
    // already uses. Only a dot chain containing a non-identifier segment stays refused (the next test).
    @Test
    fun `nested-class dotted simple name maps to an owner-qualified reference`() {
        val ref = KTypeRef(NES("com.example"), NES("Outer.Inner"))
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals(NES("Inner"), result.simpleName)
        assertNull(result.packageName)
        assertEquals(Scala3TypeRef(NES("com.example"), NES("Outer")), result.owner)
        result.isNested.shouldBeTrue()
    }

    @Test
    fun `a deeper nested-class dotted simple name recurses its owner chain`() {
        val ref = KTypeRef(NES("com.example"), NES("A.B.C"))
        val result = ref.toScala3()
        assertEquals(NES("C"), result.simpleName)
        assertEquals(
            Scala3TypeRef(null, NES("B"), owner = Scala3TypeRef(NES("com.example"), NES("A"))),
            result.owner,
        )
    }

    // GREEN-first pin: a Kotlin companion type reference already erases correctly through the same
    // owner-qualified chain `Either.Left` uses -- this is the reference side Plan 02's spike confirmed
    // needs zero change; only the declaration side (the companion handle itself) is new.
    @Test
    fun `a Kotlin companion type reference stays owner-qualified and erases to the real companion class`() {
        val ref = KTypeRef(NES("org.http4k.websocket"), NES("WsMessage.Companion"))
        val result = ref.toScala3()
        assertEquals(
            Scala3TypeRef(
                null,
                NES("Companion"),
                owner = Scala3TypeRef(NES("org.http4k.websocket"), NES("WsMessage")),
            ),
            result,
        )
        assertEquals(NES($$"org/http4k/websocket/WsMessage$Companion"), JvmErasure.internalNameOf(result))
    }

    @Test
    fun `a nested-class reference with a non-identifier segment stays unrepresentable`() {
        val ref = KTypeRef(NES("com.example"), NES("Outer.9Inner"))
        val reason = Scala3TypeMapping.unrepresentableReason(ref)
        reason.shouldNotBeNull()
        reason shouldContain "nested-class reference"
        assertThrows<IllegalArgumentException> { ref.toScala3() }
    }

    @Test
    fun `representable references have no reason`() {
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef.ANY))
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef(NES("com.example"), NES("Widget"))))
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef.typeParameter(NES("T"))))
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef(NES("com.example"), NES("Outer.Inner"))))
    }

    @Test
    fun `toScala3 throws for an unrepresentable reference`() {
        val ref = KTypeRef(NES("kotlin"), NES("Array"))
        assertThrows<IllegalArgumentException> { ref.toScala3() }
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
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals(NES("kotlin.jvm.functions"), result.packageName)
        assertEquals(NES("Function1"), result.simpleName)
        assertEquals(listOf(Scala3TypeRef.INT, Scala3TypeRef.INT), result.typeArguments)
    }

    @Test
    fun `a Kotlin function type of any arity maps, including zero-arg Function0`() {
        val ref = KTypeRef(NES("kotlin"), NES("Function0"), typeArguments = [KTypeRef.STRING])
        val result = ref.toScala3()
        assertEquals(NES("kotlin.jvm.functions"), result.packageName)
        assertEquals(NES("Function0"), result.simpleName)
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
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals(NES("kotlin.jvm.functions"), result.typeArguments.single().packageName)
        assertEquals(NES("Function1"), result.typeArguments.single().simpleName)
    }

    @Test
    fun `a non-function type named similarly is not mistaken for a Kotlin function type`() {
        // Guards isKotlinFunctionType's own package+regex check: only "kotlin" package, only "FunctionN".
        val wrongPackage = KTypeRef(NES("com.example"), NES("Function1"))
        assertEquals(Scala3TypeRef(NES("com.example"), NES("Function1")), wrongPackage.toScala3())
        val wrongName = KTypeRef(NES("kotlin"), NES("FunctionLike"))
        assertEquals(Scala3TypeRef(NES("kotlin"), NES("FunctionLike")), wrongName.toScala3())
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
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        val result = ref.toScala3()
        assertEquals(NES("kotlin.reflect"), result.packageName)
        assertEquals(NES("KFunction"), result.simpleName)
        assertEquals([Scala3TypeRef.INT], result.typeArguments)
    }

    @Test
    fun `a zero-arg KFunction0 collapses keeping only its return-type argument`() {
        val ref = KTypeRef(NES("kotlin.reflect"), NES("KFunction0"), typeArguments = [KTypeRef.STRING])
        val result = ref.toScala3()
        assertEquals(NES("KFunction"), result.simpleName)
        assertEquals([KTypeRef.STRING.toScala3()], result.typeArguments)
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
        val result = ref.toScala3()
        assertEquals([KTypeRef.BOOLEAN.toScala3()], result.typeArguments)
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
        val result = ref.toScala3()
        val inner = result.typeArguments.single()
        assertEquals(NES("KFunction"), inner.simpleName)
        assertEquals([Scala3TypeRef.INT], inner.typeArguments)
    }

    @Test
    fun `KFunctionN collapse negative controls -- KPropertyN, already-arity-less KFunction and a lookalike package stay unchanged`() {
        val property = KTypeRef(
            NES("kotlin.reflect"),
            NES("KProperty1"),
            typeArguments = [KTypeRef(NES("kettle.sample"), NES("X")), KTypeRef.INT],
        )
        val propertyResult = property.toScala3()
        assertEquals(NES("KProperty1"), propertyResult.simpleName)
        assertEquals(2, propertyResult.typeArguments.size)

        val alreadyArityLess = KTypeRef(
            NES("kotlin.reflect"),
            NES("KFunction"),
            typeArguments = [KTypeRef.INT, KTypeRef.INT],
        )
        val arityLessResult = alreadyArityLess.toScala3()
        assertEquals(NES("KFunction"), arityLessResult.simpleName)
        assertEquals(2, arityLessResult.typeArguments.size)

        val otherPackage = KTypeRef(
            NES("other.pkg"),
            NES("KFunction1"),
            typeArguments = [KTypeRef.INT, KTypeRef.INT],
        )
        val otherPackageResult = otherPackage.toScala3()
        assertEquals(NES("other.pkg"), otherPackageResult.packageName)
        assertEquals(NES("KFunction1"), otherPackageResult.simpleName)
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
        assertEquals(Scala3TypeRef.DOUBLE, Scala3TypeMapping.tableStakesValueClassUnderlying(meters()))
    }

    @Test
    fun `a String-underlying value class erases exactly as toScala3 maps kotlin String`() {
        val name =
            KTypeRef(NES("kettle.sample"), NES("Name"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)
        assertEquals(
            KTypeRef.STRING.toScala3(),
            Scala3TypeMapping.tableStakesValueClassUnderlying(name),
        )
    }

    @Test
    fun `a nullable value class does not erase`() {
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(meters(nullable = true)))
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
        assertEquals(
            KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.STRING]).toScala3(),
            Scala3TypeMapping.tableStakesValueClassUnderlying(names),
        )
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
        assertEquals(
            KTypeRef.INT.toScala3(),
            Scala3TypeMapping.tableStakesValueClassUnderlying(nested),
        )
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
        assertEquals(
            KTypeRef.INT.toScala3(),
            Scala3TypeMapping.tableStakesValueClassUnderlying(nested),
        )
    }

    @Test
    fun `an ordinary reference never erases`() {
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(KTypeRef.INT))
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(KTypeRef(NES("com.example"), NES("Widget"))))
    }

    @Test
    fun `a single-level value class is representable at every position, once it derives as a real class`() {
        assertNull(Scala3TypeMapping.unrepresentableReason(meters()))
        assertNull(Scala3TypeMapping.unrepresentableConstruct(meters()))
        // a value class at a type-argument position is now representable too -- List<Meters> falls through
        // to the ordinary applied-type argument recursion, same as List<AnyOrdinaryClass>
        val listOfMeters = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [meters()])
        assertNull(Scala3TypeMapping.unrepresentableReason(listOfMeters))
        // a nullable value class is representable too -- boxed via its own derived class, not erased
        assertNull(Scala3TypeMapping.unrepresentableReason(meters().copy(isNullable = true)))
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
        assertNull(Scala3TypeMapping.unrepresentableReason(ordinal))
        val nestedOverOrdinal = KTypeRef(
            NES("kettle.sample"),
            NES("Wrapper"),
            isValueClass = true,
            valueClassUnderlying = ordinal,
        )
        assertNull(Scala3TypeMapping.unrepresentableReason(nestedOverOrdinal))
        assertNull(Scala3TypeMapping.unrepresentableConstruct(nestedOverOrdinal))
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
        assertEquals(
            dev.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS,
            Scala3TypeMapping.unrepresentableConstruct(genericBox),
        )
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
        for ([name, expectation] in cases) {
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
            assertEquals(
                expected,
                Scala3TypeMapping.tableStakesValueClassUnderlying(ref),
                "kotlin.$name should erase to $expected",
            )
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
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(nullableUInt))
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
        assertEquals(Scala3TypeRef.INT, Scala3TypeMapping.tableStakesValueClassUnderlying(ordinal))
        // A value class with no extra supertype still erases too.
        val plainOrdinal = ordinal.copy(valueClassHasExtraSupertype = false)
        assertEquals(Scala3TypeRef.INT, Scala3TypeMapping.tableStakesValueClassUnderlying(plainOrdinal))
    }

    @Test
    fun `kotlin Result is representable as a direct reference`() {
        val result = KTypeRef(NES("kotlin"), NES("Result"), typeArguments = [KTypeRef.INT], isValueClass = true)
        assertNull(Scala3TypeMapping.unrepresentableReason(result), "kotlin.Result must be representable now")
        assertNull(Scala3TypeMapping.unrepresentableConstruct(result))
        // Still never erases at a table-stakes position -- it must stay a real, identifiable class, not
        // silently widen to its Any underlying.
        assertNull(
            Scala3TypeMapping.tableStakesValueClassUnderlying(result),
            "kotlin.Result never erases at a table-stakes position",
        )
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
        assertNull(Scala3TypeMapping.unrepresentableReason(nullableResult))
        assertNull(Scala3TypeMapping.unrepresentableConstruct(nullableResult))
    }

    @Test
    fun `kotlin Result is representable as a generic-argument reference`() {
        val result = KTypeRef(NES("kotlin"), NES("Result"), typeArguments = [KTypeRef.INT], isValueClass = true)
        val listOfResult = KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [result])
        assertNull(Scala3TypeMapping.unrepresentableReason(listOfResult))
        assertNull(Scala3TypeMapping.unrepresentableConstruct(listOfResult))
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
        assertNull(Scala3TypeMapping.tableStakesValueClassUnderlying(result))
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
        withClue("a non-Result generic value class must still be refused") {
            reason.shouldNotBeNull()
        }
        assertEquals(
            dev.kettle.model.intermediate.UnsupportedConstruct.VALUE_CLASS,
            Scala3TypeMapping.unrepresentableConstruct(boxOfInt),
        )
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
        @Suppress("UNUSED_PARAMETER") descriptor: String,
    ) {
        val result = KTypeRef(NES("kotlin"), NES(kotlinSimpleName)).toScala3()
        assertEquals(
            Scala3TypeRef(
                NES("scala"),
                NES("Array"),
                typeArguments = [Scala3TypeRef(NES("scala"), NES(elementSimpleName))],
            ),
            result,
            "kotlin.$kotlinSimpleName should map to scala.Array[scala.$elementSimpleName]",
        )
        assertEquals(NES("Array"), result.simpleName)
        assertEquals(NES("scala"), result.packageName)
        result.isApplied.shouldBeTrue()
        assertEquals(Scala3TypeRef.array(Scala3TypeRef(NES("scala"), NES(elementSimpleName))), result)
    }

    @ParameterizedTest
    @MethodSource("primitiveArrayTable")
    fun `every Kotlin primitive-array type erases to its exact bracketed JVM descriptor`(
        kotlinSimpleName: String,
        @Suppress("UNUSED_PARAMETER") elementSimpleName: String,
        descriptor: String,
    ) {
        val mapped = KTypeRef(NES("kotlin"), NES(kotlinSimpleName)).toScala3()
        assertEquals(
            NES(descriptor),
            mapped.descriptor(),
            "kotlin.$kotlinSimpleName erasure",
        )
    }

    @ParameterizedTest
    @MethodSource("primitiveArrayTable")
    fun `no primitive-array type gains a new unrepresentableReason refusal`(
        kotlinSimpleName: String,
        @Suppress("UNUSED_PARAMETER") elementSimpleName: String,
        @Suppress("UNUSED_PARAMETER") descriptor: String,
    ) {
        assertNull(Scala3TypeMapping.unrepresentableReason(KTypeRef(NES("kotlin"), NES(kotlinSimpleName))))
    }

    @Test
    fun `the primitive-array table has exactly the eight JVM-primitive-array names`() {
        assertEquals(
            setOf(
                "kotlin.ByteArray",
                "kotlin.IntArray",
                "kotlin.LongArray",
                "kotlin.ShortArray",
                "kotlin.FloatArray",
                "kotlin.DoubleArray",
                "kotlin.CharArray",
                "kotlin.BooleanArray",
            ).mapTo(mutableSetOf()) { NES(it) },
            Scala3TypeMapping.primitiveArrayNames,
            "the primitive-array table drifted",
        )
    }

    @Test
    fun `pre-existing mappings are unchanged - a primitive scalar is not array-mapped`() {
        // kotlin.Byte is the SCALAR, distinct from kotlin.ByteArray.
        assertEquals(Scala3TypeRef.BYTE, KTypeRef.BYTE.toScala3())
        assertEquals(Scala3TypeRef.STRING, KTypeRef.STRING.toScala3())
        val listOfString = KTypeRef(
            NES("kotlin.collections"),
            NES("List"),
            typeArguments = [KTypeRef.STRING],
        ).toScala3()
        assertEquals(NES("java.util.List"), listOfString.dottedName)
        assertEquals(listOf(Scala3TypeRef.STRING), listOfString.typeArguments)
        assertEquals(
            Scala3TypeRef.INTEGER,
            KTypeRef(NES("kotlin"), NES("Int"), isNullable = true).toScala3(),
        )
    }

    @Test
    fun `a type named like a primitive array but in another package is not array-mapped`() {
        // The lookup is keyed on the full dottedName, not the simple name.
        assertEquals(
            Scala3TypeRef(NES("com.example"), NES("ByteArray")),
            KTypeRef(NES("com.example"), NES("ByteArray")).toScala3(),
        )
    }

    // Generic `kotlin.Array<T>` is a genuinely distinct shape from the eight primitive specializations: its
    // element is a full recursive KTypeRef mapped through toScala3 rather than looked up in a fixed table.
    // It maps to scala.Array[<mapped element>] at arity 1 and stays refused at any other arity.

    @Test
    fun `generic kotlin Array maps to scala Array with its element mapped recursively`() {
        val ref = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [KTypeRef.STRING])
        assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        assertEquals(
            Scala3TypeRef(NES("scala"), NES("Array"), [Scala3TypeRef.STRING]),
            ref.toScala3(),
        )
    }

    @Test
    fun `generic kotlin Array of a parametrized element keeps the element's own arguments`() {
        val element = KTypeRef(
            NES("kotlin"),
            NES("Pair"),
            typeArguments = [KTypeRef.STRING, KTypeRef.INT],
        )
        val ref = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [element])
        assertEquals(
            Scala3TypeRef(NES("scala"), NES("Array"), [element.toScala3()]),
            ref.toScala3(),
        )
    }

    @Test
    fun `a kotlin Array without exactly one type argument is refused`() {
        val zeroArgs = KTypeRef(NES("kotlin"), NES("Array"))
        val zeroReason = Scala3TypeMapping.unrepresentableReason(zeroArgs)
        zeroReason.shouldNotBeNull()
        zeroReason shouldContain "kotlin.Array"
        Scala3TypeMapping.unrepresentableConstruct(zeroArgs).shouldNotBeNull()

        val twoArgs = KTypeRef(
            NES("kotlin"),
            NES("Array"),
            typeArguments = [KTypeRef.STRING, KTypeRef.INT],
        )
        val twoReason = Scala3TypeMapping.unrepresentableReason(twoArgs)
        twoReason.shouldNotBeNull()
        twoReason shouldContain "kotlin.Array"
        Scala3TypeMapping.unrepresentableConstruct(twoArgs).shouldNotBeNull()
    }

    @Test
    fun `a kotlin Array of an unrepresentable element stays refused`() {
        // kotlin.Result is representable now (see the tests above), so it can no longer stand in as the
        // unrepresentable element here -- a different generic value class still refuses and proves the
        // recursive typeArguments check still works.
        val boxElement = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.INT],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val ref = KTypeRef(NES("kotlin"), NES("Array"), typeArguments = [boxElement])
        Scala3TypeMapping.unrepresentableReason(ref).shouldNotBeNull()
    }

    @Test
    fun `toScala3 maps a type-argument chain 20000 deep on a 256 KiB stack`() {
        val ref = deepList(DEPTH, KTypeRef.INT)
        onSmallStack(STACK_BYTES) {
            var node: Scala3TypeRef = ref.toScala3()
            var depth = 0
            while (node.typeArguments.isNotEmpty()) {
                node = node.typeArguments.single()
                depth++
            }
            assertEquals(DEPTH, depth)
            assertTrue(node.simpleName.toString() == "Int")
        }
    }

    @Test
    fun `unrepresentableReason accepts a representable chain 20000 deep on a 256 KiB stack`() {
        val ref = deepList(DEPTH, KTypeRef.INT)
        onSmallStack(STACK_BYTES) {
            assertNull(Scala3TypeMapping.unrepresentableReason(ref))
        }
    }

    @Test
    fun `unrepresentableReason refuses a chain 20000 deep with an unrepresentable leaf`() {
        val boxLeaf = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.INT],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val ref = deepList(DEPTH, boxLeaf)
        onSmallStack(STACK_BYTES) {
            assertTrue(Scala3TypeMapping.unrepresentableReason(ref).orEmpty().contains("Box"))
        }
    }

    private fun deepList(depth: Int, leaf: KTypeRef): KTypeRef =
        (1..depth).fold(leaf) { argument, _ ->
            KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [argument])
        }

    companion {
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
