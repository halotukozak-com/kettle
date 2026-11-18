package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test

class Scala3TreeTest {
    private val pkg = NES("kettle.emitted")

    private fun classDef(name: String) = Scala3ClassDef(
        packageName = pkg,
        simpleName = NES(name),
        classParent = Scala3TypeRef.OBJECT,
    )

    private fun objectDef(name: String) = Scala3ObjectDef(
        packageName = pkg,
        simpleName = NES(name),
    )

    // --- Scala3SourceUnit path derivation ---

    @Test
    fun `tastyPath classPath and moduleClassPath for a companion pair`() {
        val unit = Scala3SourceUnit(pkg, NES("Pair"), classDef("Pair"), objectDef("Pair"))
        unit.tastyPath shouldEqual "kettle/emitted/Pair.tasty"
        unit.classPath shouldEqual "kettle/emitted/Pair.class"
        unit.moduleClassPath shouldEqual "kettle/emitted/Pair$.class"
    }

    @Test
    fun `moduleClassPath is null without an objectDef and non-null with one`() {
        val classOnly = Scala3SourceUnit(pkg, NES("Solo"), classDef("Solo"), null)
        classOnly.moduleClassPath.shouldBeNull()

        val withObject = Scala3SourceUnit(pkg, NES("Solo2"), classDef("Solo2"), objectDef("Solo2"))
        withObject.moduleClassPath.shouldNotBeNull()
    }

    @Test
    fun `unit with neither classDef nor objectDef is rejected`() {
        shouldThrow<IllegalArgumentException> {
            Scala3SourceUnit(pkg, NES("Empty"), null, null)
        }
    }

    @Test
    fun `unit whose classDef rootName disagrees is rejected`() {
        shouldThrow<IllegalArgumentException> {
            Scala3SourceUnit(pkg, NES("Foo"), classDef("Bar"), null)
        }
    }

    @Test
    fun `unit whose objectDef package disagrees is rejected`() {
        shouldThrow<IllegalArgumentException> {
            Scala3SourceUnit(
                pkg,
                NES("Foo"),
                null,
                objectDef("Foo").copy(packageName = NES("other.pkg")),
            )
        }
    }

    @Test
    fun `each variant rejects a part whose name or package disagrees with the unit`() {
        shouldThrow<IllegalArgumentException> { Scala3ClassUnit(pkg, NES("Foo"), classDef("Bar")) }
        shouldThrow<IllegalArgumentException> {
            Scala3ObjectUnit(pkg, NES("Foo"), objectDef("Foo").copy(packageName = NES("other.pkg")))
        }
        shouldThrow<IllegalArgumentException> {
            Scala3ClassAndObjectUnit(pkg, NES("Foo"), classDef("Foo"), objectDef("Bar"))
        }
        shouldThrow<IllegalArgumentException> {
            Scala3ClassAndObjectUnit(
                pkg,
                NES("Foo"),
                classDef("Foo").copy(packageName = NES("other.pkg")),
                objectDef("Foo"),
            )
        }
    }

    @Test
    fun `the factory returns the variant matching the parts it is given`() {
        Scala3SourceUnit(pkg, NES("Foo"), classDef("Foo"), null).shouldBeInstanceOf<Scala3ClassUnit>()
        Scala3SourceUnit(pkg, NES("Foo"), null, objectDef("Foo")).shouldBeInstanceOf<Scala3ObjectUnit>()
        Scala3SourceUnit(pkg, NES("Foo"), classDef("Foo"), objectDef("Foo"))
            .shouldBeInstanceOf<Scala3ClassAndObjectUnit>()
    }

    @Test
    fun `a variant exposes its owned part without an unwrap`() {
        val root: Scala3ClassDef = Scala3ClassUnit(pkg, NES("Foo"), classDef("Foo")).classDef
        val facade: Scala3ObjectDef = Scala3ObjectUnit(pkg, NES("Foo"), objectDef("Foo")).objectDef
        root.simpleName shouldEqual NES("Foo")
        facade.simpleName shouldEqual NES("Foo")
    }

    // --- Scala3TypeParam defaults ---

    @Test
    fun `Scala3TypeParam defaults to Nothing-Any bounds`() {
        val param = Scala3TypeParam(NES("T"))
        param.lowerBound shouldEqual Scala3TypeRef.NOTHING
        param.upperBound shouldEqual Scala3TypeRef.ANY
        param.variance shouldEqual Scala3Variance.INVARIANT
    }

    // --- Scala3ClassDef trait/class invariant ---

    @Test
    fun `trait requires no classParent`() {
        shouldThrow<IllegalArgumentException> {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Tr"),
                kind = Scala3Trait,
                classParent = Scala3TypeRef.OBJECT,
            )
        }
    }

    @Test
    fun `non-trait requires a non-null classParent`() {
        shouldThrow<IllegalArgumentException> {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Cls"),
                kind = Scala3PlainClass,
                classParent = null,
            )
        }
    }

    @Test
    fun `a private class must be owned by a companion`() {
        shouldThrow<IllegalArgumentException> {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Hidden"),
                classParent = Scala3TypeRef.OBJECT,
                isPrivate = true,
            )
        }
    }

    @Test
    fun `the synthetic file facade cannot be private`() {
        shouldThrow<IllegalArgumentException> {
            Scala3ObjectDef(packageName = pkg, simpleName = NES("Facade"), isSynthetic = true, isPrivate = true)
        }
    }

    @Test
    fun `a private class owned by a companion is valid`() {
        val hidden = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Hidden"),
            classParent = Scala3TypeRef.OBJECT,
            owner = Scala3TypeRef(pkg, NES("Shape")),
            isPrivate = true,
        )
        hidden.isPrivate shouldEqual true
    }

    @Test
    fun `a valid trait has no classParent`() {
        val trait = Scala3ClassDef(packageName = pkg, simpleName = NES("Tr"), kind = Scala3Trait, classParent = null)
        trait.classParent.shouldBeNull()
    }

    @Test
    fun `a valid class has a classParent`() {
        val cls = classDef("Cls")
        cls.classParent.shouldNotBeNull()
    }

    // --- Scala3TypeRef.dottedName ---

    @Test
    fun `dottedName for a packaged ref is java-lang-Object`() {
        Scala3TypeRef.OBJECT.dottedName shouldEqual NES("java.lang.Object")
    }

    @Test
    fun `dottedName for a type-parameter ref is the bare name`() {
        Scala3TypeRef.typeParam(NES("T")).dottedName shouldEqual NES("T")
    }

    // --- Scala3DefDef parameter clause distinction ---

    @Test
    fun `no parameter clause means hasParamClause is false`() {
        val defDef = Scala3DefDef(name = NES("name"), returnType = Scala3TypeRef.OBJECT, hasParamClause = false)
        defDef.hasParamClause.shouldBeFalse()
        defDef.params.shouldBeEmpty()
    }

    @Test
    fun `empty parameter clause means hasParamClause is true with no params`() {
        val defDef = Scala3DefDef(name = NES("greet"), returnType = Scala3TypeRef.OBJECT, hasParamClause = true)
        defDef.hasParamClause.shouldBeTrue()
        defDef.params.shouldBeEmpty()
    }

    @Test
    fun `params without hasParamClause is rejected`() {
        shouldThrow<IllegalArgumentException> {
            Scala3DefDef(
                name = NES("bad"),
                returnType = Scala3TypeRef.OBJECT,
                params = [Scala3Param(NES("x"), Scala3TypeRef.OBJECT)],
                hasParamClause = false,
            )
        }
    }

    @Test
    fun `a def is unqualified by default and carries a package qualifier when given one`() {
        val plain = Scala3DefDef(name = NES("apply"), returnType = Scala3TypeRef.OBJECT)
        plain.privateWithin.shouldBeNull()
        val qualified = plain.copy(privateWithin = NES("kettle.sample"))
        qualified.privateWithin shouldEqual NES("kettle.sample")
    }

    // --- Scala3ObjectDef module names ---

    @Test
    fun `moduleClassName has a dollar suffix over the simple name`() {
        val obj = objectDef("Solo")
        obj.moduleClassName shouldEqual NES("Solo$")
    }

    // --- file layout, one test per row ---

    @Test
    fun `layout row - class Foo yields Foo tasty and Foo class only`() {
        val unit = Scala3ClassUnit(pkg, NES("Foo"), classDef("Foo"))
        unit.tastyPath shouldEqual "kettle/emitted/Foo.tasty"
        unit.classPath shouldEqual "kettle/emitted/Foo.class"
        unit.moduleClassPath.shouldBeNull()
    }

    @Test
    fun `layout row - object Foo yields Foo tasty plus Foo class and Foo dollar class`() {
        val unit = Scala3ObjectUnit(pkg, NES("Foo"), objectDef("Foo"))
        unit.tastyPath shouldEqual "kettle/emitted/Foo.tasty"
        unit.moduleClassPath shouldEqual "kettle/emitted/Foo$.class"
    }

    @Test
    fun `layout row - class Foo plus object Foo share one tasty file`() {
        val unit = Scala3ClassAndObjectUnit(pkg, NES("Foo"), classDef("Foo"), objectDef("Foo"))
        unit.tastyPath shouldEqual "kettle/emitted/Foo.tasty"
        unit.classPath shouldEqual "kettle/emitted/Foo.class"
        unit.moduleClassPath shouldEqual "kettle/emitted/Foo$.class"
    }

    @Test
    fun `layout row - top-level defs in Tops-kt yield Tops dollar package tasty`() {
        val facade = Scala3ObjectDef(packageName = pkg, simpleName = NES($$"Tops$package"), isSynthetic = true)
        val unit = Scala3ObjectUnit(pkg, NES($$"Tops$package"), facade)
        unit.tastyPath shouldEqual $$"kettle/emitted/Tops$package.tasty"
        unit.moduleClassPath shouldEqual $$"kettle/emitted/Tops$package$.class"
    }

    // --- nested/applied Scala3TypeRef ---

    private val colorRef = Scala3TypeRef(NES("kettle.sample"), NES("Color"))

    @Test
    fun `owner-qualified ref has a dotted name through the owner chain and is nested`() {
        val ref = Scala3TypeRef(packageName = null, simpleName = NES("Product"), owner = Scala3TypeRef.MIRROR)
        ref.dottedName shouldEqual NES("scala.deriving.Mirror.Product")
        ref.isNested.shouldBeTrue()
    }

    @Test
    fun `applied ref renders type arguments and isApplied is true`() {
        val ref = Scala3TypeRef(NES("scala"), NES("Array"), typeArguments = [colorRef])
        ref.isApplied.shouldBeTrue()
        ref.toString() shouldEqual "scala.Array[kettle.sample.Color]"
    }

    @Test
    fun `a type-param ref cannot also be owner-qualified`() {
        shouldThrow<IllegalArgumentException> {
            Scala3TypeRef(packageName = null, simpleName = NES("T"), isTypeParamRef = true, owner = colorRef)
        }
    }

    // --- Scala3TypeRef.repeated / SCALA_IMMUTABLE_SEQ / Scala3Param.isVararg ---

    @Test
    fun `repeated builds scala repeated of the given element`() {
        val element = Scala3TypeRef.STRING
        Scala3TypeRef.repeated(element) shouldEqual Scala3TypeRef(NES("scala"), NES("<repeated>"), [element])
    }

    @Test
    fun `SCALA_IMMUTABLE_SEQ is scala collection immutable Seq`() {
        Scala3TypeRef.SCALA_IMMUTABLE_SEQ shouldEqual Scala3TypeRef(NES("scala.collection.immutable"), NES("Seq"))
    }

    @Test
    fun `Scala3Param isVararg defaults to false`() {
        val param = Scala3Param(NES("parts"), Scala3TypeRef.array(colorRef))
        param.isVararg.shouldBeFalse()
    }

    @Test
    fun `Scala3Param isVararg true when explicitly marked`() {
        val param = Scala3Param(NES("parts"), Scala3TypeRef.array(colorRef), isVararg = true)
        param.isVararg.shouldBeTrue()
    }

    // --- Scala3ClassDef case-class shape ---

    @Test
    fun `a case class with matching ctorParams and caseAccessors constructs and reports its arity`() {
        val cls = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Point"),
            classParent = Scala3TypeRef.OBJECT,
            kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("x"), Scala3TypeRef.INT)]),
            ctorParams = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
        )
        cls.arity shouldEqual 1
    }

    @Test
    fun `case accessors that do not match ctorParams one-to-one are rejected`() {
        shouldThrow<IllegalArgumentException> {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Point"),
                classParent = Scala3TypeRef.OBJECT,
                kind = Scala3CaseClass(caseAccessors = [Scala3ValDef(NES("x"), Scala3TypeRef.INT)]),
                ctorParams = [],
            )
        }
    }

    // A trait cannot be a case class any more -- Scala3ClassKind is a sealed type, so there is no way to
    // pass both `Scala3Trait` and `Scala3CaseClass` as `kind` at once; the exclusion is a compile error.

    // --- Scala3ClassDef enum-root shape ---

    @Test
    fun `an enum root carries ENUM SEALED ABSTRACT flags and the scala-reflect-Enum parent`() {
        val root = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Color"),
            classParent = Scala3TypeRef.REFLECT_ENUM,
            kind = Scala3EnumRoot,
            isSealed = true,
            isAbstract = true,
        )
        root.isEnum.shouldBeTrue()
        root.isSealed.shouldBeTrue()
        root.isAbstract.shouldBeTrue()
        root.classParent shouldEqual Scala3TypeRef.REFLECT_ENUM
    }

    // --- Scala3ObjectDef enum-case companion ---

    @Test
    fun `an object with distinct contiguous enum case ordinals constructs`() {
        val obj = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES("Color"),
            enumCases = [
                Scala3EnumCase(
                    NES("Red"),
                    0,
                    colorRef,
                ),
                Scala3EnumCase(NES("Green"), 1, colorRef),
            ],
        )
        obj.enumCases shouldHaveSize 2
    }

    @Test
    fun `duplicate enum case names are rejected`() {
        shouldThrow<IllegalArgumentException> {
            Scala3ObjectDef(
                packageName = pkg,
                simpleName = NES("Color"),
                enumCases = [
                    Scala3EnumCase(
                        NES("Red"),
                        0,
                        colorRef,
                    ),
                    Scala3EnumCase(NES("Red"), 1, colorRef),
                ],
            )
        }
    }

    @Test
    fun `non-contiguous enum case ordinals are rejected`() {
        shouldThrow<IllegalArgumentException> {
            Scala3ObjectDef(
                packageName = pkg,
                simpleName = NES("Color"),
                enumCases = [
                    Scala3EnumCase(
                        NES("Red"),
                        0,
                        colorRef,
                    ),
                    Scala3EnumCase(NES("Green"), 2, colorRef),
                ],
            )
        }
    }

    // --- Scala3Annotation ---

    @Test
    fun `an annotation with a term argument is attachable to an enum root`() {
        val annotation = Scala3Annotation(
            type = Scala3TypeRef.CHILD_ANNOTATION,
            argument = TermOwnerArg(colorRef, NES("Red")),
        )
        val root = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Color"),
            classParent = Scala3TypeRef.REFLECT_ENUM,
            kind = Scala3EnumRoot,
            isSealed = true,
            annotations = [annotation],
        )
        root.annotations shouldEqual listOf(annotation)
    }

    // --- sealed @Child argument shapes ---

    private val circleRef = Scala3TypeRef(NES("kettle.emitted"), NES("Circle"))

    @Test
    fun `an annotation with a class-shaped type argument constructs`() {
        val annotation = Scala3Annotation(argument = TypeArg(circleRef))
        annotation.argument shouldEqual TypeArg(circleRef)
    }

    @Test
    fun `an annotation with a top-level term argument constructs`() {
        val annotation = Scala3Annotation(argument = TermPackageArg(NES("kettle.emitted"), NES("Loading")))
        annotation.argument shouldEqual TermPackageArg(NES("kettle.emitted"), NES("Loading"))
    }

    @Test
    fun `an annotation with a companion-owned term argument still constructs unchanged`() {
        val annotation = Scala3Annotation(argument = TermOwnerArg(colorRef, NES("RED")))
        annotation.argument shouldEqual TermOwnerArg(colorRef, NES("RED"))
    }

    @Test
    fun `a sealed trait root carries a class-shaped child annotation`() {
        val root = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Shape"),
            kind = Scala3Trait,
            isSealed = true,
            annotations = [Scala3Annotation(argument = TypeArg(circleRef))],
        )
        root.isSealed.shouldBeTrue()
        root.annotations shouldHaveSize 1
    }

    // --- regression: existing construction is unaffected ---

    @Test
    fun `plain Scala3ClassDef has all-default optional fields`() {
        val cls = classDef("Plain")
        cls.isCase.shouldBeFalse()
        cls.isEnum.shouldBeFalse()
        cls.ctorParams.shouldBeEmpty()
        cls.annotations.shouldBeEmpty()
    }

    // --- Scala3DefDef.receiverParam ---

    @Test
    fun `a Scala3DefDef with a receiverParam constructs and reports isExtension true`() {
        val defDef = Scala3DefDef(
            name = NES("double"),
            returnType = Scala3TypeRef.INT,
            receiverParam = Scala3Param(NES("self"), colorRef),
        )
        defDef.isExtension.shouldBeTrue()
        defDef.hasParamClause.shouldBeTrue()
    }

    @Test
    fun `a Scala3DefDef with no receiverParam reports isExtension false`() {
        val defDef = Scala3DefDef(name = NES("greet"), returnType = Scala3TypeRef.OBJECT)
        defDef.isExtension.shouldBeFalse()
    }

    @Test
    fun `a receiverParam with hasParamClause false is the extension property getter shape`() {
        val getter = Scala3DefDef(
            name = NES("size"),
            returnType = Scala3TypeRef.INT,
            receiverParam = Scala3Param(NES("self"), colorRef),
            hasParamClause = false,
        )

        getter.params.isEmpty() shouldEqual true
    }

    @Test
    fun `a receiverParam whose name collides with an own param is rejected`() {
        val exception = shouldThrow<IllegalArgumentException> {
            Scala3DefDef(
                name = NES("bad2"),
                returnType = Scala3TypeRef.INT,
                receiverParam = Scala3Param(NES("self"), colorRef),
                params = [Scala3Param(NES("self"), Scala3TypeRef.INT)],
            )
        }
        exception.message.shouldNotBeNull() shouldContain "bad2"
        exception.message.shouldNotBeNull() shouldContain "self"
    }

    // --- Scala3DefDef.contextParams ---

    @Test
    fun `a Scala3DefDef with a contextParams entry has a parenthesized param clause`() {
        val defDef = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(NES("logger"), colorRef)],
        )
        defDef.hasParamClause.shouldBeTrue()
    }

    @Test
    fun `contextParams with hasParamClause false is rejected -- a contextual function is always fully parenthesized`() {
        shouldThrow<IllegalArgumentException> {
            Scala3DefDef(
                name = NES("bad3"),
                returnType = Scala3TypeRef.STRING,
                contextParams = [Scala3Param(NES("logger"), colorRef)],
                hasParamClause = false,
            )
        }
    }

    @Test
    fun `a contextParams entry whose name collides with an own param is rejected`() {
        val exception = shouldThrow<IllegalArgumentException> {
            Scala3DefDef(
                name = NES("bad4"),
                returnType = Scala3TypeRef.STRING,
                contextParams = [Scala3Param(NES("logger"), colorRef)],
                params = [Scala3Param(NES("logger"), Scala3TypeRef.STRING)],
            )
        }
        exception.message.shouldNotBeNull() shouldContain "bad4"
        exception.message.shouldNotBeNull() shouldContain "logger"
    }

    @Test
    fun `a contextParams entry whose name collides with the receiverParam is rejected`() {
        val exception = shouldThrow<IllegalArgumentException> {
            Scala3DefDef(
                name = NES("bad5"),
                returnType = Scala3TypeRef.STRING,
                receiverParam = Scala3Param(NES("logger"), colorRef),
                contextParams = [Scala3Param(NES("logger"), colorRef)],
            )
        }
        exception.message.shouldNotBeNull() shouldContain "bad5"
        exception.message.shouldNotBeNull() shouldContain "logger"
    }

    @Test
    fun `two contextParams entries sharing the same name are rejected`() {
        val exception = shouldThrow<IllegalArgumentException> {
            Scala3DefDef(
                name = NES("bad6"),
                returnType = Scala3TypeRef.STRING,
                contextParams = [
                    Scala3Param(
                        NES("logger"),
                        colorRef,
                    ),
                    Scala3Param(NES("logger"), colorRef),
                ],
            )
        }
        exception.message.shouldNotBeNull() shouldContain "bad6"
        exception.message.shouldNotBeNull() shouldContain "logger"
    }

    // --- Scala3ObjectDef.nestedClasses/nestedObjects and Scala3ClassDef.owner ---

    private fun nestedClassDef(name: String, owner: Scala3TypeRef) = Scala3ClassDef(
        packageName = pkg,
        simpleName = NES(name),
        classParent = Scala3TypeRef.OBJECT,
        owner = owner,
    )

    @Test
    fun `a Scala3ObjectDef with a valid nestedClasses entry constructs`() {
        val ownerRef = Scala3TypeRef(pkg, NES("Either"))
        val obj = objectDef("Either").copy(nestedClasses = [nestedClassDef("Left", ownerRef)])
        obj.nestedClasses shouldHaveSize 1
        obj.nestedClasses.single().simpleName shouldEqual NES("Left")
    }

    @Test
    fun `a nestedClasses entry with a dotted simpleName is rejected`() {
        val ownerRef = Scala3TypeRef(pkg, NES("Either"))
        shouldThrow<IllegalArgumentException> {
            objectDef("Either").copy(nestedClasses = [nestedClassDef("Either.Left", ownerRef)])
        }
    }

    @Test
    fun `duplicate nestedClasses names are rejected`() {
        val ownerRef = Scala3TypeRef(pkg, NES("Either"))
        shouldThrow<IllegalArgumentException> {
            objectDef("Either").copy(
                nestedClasses = [nestedClassDef("Left", ownerRef), nestedClassDef("Left", ownerRef)],
            )
        }
    }

    @Test
    fun `a nestedObjects entry with no matching nestedClasses entry but no apply method is a standalone singleton and constructs`() {
        // A standalone nested singleton (no nestedClasses sibling, no synthesised `apply`) is a legal shape:
        // a Kotlin `object`/`data object` that is a sealed-hierarchy child declared in its parent's class
        // body.
        val obj = objectDef("Either").copy(nestedObjects = [objectDef("Left")])
        obj.nestedObjects shouldHaveSize 1
        obj.nestedClasses.shouldBeEmpty()
    }

    @Test
    fun `a nestedObjects entry with no matching nestedClasses entry that DOES carry an apply method is still rejected as an orphaned companion`() {
        // The discriminator is [Scala3ObjectDef.methods] carrying a synthesised `apply` -- a nested
        // case-class companion ALWAYS carries one (CaseClassSynthesis.companionMembers), so an unpaired
        // entry with `apply` is a real bug: an orphaned companion, not a standalone singleton.
        val applyMethod = Scala3DefDef(name = NES("apply"), returnType = Scala3TypeRef(pkg, NES("Left")))
        shouldThrow<IllegalArgumentException> {
            objectDef("Either").copy(nestedObjects = [objectDef("Left").copy(methods = [applyMethod])])
        }
    }

    @Test
    fun `a nestedObjects entry with an operator-alias apply forwarder is a legitimate standalone singleton, not an orphaned companion`() {
        // A real Kotlin `operator fun invoke(...)` forwards through the operator-alias mechanism to a
        // Scala method literally named "apply" -- a genuine business method, not CaseClassSynthesis output.
        // The discriminator must key off `synthesis is Scala3OperatorAlias`, not mere method name, or every
        // such singleton would be wrongly rejected as an "orphaned companion".
        val aliasedApply = Scala3DefDef(
            name = NES("apply"),
            returnType = Scala3TypeRef(pkg, NES("Body")),
            synthesis = Scala3OperatorAlias(NES("invoke")),
        )
        val obj = objectDef(
            "BodyMode",
        ).copy(nestedObjects = [objectDef("Memory").copy(methods = [aliasedApply])])
        obj.nestedObjects shouldHaveSize 1
    }

    @Test
    fun `a nestedObjects entry with a dotted simpleName is rejected even when standalone`() {
        shouldThrow<IllegalArgumentException> {
            objectDef("Either").copy(nestedObjects = [objectDef("Body2.Mem")])
        }
    }

    @Test
    fun `duplicate nestedObjects names are rejected`() {
        shouldThrow<IllegalArgumentException> {
            objectDef("Either").copy(nestedObjects = [objectDef("Mem"), objectDef("Mem")])
        }
    }

    @Test
    fun `a nestedClasses entry with no owner is rejected`() {
        shouldThrow<IllegalArgumentException> {
            objectDef("Either").copy(
                nestedClasses = [classDef("Left")],
            )
        }
    }

    @Test
    fun `a nestedClasses entry with a matching nestedObjects companion constructs`() {
        val ownerRef = Scala3TypeRef(pkg, NES("Either"))
        val obj = objectDef("Either").copy(
            nestedClasses = [nestedClassDef("Left", ownerRef)],
            nestedObjects = [objectDef("Left")],
        )
        obj.nestedObjects shouldHaveSize 1
    }

    @Test
    fun `an owner-qualified Scala3ClassDef with no packageName is rejected`() {
        shouldThrow<IllegalArgumentException> {
            Scala3ClassDef(
                packageName = null,
                simpleName = NES("Left"),
                classParent = Scala3TypeRef.OBJECT,
                owner = Scala3TypeRef(pkg, NES("Either")),
            )
        }
    }

    @Test
    fun `Scala3ClassDef with no owner defaults to null (top-level, unaffected)`() {
        val cls = classDef("Plain2")
        cls.owner.shouldBeNull()
    }

    // --- Scala3DefDef.isAbstract / Scala3ValDef.isAbstract ---

    @Test
    fun `Scala3DefDef without isAbstract defaults to false, preserving every existing construction site`() {
        val defDef = Scala3DefDef(name = NES("f"), returnType = Scala3TypeRef.OBJECT)
        defDef.isAbstract.shouldBeFalse()
    }

    @Test
    fun `Scala3DefDef copy with isAbstract true reports isAbstract true and is not equal to the original`() {
        val defDef = Scala3DefDef(name = NES("f"), returnType = Scala3TypeRef.OBJECT)
        val abstractCopy = defDef.copy(isAbstract = true)
        abstractCopy.isAbstract.shouldBeTrue()
        defDef shouldNotEqual abstractCopy
    }

    @Test
    fun `Scala3ValDef without isAbstract defaults to false, preserving every existing construction site`() {
        val valDef = Scala3ValDef(NES("x"), Scala3TypeRef.INT)
        valDef.isAbstract.shouldBeFalse()
    }

    @Test
    fun `Scala3ValDef copy with isAbstract true reports isAbstract true and is not equal to the original`() {
        val valDef = Scala3ValDef(NES("x"), Scala3TypeRef.INT)
        val abstractCopy = valDef.copy(isAbstract = true)
        abstractCopy.isAbstract.shouldBeTrue()
        valDef shouldNotEqual abstractCopy
    }

    // --- Scala3TypeRef invariants and shapes ---

    @Test
    fun `a package-less top-level ref is rejected`() {
        val e = shouldThrow<IllegalArgumentException> {
            Scala3TypeRef(null, NES("Foo"))
        }
        e.message shouldEqual
            "a named top-level type needs a package, and a type-parameter ref or an owner-qualified type must " +
            "have none; got packageName='null', isTypeParamRef=false, owner=null"
    }

    @Test
    fun `a type-param ref carrying a package is rejected`() {
        val e = shouldThrow<IllegalArgumentException> {
            Scala3TypeRef(NES("p.q"), NES("T"), isTypeParamRef = true)
        }
        e.message shouldEqual
            "a named top-level type needs a package, and a type-parameter ref or an owner-qualified type must " +
            "have none; got packageName='p.q', isTypeParamRef=true, owner=null"
    }

    @Test
    fun `an owner-qualified ref carrying a package is rejected`() {
        val e = shouldThrow<IllegalArgumentException> {
            Scala3TypeRef(NES("p.q"), NES("Inner"), owner = colorRef)
        }
        e.message shouldEqual
            "a named top-level type needs a package, and a type-parameter ref or an owner-qualified type must " +
            "have none; got packageName='p.q', isTypeParamRef=false, owner=kettle.sample.Color"
    }

    @Test
    fun `an alias that is also a type-param ref is rejected`() {
        val e = shouldThrow<IllegalArgumentException> {
            Scala3TypeRef(null, NES("T"), isTypeParamRef = true, aliasExpansion = Scala3TypeRef.STRING)
        }
        e.message shouldEqual "an alias reference cannot be a type-parameter ref or owner-qualified; got T"
    }

    @Test
    fun `an alias that is also owner-qualified is rejected`() {
        val e = shouldThrow<IllegalArgumentException> {
            Scala3TypeRef(null, NES("A"), owner = colorRef, aliasExpansion = Scala3TypeRef.STRING)
        }
        e.message shouldEqual "an alias reference cannot be a type-parameter ref or owner-qualified; got A"
    }

    @Test
    fun `an aliasModule without an aliasExpansion is rejected`() {
        val e = shouldThrow<IllegalArgumentException> {
            Scala3TypeRef(NES("p.q"), NES("A"), aliasModule = $$"A$package")
        }
        e.message shouldEqual "aliasModule requires a non-null aliasExpansion; got A"
    }

    @Test
    fun `top-level applied ref shape`() {
        val ref = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])
        ref.toString() shouldEqual "java.util.List[java.lang.String]"
        ref.dottedName shouldEqual NES("java.util.List")
        ref.isNested.shouldBeFalse()
        ref.isApplied.shouldBeTrue()
        ref.isScalaArray.shouldBeFalse()
        ref.owner.shouldBeNull()
        ref.aliasExpansion.shouldBeNull()
        ref.aliasModule.shouldBeNull()
        ref.packageName shouldEqual NES("java.util")
        ref.isTypeParamRef.shouldBeFalse()
    }

    @Test
    fun `type-param ref shape`() {
        val ref = Scala3TypeRef.typeParam(NES("T"))
        ref.toString() shouldEqual "T"
        ref.dottedName shouldEqual NES("T")
        ref.isNested.shouldBeFalse()
        ref.isApplied.shouldBeFalse()
        ref.isScalaArray.shouldBeFalse()
        ref.owner.shouldBeNull()
        ref.aliasExpansion.shouldBeNull()
        ref.aliasModule.shouldBeNull()
        ref.packageName.shouldBeNull()
        ref.isTypeParamRef.shouldBeTrue()
    }

    @Test
    fun `two-level nested ref shape`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))
        val mid = Scala3TypeRef(null, NES("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, NES("Leaf"), owner = mid)
        leaf.toString() shouldEqual "a.b.Root.Mid.Leaf"
        leaf.dottedName shouldEqual NES("a.b.Root.Mid.Leaf")
        leaf.isNested.shouldBeTrue()
        leaf.isApplied.shouldBeFalse()
        leaf.isScalaArray.shouldBeFalse()
        leaf.owner shouldEqual mid
        leaf.aliasExpansion.shouldBeNull()
        leaf.aliasModule.shouldBeNull()
        leaf.packageName.shouldBeNull()
        leaf.isTypeParamRef.shouldBeFalse()
    }

    @Test
    fun `alias ref shape with a module`() {
        val ref = Scala3TypeRef(
            NES("p.q"),
            NES("Str"),
            aliasExpansion = Scala3TypeRef.STRING,
            aliasModule = $$"Str$package",
        )
        ref.toString() shouldEqual "p.q.Str"
        ref.dottedName shouldEqual NES("p.q.Str")
        ref.isNested.shouldBeFalse()
        ref.isApplied.shouldBeFalse()
        ref.isScalaArray.shouldBeFalse()
        ref.owner.shouldBeNull()
        ref.aliasExpansion shouldEqual Scala3TypeRef.STRING
        ref.aliasModule shouldEqual $$"Str$package"
        ref.packageName shouldEqual NES("p.q")
        ref.isTypeParamRef.shouldBeFalse()
    }

    @Test
    fun `alias ref shape across packages has no module`() {
        val ref = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        ref.toString() shouldEqual "p.q.Str"
        ref.dottedName shouldEqual NES("p.q.Str")
        ref.isNested.shouldBeFalse()
        ref.isApplied.shouldBeFalse()
        ref.isScalaArray.shouldBeFalse()
        ref.owner.shouldBeNull()
        ref.aliasExpansion shouldEqual Scala3TypeRef.STRING
        ref.aliasModule.shouldBeNull()
        ref.packageName shouldEqual NES("p.q")
        ref.isTypeParamRef.shouldBeFalse()
    }

    @Test
    fun `isScalaArray is true only for scala Array itself`() {
        Scala3TypeRef.array(Scala3TypeRef.INT).isScalaArray.shouldBeTrue()
        Scala3TypeRef(NES("com.example"), NES("Array")).isScalaArray.shouldBeFalse()
    }

    @Test
    fun `equal values of each ref shape compare equal with equal hashCode`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))

        val topLevelA = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])
        val topLevelB = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])
        topLevelB shouldEqual topLevelA
        topLevelB.hashCode() shouldEqual topLevelA.hashCode()

        val typeParamA = Scala3TypeRef.typeParam(NES("T"))
        val typeParamB = Scala3TypeRef.typeParam(NES("T"))
        typeParamB shouldEqual typeParamA
        typeParamB.hashCode() shouldEqual typeParamA.hashCode()

        val nestedA = Scala3TypeRef(null, NES("Mid"), owner = root)
        val nestedB = Scala3TypeRef(null, NES("Mid"), owner = Scala3TypeRef(NES("a.b"), NES("Root")))
        nestedB shouldEqual nestedA
        nestedB.hashCode() shouldEqual nestedA.hashCode()

        val aliasA = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        val aliasB = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        aliasB shouldEqual aliasA
        aliasB.hashCode() shouldEqual aliasA.hashCode()

        val topLevel = Scala3TypeRef(NES("p.q"), NES("A"))
        val alias = Scala3TypeRef(NES("p.q"), NES("A"), aliasExpansion = Scala3TypeRef.STRING)
        topLevel shouldNotEqual alias
    }

    // --- Scala3TypeRef sealed hierarchy: the flat factory dispatches to the matching variant ---

    @Test
    fun `the flat factory returns TopLevel for a package-rooted ref`() {
        val ref = Scala3TypeRef(NES("p.q"), NES("A"))
        ref.shouldBeInstanceOf<Scala3TypeRef.TopLevel>()
        ref shouldEqual Scala3TypeRef.TopLevel(NES("p.q"), NES("A"))
    }

    @Test
    fun `the flat factory returns TypeParam for a type-parameter ref`() {
        val ref = Scala3TypeRef(packageName = null, simpleName = NES("T"), isTypeParamRef = true)
        ref.shouldBeInstanceOf<Scala3TypeRef.TypeParam>()
        Scala3TypeRef.TypeParam(NES("T")) shouldEqual Scala3TypeRef.typeParam(NES("T"))
    }

    @Test
    fun `the flat factory returns Nested carrying the given owner`() {
        val owner = Scala3TypeRef(NES("a.b"), NES("Root"))
        val ref = Scala3TypeRef(packageName = null, simpleName = NES("Mid"), owner = owner)
        (ref as Scala3TypeRef.Nested).owner shouldBeSameInstanceAs owner
        Scala3TypeRef.MIRROR_PRODUCT.shouldBeInstanceOf<Scala3TypeRef.Nested>()
    }

    @Test
    fun `the flat factory returns Alias carrying expansion and module`() {
        val ref = Scala3TypeRef(
            NES("p.q"),
            NES("Str"),
            aliasExpansion = Scala3TypeRef.STRING,
            aliasModule = $$"Str$package",
        )
        ref.shouldBeInstanceOf<Scala3TypeRef.Alias>()
        ref.aliasExpansion shouldEqual Scala3TypeRef.STRING
        ref.aliasModule shouldEqual $$"Str$package"
    }

    @Test
    fun `withTypeArguments keeps the variant and replaces the arguments`() {
        val topLevel = Scala3TypeRef(NES("java.util"), NES("List")).withTypeArguments([Scala3TypeRef.STRING])
        topLevel.shouldBeInstanceOf<Scala3TypeRef.TopLevel>()
        topLevel.typeArguments shouldEqual [Scala3TypeRef.STRING]

        val typeParam = Scala3TypeRef.typeParam(NES("T")).withTypeArguments([Scala3TypeRef.ANY])
        typeParam.shouldBeInstanceOf<Scala3TypeRef.TypeParam>()
        typeParam.typeArguments shouldEqual [Scala3TypeRef.ANY]

        val owner = Scala3TypeRef(NES("a.b"), NES("Root"))
        val nested = Scala3TypeRef(packageName = null, simpleName = NES("Mid"), owner = owner)
            .withTypeArguments([Scala3TypeRef.INT])
        nested.shouldBeInstanceOf<Scala3TypeRef.Nested>()
        nested.typeArguments shouldEqual [Scala3TypeRef.INT]

        val alias = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
            .withTypeArguments([Scala3TypeRef.BOOLEAN])
        alias.shouldBeInstanceOf<Scala3TypeRef.Alias>()
        alias.typeArguments shouldEqual [Scala3TypeRef.BOOLEAN]
    }

    @Test
    fun `every variant prints dottedName and its type arguments`() {
        val ref = Scala3TypeRef.TopLevel(NES("java.util"), NES("List"), [Scala3TypeRef.STRING])
        ref.toString() shouldEqual "java.util.List[java.lang.String]"
    }
}
