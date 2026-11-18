package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.Scala3TastyEmitter
import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3EnumCase
import halotukozak.kettle.model.scala3.Scala3EnumRoot
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class RuntimeBackingSpecUnitVariantTest {
    private val pkg = NES("kettle.sample")
    private val color = Scala3TypeRef(pkg, NES("Color"))

    private val caseUnit = Scala3ClassAndObjectUnit(
        pkg,
        NES("Point"),
        Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Point"),
            classParent = Scala3TypeRef.OBJECT,
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("x"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
        ),
        Scala3ObjectDef(packageName = pkg, simpleName = NES("Point")),
    )

    private val enumUnit = Scala3ClassAndObjectUnit(
        pkg,
        NES("Color"),
        Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Color"),
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [Scala3TypeRef.REFLECT_ENUM],
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
        ),
        Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Color"),
            enumCases = ["RED", "GREEN"].mapIndexed { i, n -> Scala3EnumCase(NES(n), i, color) },
        ),
    )

    private val objectUnit = Scala3ObjectUnit(
        pkg,
        NES("Solo"),
        Scala3ObjectDef(packageName = pkg, simpleName = NES("Solo")),
    )

    private val plainWithProperty = Scala3ClassUnit(
        pkg,
        NES("Box"),
        Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Box"),
            classParent = Scala3TypeRef.OBJECT,
            values = [Scala3ValDef(NES("value"), Scala3TypeRef.INT)],
        ),
    )

    private val plainEmpty = Scala3ClassUnit(
        pkg,
        NES("Widget"),
        Scala3ClassDef(packageName = pkg, simpleName = NES("Widget"), classParent = Scala3TypeRef.OBJECT),
    )

    @Test
    fun `an object-only unit gets a module facade spec`() {
        RuntimeBackingSpec.allFor(objectUnit).single().shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        RuntimeBackingSpec.of(objectUnit).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
    }

    @Test
    fun `a class-and-object unit with a case class gets a case spec`() {
        RuntimeBackingSpec.render(RuntimeBackingSpec.of(caseUnit).shouldNotBeNull()) shouldEqual
            "kettle-backing 1\nkind case\nroot kettle/sample/Point\nmodule kettle/sample/Point$\n" +
            "simple Point\naccessor x I\n"
    }

    @Test
    fun `a class-and-object unit with an enum root gets an enum spec with ordered entries`() {
        RuntimeBackingSpec.render(RuntimeBackingSpec.of(enumUnit).shouldNotBeNull()) shouldEqual
            "kettle-backing 1\nkind enum\nroot kettle/sample/Color\nmodule kettle/sample/Color$\n" +
            "simple Color\nentry RED\nentry GREEN\n"
    }

    @Test
    fun `a class-only unit with properties gets a plain accessors spec`() {
        RuntimeBackingSpec.allFor(plainWithProperty) shouldHaveSize 1
        RuntimeBackingSpec.of(plainWithProperty).shouldBeInstanceOf<RuntimeBackingSpec.PlainAccessors>()
    }

    @Test
    fun `a class-only unit without properties gets no spec`() {
        RuntimeBackingSpec.of(plainEmpty).shouldBeNull()
        RuntimeBackingSpec.allFor(plainEmpty) shouldHaveSize 0
    }

    @Test
    fun `writeTo writes the module class only when the unit has an object`(
        @TempDir tmp: Path,
    ) {
        fun written(unit: Scala3SourceUnit) =
            Scala3TastyEmitter().writeTo(unit, tmp.resolve(unit.rootName.toString()), createRootClassFile = false)
                .map { it.fileName.toString() }

        written(plainEmpty) shouldEqual listOf("Widget.tasty")
        written(objectUnit) shouldEqual listOf("Solo.tasty", "Solo$.class", "Solo.module_facade.kettle-backing")
        written(caseUnit).take(2) shouldEqual listOf("Point.tasty", "Point$.class")
    }
}
