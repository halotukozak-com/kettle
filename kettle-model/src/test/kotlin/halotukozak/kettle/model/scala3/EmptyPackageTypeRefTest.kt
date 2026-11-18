package halotukozak.kettle.model.scala3

import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.JvmErasure.internalNameOf
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

class EmptyPackageTypeRefTest {
    private val plain = NES("Plain")

    @Test
    fun `a Kotlin reference in the empty package keeps no package and is not a type parameter`() {
        val ref = KTypeRef(packageName = null, simpleName = plain, inEmptyPackage = true)

        ref.isInEmptyPackage.shouldBeTrue()
        ref.isTypeParameterRef.shouldBeFalse()
        ref.packageName.shouldBeNull()
        ref.dottedName shouldEqual plain
    }

    @Test
    fun `a Kotlin empty-package reference differs from a named-package one and from a type parameter`() {
        val empty = KTypeRef(packageName = null, simpleName = plain, inEmptyPackage = true)

        empty shouldNotEqual KTypeRef(packageName = NES("p"), simpleName = plain)
        empty shouldNotEqual KTypeRef.typeParameter(plain)
        KTypeRef(packageName = NES("p"), simpleName = plain).isInEmptyPackage.shouldBeFalse()
    }

    @Test
    fun `a Kotlin named type without a package is still rejected unless it is flagged as empty-package`() {
        shouldThrow<IllegalArgumentException> { KTypeRef(packageName = null, simpleName = plain) }
        shouldThrow<IllegalArgumentException> {
            KTypeRef(packageName = NES("p"), simpleName = plain, inEmptyPackage = true)
        }
        shouldThrow<IllegalArgumentException> {
            KTypeRef(packageName = null, simpleName = plain, isTypeParameterRef = true, inEmptyPackage = true)
        }
    }

    @Test
    fun `a Scala empty-package top-level reference constructs, prints and erases to the bare class name`() {
        val ref = Scala3TypeRef(null, plain, inEmptyPackage = true)

        ref.shouldBeInstanceOf<Scala3TypeRef.EmptyPackageTopLevel>()
        ref.packageName.shouldBeNull()
        ref.dottedName shouldEqual plain
        ref.descriptor() shouldEqual Descriptor("LPlain;")
        internalNameOf(ref) shouldEqual JvmInternalName(plain.toString())
    }

    @Test
    fun `an applied empty-package reference erases to its head descriptor`() {
        val ref = Scala3TypeRef(null, plain, typeArguments = [Scala3TypeRef.INT], inEmptyPackage = true)

        ref.descriptor() shouldEqual Descriptor("LPlain;")
        ref.toString() shouldEqual "Plain[scala.Int]"
    }

    @Test
    fun `a Scala empty-package alias erases through its expansion`() {
        val expansion = Scala3TypeRef(NES("java.util"), NES("List"))
        val ref = Scala3TypeRef(null, NES("Names"), aliasExpansion = expansion, inEmptyPackage = true)

        ref.shouldBeInstanceOf<Scala3TypeRef.EmptyPackageAlias>()
        ref.descriptor() shouldEqual Descriptor("Ljava/util/List;")
        internalNameOf(ref) shouldEqual JvmInternalName("java/util/List")
    }

    @Test
    fun `inPackage picks the empty-package case for a null package and the named case otherwise`() {
        Scala3TypeRef.inPackage(null, plain).shouldBeInstanceOf<Scala3TypeRef.EmptyPackageTopLevel>()
        Scala3TypeRef.inPackage(NES("p"), plain) shouldEqual Scala3TypeRef(NES("p"), plain)
        Scala3TypeRef.inPackage(null, plain) shouldNotEqual Scala3TypeRef(NES("p"), plain)
    }

    @Test
    fun `a Scala named type without a package is still rejected unless it is flagged as empty-package`() {
        shouldThrow<IllegalArgumentException> { Scala3TypeRef(null, plain) }
        shouldThrow<IllegalArgumentException> { Scala3TypeRef(NES("p"), plain, inEmptyPackage = true) }
        shouldThrow<IllegalArgumentException> {
            Scala3TypeRef(null, plain, owner = Scala3TypeRef(NES("p"), NES("Outer")), inEmptyPackage = true)
        }
    }

    @Test
    fun `an empty-package type can own a nested type whose internal name dollar-joins from the bare owner`() {
        val owner = Scala3TypeRef(null, plain, inEmptyPackage = true)
        val nested = Scala3TypeRef(null, NES("Inner"), owner = owner)

        nested.dottedName shouldEqual NES("Plain.Inner")
        internalNameOf(nested) shouldEqual JvmInternalName($$"Plain$Inner")
    }
}
