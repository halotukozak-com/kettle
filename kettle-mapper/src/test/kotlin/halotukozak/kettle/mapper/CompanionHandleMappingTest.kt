package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.Scala3ConstructorApply
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValRole
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("arrow.core")

/**
 * Pins the companion type-handle contract: a top-level class/interface/data class with a Kotlin companion
 * gets a member-less nested class named after the companion plus a field-backed `val` of that type, so
 * `Owner.Companion` resolves both as a type and as a value.
 */
class CompanionHandleMappingTest {
    @Test
    fun `a plain class with a companion gets a nested handle class and a field-backed val`() {
        val make = KFunctionDecl(NES("make"), KTypeRef.STRING)
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Companion"),
            shape = KObject(isCompanion = true),
            functions = [make],
        )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [])],
            nested = [companion],
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val owner = Scala3TypeRef(PKG, NES("Widget"))

        val handleClass = objectDef.nestedClasses.single { it.simpleName == NES("Companion") }
        handleClass.owner shouldEqual owner
        handleClass.methods.shouldBeEmpty()
        handleClass.values.shouldBeEmpty()
        handleClass.ctorParams.shouldBeEmpty()

        val handleVal = objectDef.values.single { it.name == NES("Companion") }
        handleVal.type shouldEqual Scala3TypeRef(null, NES("Companion"), owner = owner)
        handleVal.jvmFieldName shouldEqual NES("Companion")
        handleVal.jvmGetterName.shouldBeNull()
        handleVal.jvmOwnerInternalName shouldEqual JvmInternalName($$"arrow/core/Widget$Companion")

        objectDef.methods.shouldExist { it.name == NES("make") }
    }

    @Test
    fun `an interface with a companion stands for its companion instance`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val body = KClassDecl(
            packageName = PKG,
            simpleName = NES("Body"),
            shape = KInterface(),
            nested = [companion],
        )

        val result = fileWith(PKG, body).mapped()
        result.diagnostics.shouldBeEmpty()

        val (classUnit, holderUnit) = result.units
        val namespace = classUnit.unit.objectDef.shouldNotBeNull()
        namespace.isNamespace shouldEqual true
        val companionClass = namespace.nestedClasses.single()
        companionClass.simpleName shouldEqual NES("Companion")
        companionClass.isKotlinCompanion shouldEqual true

        val instance = holderUnit.unit.objectDef
            .shouldNotBeNull()
            .values
            .single { it.role == Scala3ValRole.OBJECT_INSTANCE }
        instance.name shouldEqual NES("Body")
        instance.type shouldEqual Scala3TypeRef(null, NES("Companion"), owner = Scala3TypeRef(PKG, NES("Body")))
        instance.jvmFieldName shouldEqual NES("Companion")
    }

    @Test
    fun `a class that can be constructed stands for its companion instance and gets an apply per constructor`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            primaryConstructorParams = [KValueParam(NES("x"), KTypeRef.INT)],
            nested = [companion],
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        val (classUnit, holderUnit) = result.units
        classUnit.unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single()
            .methods
            .filter { it.synthesis is Scala3ConstructorApply }
            .map { it.params.map { param -> param.name } } shouldEqual [[NES("x")]]
        holderUnit.unit.objectDef
            .shouldNotBeNull()
            .values
            .single { it.role == Scala3ValRole.OBJECT_INSTANCE }
            .name shouldEqual NES("Widget")
    }

    @Test
    fun `a class whose primary constructor is not public keeps its companion module`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [], visibility = KVisibility.PUBLIC)],
            nested = [companion],
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .isNamespace shouldEqual false
    }

    @Test
    fun `a class with a private primary constructor is marked so Scala cannot call it`() {
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            primaryConstructorVisibility = KVisibility.PRIVATE,
            primaryConstructorParams = [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)],
        )
        val open = widget.copy(
            simpleName = NES("Open"),
            primaryConstructorVisibility = KVisibility.PUBLIC,
        )

        val result = fileWith(PKG, widget, open).mapped()
        result.diagnostics.shouldBeEmpty()

        val (hidden, visible) = result.units.map { it.unit.classDef.shouldNotBeNull() }
        hidden.hasPrivateConstructor shouldEqual true
        hidden.methods.none { it.name.isConstructor } shouldEqual true
        visible.hasPrivateConstructor shouldEqual false
        visible.methods.count { it.name.isConstructor } shouldEqual 1
    }

    @Test
    fun `a data class with a companion keeps apply and unapply alongside the handle`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val point = KClassDecl(
            packageName = PKG,
            simpleName = NES("Point"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("x"), KTypeRef.INT)],
            nested = [companion],
        )

        val result = fileWith(PKG, point).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        objectDef.nestedClasses.shouldExist { it.simpleName == NES("Companion") }
        objectDef.values.shouldExist { it.name == NES("Companion") }
        objectDef.methods.shouldExist { it.name == NES("apply") }
        objectDef.methods.shouldExist { it.name == NES("unapply") }
    }

    @Test
    fun `a nested class plus a companion both land in nestedClasses without dropping either`() {
        val inner = KClassDecl(
            packageName = PKG,
            simpleName = NES("Inner"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner, companion],
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        objectDef.nestedClasses.map { it.simpleName } shouldEqual [NES("Inner"), NES("Companion")]
    }

    @Test
    fun `a custom-named companion gets a handle named after itself`() {
        val companion = KClassDecl(packageName = PKG, simpleName = NES("Factory"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [])],
            nested = [companion],
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val owner = Scala3TypeRef(PKG, NES("Widget"))

        objectDef.nestedClasses.shouldExist { it.simpleName == NES("Factory") }
        val handleVal = objectDef.values.single { it.name == NES("Factory") }
        handleVal.type shouldEqual Scala3TypeRef(null, NES("Factory"), owner = owner)
        handleVal.jvmFieldName shouldEqual NES("Factory")
        handleVal.jvmOwnerInternalName shouldEqual JvmInternalName("arrow/core/Widget\$Factory")
    }

    @Test
    fun `a companion explicitly extending its outer class gets a handle that extends it too`() {
        // kotlinx-serialization's real shape: `companion object Default : Json(...)`, so
        // `Json.Default.configuration` resolves via ordinary inheritance from `Json` with no cast needed.
        val widgetRef = KTypeRef(PKG, NES("Widget"))
        val companion = KClassDecl(
            packageName = PKG,
            simpleName = NES("Default"),
            shape = KObject(isCompanion = true),
            superClass = widgetRef,
        )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [])],
            nested = [companion],
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val handleClass = objectDef.nestedClasses.single { it.simpleName == NES("Default") }
        handleClass.classParent shouldEqual Scala3TypeRef(PKG, NES("Widget"))
    }

    @Test
    fun `a class without a companion gets no handle`() {
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
        objectDef.shouldBeNull()
    }

    @Test
    fun `a class with nested classes but no companion leaves nestedClasses unaffected`() {
        val inner = KClassDecl(
            packageName = PKG,
            simpleName = NES("Inner"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        objectDef.nestedClasses.map { it.simpleName } shouldEqual [NES("Inner")]
        objectDef.values.filter { it.name == NES("Companion") }.shouldBeEmpty()
    }
}
