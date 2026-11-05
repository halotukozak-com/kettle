@file:Suppress("UnusedDataClassCopyResult")

package dev.kettle.model.scala3

import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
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
        assertEquals("kettle/emitted/Pair.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Pair.class", unit.classPath)
        assertEquals("kettle/emitted/Pair$.class", unit.moduleClassPath)
    }

    @Test
    fun `moduleClassPath is null without an objectDef and non-null with one`() {
        val classOnly = Scala3SourceUnit(pkg, NES("Solo"), classDef("Solo"), null)
        assertNull(classOnly.moduleClassPath)

        val withObject = Scala3SourceUnit(pkg, NES("Solo2"), classDef("Solo2"), objectDef("Solo2"))
        assertNotNull(withObject.moduleClassPath)
    }

    @Test
    fun `unit with neither classDef nor objectDef is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(pkg, NES("Empty"), null, null)
        }
    }

    @Test
    fun `unit whose classDef rootName disagrees is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(pkg, NES("Foo"), classDef("Bar"), null)
        }
    }

    @Test
    fun `unit whose objectDef package disagrees is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(
                pkg,
                NES("Foo"),
                null,
                objectDef("Foo").copy(packageName = NES("other.pkg")),
            )
        }
    }

    // --- Scala3TypeParam defaults ---

    @Test
    fun `Scala3TypeParam defaults to Nothing-Any bounds`() {
        val param = Scala3TypeParam(NES("T"))
        assertEquals(Scala3TypeRef.NOTHING, param.lowerBound)
        assertEquals(Scala3TypeRef.ANY, param.upperBound)
        assertEquals(Scala3Variance.INVARIANT, param.variance)
    }

    // --- Scala3ClassDef trait/class invariant ---

    @Test
    fun `trait requires no classParent`() {
        assertThrows(IllegalArgumentException::class.java) {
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
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Cls"),
                kind = Scala3PlainClass,
                classParent = null,
            )
        }
    }

    @Test
    fun `a valid trait has no classParent`() {
        val trait =
            Scala3ClassDef(packageName = pkg, simpleName = NES("Tr"), kind = Scala3Trait, classParent = null)
        assertNull(trait.classParent)
    }

    @Test
    fun `a valid class has a classParent`() {
        val cls = classDef("Cls")
        assertNotNull(cls.classParent)
    }

    // --- Scala3TypeRef.dottedName ---

    @Test
    fun `dottedName for a packaged ref is java-lang-Object`() {
        assertEquals(NES("java.lang.Object"), Scala3TypeRef.OBJECT.dottedName)
    }

    @Test
    fun `dottedName for a type-parameter ref is the bare name`() {
        assertEquals(NES("T"), Scala3TypeRef.typeParam(NES("T")).dottedName)
    }

    // --- Scala3DefDef parameter clause distinction ---

    @Test
    fun `no parameter clause means hasParamClause is false`() {
        val defDef =
            Scala3DefDef(name = NES("name"), returnType = Scala3TypeRef.OBJECT, hasParamClause = false)
        assertFalse(defDef.hasParamClause)
        assertTrue(defDef.params.isEmpty())
    }

    @Test
    fun `empty parameter clause means hasParamClause is true with no params`() {
        val defDef =
            Scala3DefDef(name = NES("greet"), returnType = Scala3TypeRef.OBJECT, hasParamClause = true)
        assertTrue(defDef.hasParamClause)
        assertTrue(defDef.params.isEmpty())
    }

    @Test
    fun `params without hasParamClause is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = NES("bad"),
                returnType = Scala3TypeRef.OBJECT,
                params = [Scala3Param(NES("x"), Scala3TypeRef.OBJECT)],
                hasParamClause = false,
            )
        }
    }

    // --- Scala3ObjectDef module names ---

    @Test
    fun `moduleClassName has a dollar suffix over the simple name`() {
        val obj = objectDef("Solo")
        assertEquals(NES("Solo$"), obj.moduleClassName)
    }

    // --- file layout, one test per row ---

    @Test
    fun `layout row - class Foo yields Foo tasty and Foo class only`() {
        val unit = Scala3SourceUnit(pkg, NES("Foo"), classDef("Foo"), null)
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Foo.class", unit.classPath)
        assertNull(unit.moduleClassPath)
    }

    @Test
    fun `layout row - object Foo yields Foo tasty plus Foo class and Foo dollar class`() {
        val unit = Scala3SourceUnit(pkg, NES("Foo"), null, objectDef("Foo"))
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Foo$.class", unit.moduleClassPath)
    }

    @Test
    fun `layout row - class Foo plus object Foo share one tasty file`() {
        val unit = Scala3SourceUnit(pkg, NES("Foo"), classDef("Foo"), objectDef("Foo"))
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Foo.class", unit.classPath)
        assertEquals("kettle/emitted/Foo$.class", unit.moduleClassPath)
    }

    @Test
    fun `layout row - top-level defs in Tops-kt yield Tops dollar package tasty`() {
        val facade =
            Scala3ObjectDef(packageName = pkg, simpleName = NES($$"Tops$package"), isSynthetic = true)
        val unit = Scala3SourceUnit(pkg, NES($$"Tops$package"), null, facade)
        assertEquals($$"kettle/emitted/Tops$package.tasty", unit.tastyPath)
        assertEquals($$"kettle/emitted/Tops$package$.class", unit.moduleClassPath)
    }

    // --- nested/applied Scala3TypeRef ---

    private val colorRef = Scala3TypeRef(NES("kettle.sample"), NES("Color"))

    @Test
    fun `owner-qualified ref has a dotted name through the owner chain and is nested`() {
        val ref =
            Scala3TypeRef(packageName = null, simpleName = NES("Product"), owner = Scala3TypeRef.MIRROR)
        assertEquals(NES("scala.deriving.Mirror.Product"), ref.dottedName)
        assertTrue(ref.isNested)
    }

    @Test
    fun `applied ref renders type arguments and isApplied is true`() {
        val ref = Scala3TypeRef(NES("scala"), NES("Array"), typeArguments = [colorRef])
        assertTrue(ref.isApplied)
        assertEquals("scala.Array[kettle.sample.Color]", ref.toString())
    }

    @Test
    fun `a type-param ref cannot also be owner-qualified`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3TypeRef(packageName = null, simpleName = NES("T"), isTypeParamRef = true, owner = colorRef)
        }
    }

    // --- Scala3TypeRef.repeated / SCALA_IMMUTABLE_SEQ / Scala3Param.isVararg ---

    @Test
    fun `repeated builds scala repeated of the given element`() {
        val element = Scala3TypeRef.STRING
        assertEquals(
            Scala3TypeRef(NES("scala"), NES("<repeated>"), [element]),
            Scala3TypeRef.repeated(element),
        )
    }

    @Test
    fun `SCALA_IMMUTABLE_SEQ is scala collection immutable Seq`() {
        assertEquals(
            Scala3TypeRef(NES("scala.collection.immutable"), NES("Seq")),
            Scala3TypeRef.SCALA_IMMUTABLE_SEQ,
        )
    }

    @Test
    fun `Scala3Param isVararg defaults to false`() {
        val param = Scala3Param(NES("parts"), Scala3TypeRef.array(colorRef))
        assertFalse(param.isVararg)
    }

    @Test
    fun `Scala3Param isVararg true when explicitly marked`() {
        val param = Scala3Param(NES("parts"), Scala3TypeRef.array(colorRef), isVararg = true)
        assertTrue(param.isVararg)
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
        assertEquals(1, cls.arity)
    }

    @Test
    fun `case accessors that do not match ctorParams one-to-one are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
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
        assertTrue(root.isEnum)
        assertTrue(root.isSealed)
        assertTrue(root.isAbstract)
        assertEquals(Scala3TypeRef.REFLECT_ENUM, root.classParent)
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
                ), Scala3EnumCase(NES("Green"), 1, colorRef),
            ],
        )
        assertEquals(2, obj.enumCases.size)
    }

    @Test
    fun `duplicate enum case names are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ObjectDef(
                packageName = pkg,
                simpleName = NES("Color"),
                enumCases = [
                    Scala3EnumCase(
                        NES("Red"),
                        0,
                        colorRef,
                    ), Scala3EnumCase(NES("Red"), 1, colorRef),
                ],
            )
        }
    }

    @Test
    fun `non-contiguous enum case ordinals are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ObjectDef(
                packageName = pkg,
                simpleName = NES("Color"),
                enumCases = [
                    Scala3EnumCase(
                        NES("Red"),
                        0,
                        colorRef,
                    ), Scala3EnumCase(NES("Green"), 2, colorRef),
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
        assertEquals(listOf(annotation), root.annotations)
    }

    // --- sealed @Child argument shapes ---

    private val circleRef = Scala3TypeRef(NES("kettle.emitted"), NES("Circle"))

    @Test
    fun `an annotation with a class-shaped type argument constructs`() {
        val annotation = Scala3Annotation(argument = TypeArg(circleRef))
        assertEquals(TypeArg(circleRef), annotation.argument)
    }

    @Test
    fun `an annotation with a top-level term argument constructs`() {
        val annotation =
            Scala3Annotation(argument = TermPackageArg(NES("kettle.emitted"), NES("Loading")))
        assertEquals(TermPackageArg(NES("kettle.emitted"), NES("Loading")), annotation.argument)
    }

    @Test
    fun `an annotation with a companion-owned term argument still constructs exactly as it did in Phase 4`() {
        val annotation = Scala3Annotation(argument = TermOwnerArg(colorRef, NES("RED")))
        assertEquals(TermOwnerArg(colorRef, NES("RED")), annotation.argument)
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
        assertTrue(root.isSealed)
        assertEquals(1, root.annotations.size)
    }

    // --- regression: existing construction is unaffected ---

    @Test
    fun `plain Scala3ClassDef has all-default Phase 4 fields`() {
        val cls = classDef("Plain")
        assertFalse(cls.isCase)
        assertFalse(cls.isEnum)
        assertTrue(cls.ctorParams.isEmpty())
        assertTrue(cls.annotations.isEmpty())
    }

    // --- Scala3DefDef.receiverParam ---

    @Test
    fun `a Scala3DefDef with a receiverParam constructs and reports isExtension true`() {
        val defDef = Scala3DefDef(
            name = NES("double"),
            returnType = Scala3TypeRef.INT,
            receiverParam = Scala3Param(NES("self"), colorRef),
        )
        assertTrue(defDef.isExtension)
        assertTrue(defDef.hasParamClause)
    }

    @Test
    fun `a Scala3DefDef with no receiverParam reports isExtension false`() {
        val defDef = Scala3DefDef(name = NES("greet"), returnType = Scala3TypeRef.OBJECT)
        assertFalse(defDef.isExtension)
    }

    @Test
    fun `a receiverParam with hasParamClause false is rejected -- extension functions are always fully parenthesized`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = NES("bad"),
                returnType = Scala3TypeRef.INT,
                receiverParam = Scala3Param(NES("self"), colorRef),
                hasParamClause = false,
            )
        }
    }

    @Test
    fun `a receiverParam whose name collides with an own param is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = NES("bad2"),
                returnType = Scala3TypeRef.INT,
                receiverParam = Scala3Param(NES("self"), colorRef),
                params = [Scala3Param(NES("self"), Scala3TypeRef.INT)],
            )
        }
        assertTrue("bad2" in exception.message!!)
        assertTrue("self" in exception.message!!)
    }

    // --- Scala3DefDef.contextParams ---

    @Test
    fun `a Scala3DefDef with a contextParams entry has a parenthesized param clause`() {
        val defDef = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.STRING,
            contextParams = [Scala3Param(NES("logger"), colorRef)],
        )
        assertTrue(defDef.hasParamClause)
    }

    @Test
    fun `contextParams with hasParamClause false is rejected -- a contextual function is always fully parenthesized`() {
        assertThrows(IllegalArgumentException::class.java) {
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
        val exception = assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = NES("bad4"),
                returnType = Scala3TypeRef.STRING,
                contextParams = [Scala3Param(NES("logger"), colorRef)],
                params = [Scala3Param(NES("logger"), Scala3TypeRef.STRING)],
            )
        }
        assertTrue("bad4" in exception.message!!)
        assertTrue("logger" in exception.message!!)
    }

    @Test
    fun `a contextParams entry whose name collides with the receiverParam is rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = NES("bad5"),
                returnType = Scala3TypeRef.STRING,
                receiverParam = Scala3Param(NES("logger"), colorRef),
                contextParams = [Scala3Param(NES("logger"), colorRef)],
            )
        }
        assertTrue("bad5" in exception.message!!)
        assertTrue(exception.message!!.contains("logger"))
    }

    @Test
    fun `two contextParams entries sharing the same name are rejected`() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = NES("bad6"),
                returnType = Scala3TypeRef.STRING,
                contextParams = [
                    Scala3Param(
                        NES("logger"),
                        colorRef,
                    ), Scala3Param(NES("logger"), colorRef),
                ],
            )
        }
        assertTrue("bad6" in exception.message!!)
        assertTrue(exception.message!!.contains("logger"))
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
        assertEquals(1, obj.nestedClasses.size)
        assertEquals(NES("Left"), obj.nestedClasses.single().simpleName)
    }

    @Test
    fun `a nestedClasses entry with a dotted simpleName is rejected`() {
        val ownerRef = Scala3TypeRef(pkg, NES("Either"))
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(nestedClasses = [nestedClassDef("Either.Left", ownerRef)])
        }
    }

    @Test
    fun `duplicate nestedClasses names are rejected`() {
        val ownerRef = Scala3TypeRef(pkg, NES("Either"))
        assertThrows(IllegalArgumentException::class.java) {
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
        assertEquals(1, obj.nestedObjects.size)
        assertTrue(obj.nestedClasses.isEmpty())
    }

    @Test
    fun `a nestedObjects entry with no matching nestedClasses entry that DOES carry an apply method is still rejected as an orphaned companion`() {
        // The discriminator is [Scala3ObjectDef.methods] carrying a synthesised `apply` -- a nested
        // case-class companion ALWAYS carries one (CaseClassSynthesis.companionMembers), so an unpaired
        // entry with `apply` is a real bug: an orphaned companion, not a standalone singleton.
        val applyMethod =
            Scala3DefDef(name = NES("apply"), returnType = Scala3TypeRef(pkg, NES("Left")))
        assertThrows(IllegalArgumentException::class.java) {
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
        assertEquals(1, obj.nestedObjects.size)
    }

    @Test
    fun `a nestedObjects entry with a dotted simpleName is rejected even when standalone`() {
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(nestedObjects = [objectDef("Body2.Mem")])
        }
    }

    @Test
    fun `duplicate nestedObjects names are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(nestedObjects = [objectDef("Mem"), objectDef("Mem")])
        }
    }

    @Test
    fun `a nestedClasses entry with no owner is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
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
        assertEquals(1, obj.nestedObjects.size)
    }

    @Test
    fun `an owner-qualified Scala3ClassDef with no packageName is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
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
        assertNull(cls.owner)
    }

    // --- Scala3DefDef.isAbstract / Scala3ValDef.isAbstract ---

    @Test
    fun `Scala3DefDef without isAbstract defaults to false, preserving every existing construction site`() {
        val defDef = Scala3DefDef(name = NES("f"), returnType = Scala3TypeRef.OBJECT)
        assertFalse(defDef.isAbstract)
    }

    @Test
    fun `Scala3DefDef copy with isAbstract true reports isAbstract true and is not equal to the original`() {
        val defDef = Scala3DefDef(name = NES("f"), returnType = Scala3TypeRef.OBJECT)
        val abstractCopy = defDef.copy(isAbstract = true)
        assertTrue(abstractCopy.isAbstract)
        assertFalse(defDef == abstractCopy)
    }

    @Test
    fun `Scala3ValDef without isAbstract defaults to false, preserving every existing construction site`() {
        val valDef = Scala3ValDef(NES("x"), Scala3TypeRef.INT)
        assertFalse(valDef.isAbstract)
    }

    @Test
    fun `Scala3ValDef copy with isAbstract true reports isAbstract true and is not equal to the original`() {
        val valDef = Scala3ValDef(NES("x"), Scala3TypeRef.INT)
        val abstractCopy = valDef.copy(isAbstract = true)
        assertTrue(abstractCopy.isAbstract)
        assertFalse(valDef == abstractCopy)
    }

    // --- Scala3TypeRef invariants and shapes ---

    @Test
    fun `a package-less top-level ref is rejected`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            Scala3TypeRef(null, NES("Foo"))
        }
        assertEquals(
            "a named top-level type needs a package, and a type-parameter ref or an owner-qualified type must " +
                "have none; got packageName='null', isTypeParamRef=false, owner=null",
            e.message,
        )
    }

    @Test
    fun `a type-param ref carrying a package is rejected`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            Scala3TypeRef(NES("p.q"), NES("T"), isTypeParamRef = true)
        }
        assertEquals(
            "a named top-level type needs a package, and a type-parameter ref or an owner-qualified type must " +
                "have none; got packageName='p.q', isTypeParamRef=true, owner=null",
            e.message,
        )
    }

    @Test
    fun `an owner-qualified ref carrying a package is rejected`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            Scala3TypeRef(NES("p.q"), NES("Inner"), owner = colorRef)
        }
        assertEquals(
            "a named top-level type needs a package, and a type-parameter ref or an owner-qualified type must " +
                "have none; got packageName='p.q', isTypeParamRef=false, owner=kettle.sample.Color",
            e.message,
        )
    }

    @Test
    fun `an alias that is also a type-param ref is rejected`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            Scala3TypeRef(null, NES("T"), isTypeParamRef = true, aliasExpansion = Scala3TypeRef.STRING)
        }
        assertEquals("an alias reference cannot be a type-parameter ref or owner-qualified; got T", e.message)
    }

    @Test
    fun `an alias that is also owner-qualified is rejected`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            Scala3TypeRef(null, NES("A"), owner = colorRef, aliasExpansion = Scala3TypeRef.STRING)
        }
        assertEquals("an alias reference cannot be a type-parameter ref or owner-qualified; got A", e.message)
    }

    @Test
    fun `an aliasModule without an aliasExpansion is rejected`() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            Scala3TypeRef(NES("p.q"), NES("A"), aliasModule = "A\$package")
        }
        assertEquals("aliasModule requires a non-null aliasExpansion; got A", e.message)
    }

    @Test
    fun `top-level applied ref shape`() {
        val ref = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])
        assertEquals("java.util.List[java.lang.String]", ref.toString())
        assertEquals(NES("java.util.List"), ref.dottedName)
        assertFalse(ref.isNested)
        assertTrue(ref.isApplied)
        assertFalse(ref.isScalaArray)
        assertNull(ref.owner)
        assertNull(ref.aliasExpansion)
        assertNull(ref.aliasModule)
        assertEquals(NES("java.util"), ref.packageName)
        assertFalse(ref.isTypeParamRef)
    }

    @Test
    fun `type-param ref shape`() {
        val ref = Scala3TypeRef.typeParam(NES("T"))
        assertEquals("T", ref.toString())
        assertEquals(NES("T"), ref.dottedName)
        assertFalse(ref.isNested)
        assertFalse(ref.isApplied)
        assertFalse(ref.isScalaArray)
        assertNull(ref.owner)
        assertNull(ref.aliasExpansion)
        assertNull(ref.aliasModule)
        assertNull(ref.packageName)
        assertTrue(ref.isTypeParamRef)
    }

    @Test
    fun `two-level nested ref shape`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))
        val mid = Scala3TypeRef(null, NES("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, NES("Leaf"), owner = mid)
        assertEquals("a.b.Root.Mid.Leaf", leaf.toString())
        assertEquals(NES("a.b.Root.Mid.Leaf"), leaf.dottedName)
        assertTrue(leaf.isNested)
        assertFalse(leaf.isApplied)
        assertFalse(leaf.isScalaArray)
        assertEquals(mid, leaf.owner)
        assertNull(leaf.aliasExpansion)
        assertNull(leaf.aliasModule)
        assertNull(leaf.packageName)
        assertFalse(leaf.isTypeParamRef)
    }

    @Test
    fun `alias ref shape with a module`() {
        val ref = Scala3TypeRef(
            NES("p.q"),
            NES("Str"),
            aliasExpansion = Scala3TypeRef.STRING,
            aliasModule = "Str\$package",
        )
        assertEquals("p.q.Str", ref.toString())
        assertEquals(NES("p.q.Str"), ref.dottedName)
        assertFalse(ref.isNested)
        assertFalse(ref.isApplied)
        assertFalse(ref.isScalaArray)
        assertNull(ref.owner)
        assertEquals(Scala3TypeRef.STRING, ref.aliasExpansion)
        assertEquals("Str\$package", ref.aliasModule)
        assertEquals(NES("p.q"), ref.packageName)
        assertFalse(ref.isTypeParamRef)
    }

    @Test
    fun `alias ref shape across packages has no module`() {
        val ref = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        assertEquals("p.q.Str", ref.toString())
        assertEquals(NES("p.q.Str"), ref.dottedName)
        assertFalse(ref.isNested)
        assertFalse(ref.isApplied)
        assertFalse(ref.isScalaArray)
        assertNull(ref.owner)
        assertEquals(Scala3TypeRef.STRING, ref.aliasExpansion)
        assertNull(ref.aliasModule)
        assertEquals(NES("p.q"), ref.packageName)
        assertFalse(ref.isTypeParamRef)
    }

    @Test
    fun `isScalaArray is true only for scala Array itself`() {
        assertTrue(Scala3TypeRef.array(Scala3TypeRef.INT).isScalaArray)
        assertFalse(Scala3TypeRef(NES("com.example"), NES("Array")).isScalaArray)
    }

    @Test
    fun `equal values of each ref shape compare equal with equal hashCode`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))

        val topLevelA = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])
        val topLevelB = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])
        assertEquals(topLevelA, topLevelB)
        assertEquals(topLevelA.hashCode(), topLevelB.hashCode())

        val typeParamA = Scala3TypeRef.typeParam(NES("T"))
        val typeParamB = Scala3TypeRef.typeParam(NES("T"))
        assertEquals(typeParamA, typeParamB)
        assertEquals(typeParamA.hashCode(), typeParamB.hashCode())

        val nestedA = Scala3TypeRef(null, NES("Mid"), owner = root)
        val nestedB = Scala3TypeRef(null, NES("Mid"), owner = Scala3TypeRef(NES("a.b"), NES("Root")))
        assertEquals(nestedA, nestedB)
        assertEquals(nestedA.hashCode(), nestedB.hashCode())

        val aliasA = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        val aliasB = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        assertEquals(aliasA, aliasB)
        assertEquals(aliasA.hashCode(), aliasB.hashCode())

        val topLevel = Scala3TypeRef(NES("p.q"), NES("A"))
        val alias = Scala3TypeRef(NES("p.q"), NES("A"), aliasExpansion = Scala3TypeRef.STRING)
        assertFalse(topLevel == alias)
    }

    // --- Scala3TypeRef sealed hierarchy: the flat factory dispatches to the matching variant ---

    @Test
    fun `the flat factory returns TopLevel for a package-rooted ref`() {
        val ref = Scala3TypeRef(NES("p.q"), NES("A"))
        assertTrue(ref is Scala3TypeRef.TopLevel)
        assertEquals(Scala3TypeRef.TopLevel(NES("p.q"), NES("A")), ref)
    }

    @Test
    fun `the flat factory returns TypeParam for a type-parameter ref`() {
        val ref = Scala3TypeRef(packageName = null, simpleName = NES("T"), isTypeParamRef = true)
        assertTrue(ref is Scala3TypeRef.TypeParam)
        assertEquals(Scala3TypeRef.typeParam(NES("T")), Scala3TypeRef.TypeParam(NES("T")))
    }

    @Test
    fun `the flat factory returns Nested carrying the given owner`() {
        val owner = Scala3TypeRef(NES("a.b"), NES("Root"))
        val ref = Scala3TypeRef(packageName = null, simpleName = NES("Mid"), owner = owner)
        assertSame(owner, (ref as Scala3TypeRef.Nested).owner)
        assertTrue(Scala3TypeRef.MIRROR_PRODUCT is Scala3TypeRef.Nested)
    }

    @Test
    fun `the flat factory returns Alias carrying expansion and module`() {
        val ref = Scala3TypeRef(
            NES("p.q"),
            NES("Str"),
            aliasExpansion = Scala3TypeRef.STRING,
            aliasModule = "Str\$package",
        )
        assertTrue(ref is Scala3TypeRef.Alias)
        assertEquals(Scala3TypeRef.STRING, (ref as Scala3TypeRef.Alias).aliasExpansion)
        assertEquals("Str\$package", ref.aliasModule)
    }

    @Test
    fun `withTypeArguments keeps the variant and replaces the arguments`() {
        val topLevel = Scala3TypeRef(NES("java.util"), NES("List")).withTypeArguments([Scala3TypeRef.STRING])
        assertTrue(topLevel is Scala3TypeRef.TopLevel)
        assertEquals([Scala3TypeRef.STRING], topLevel.typeArguments)

        val typeParam = Scala3TypeRef.typeParam(NES("T")).withTypeArguments([Scala3TypeRef.ANY])
        assertTrue(typeParam is Scala3TypeRef.TypeParam)
        assertEquals([Scala3TypeRef.ANY], typeParam.typeArguments)

        val owner = Scala3TypeRef(NES("a.b"), NES("Root"))
        val nested = Scala3TypeRef(packageName = null, simpleName = NES("Mid"), owner = owner)
            .withTypeArguments([Scala3TypeRef.INT])
        assertTrue(nested is Scala3TypeRef.Nested)
        assertEquals([Scala3TypeRef.INT], nested.typeArguments)

        val alias = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
            .withTypeArguments([Scala3TypeRef.BOOLEAN])
        assertTrue(alias is Scala3TypeRef.Alias)
        assertEquals([Scala3TypeRef.BOOLEAN], alias.typeArguments)
    }

    @Test
    fun `every variant prints dottedName and its type arguments`() {
        val ref = Scala3TypeRef.TopLevel(NES("java.util"), NES("List"), [Scala3TypeRef.STRING])
        assertEquals("java.util.List[java.lang.String]", ref.toString())
    }
}
