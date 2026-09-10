package dev.kettle.model.scala3

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Scala3TreeTest {
    private val pkg = "kettle.emitted"

    private fun classDef(name: String) =
        Scala3ClassDef(
            packageName = pkg,
            simpleName = name,
            classParent = Scala3TypeRef.OBJECT,
        )

    private fun objectDef(name: String) =
        Scala3ObjectDef(
            packageName = pkg,
            simpleName = name,
        )

    // --- Scala3SourceUnit path derivation (Task 2 behavior bullet 1) ---

    @Test
    fun `tastyPath classPath and moduleClassPath for a companion pair`() {
        val unit = Scala3SourceUnit(pkg, "Pair", classDef("Pair"), objectDef("Pair"))
        assertEquals("kettle/emitted/Pair.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Pair.class", unit.classPath)
        assertEquals($$"kettle/emitted/Pair$.class", unit.moduleClassPath)
    }

    @Test
    fun `moduleClassPath is null without an objectDef and non-null with one`() {
        val classOnly = Scala3SourceUnit(pkg, "Solo", classDef("Solo"), null)
        assertNull(classOnly.moduleClassPath)

        val withObject = Scala3SourceUnit(pkg, "Solo2", classDef("Solo2"), objectDef("Solo2"))
        assertNotNull(withObject.moduleClassPath)
    }

    @Test
    fun `unit with neither classDef nor objectDef is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(pkg, "Empty", null, null)
        }
    }

    @Test
    fun `unit whose classDef rootName disagrees is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(pkg, "Foo", classDef("Bar"), null)
        }
    }

    @Test
    fun `unit whose objectDef package disagrees is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(pkg, "Foo", null, objectDef("Foo").copy(packageName = "other.pkg"))
        }
    }

    // --- Scala3TypeParam defaults ---

    @Test
    fun `Scala3TypeParam defaults to Nothing-Any bounds`() {
        val param = Scala3TypeParam("T")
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
                simpleName = "Tr",
                isTrait = true,
                classParent = Scala3TypeRef.OBJECT,
            )
        }
    }

    @Test
    fun `non-trait requires a non-null classParent`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Cls",
                isTrait = false,
                classParent = null,
            )
        }
    }

    @Test
    fun `a valid trait has no classParent`() {
        val trait = Scala3ClassDef(packageName = pkg, simpleName = "Tr", isTrait = true, classParent = null)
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
        assertEquals("java.lang.Object", Scala3TypeRef.OBJECT.dottedName)
    }

    @Test
    fun `dottedName for a type-parameter ref is the bare name`() {
        assertEquals("T", Scala3TypeRef.typeParam("T").dottedName)
    }

    // --- Scala3DefDef parameter clause distinction ---

    @Test
    fun `no parameter clause means hasParamClause is false`() {
        val defDef = Scala3DefDef(name = "name", returnType = Scala3TypeRef.OBJECT, hasParamClause = false)
        assertFalse(defDef.hasParamClause)
        assertTrue(defDef.params.isEmpty())
    }

    @Test
    fun `empty parameter clause means hasParamClause is true with no params`() {
        val defDef = Scala3DefDef(name = "greet", returnType = Scala3TypeRef.OBJECT, hasParamClause = true)
        assertTrue(defDef.hasParamClause)
        assertTrue(defDef.params.isEmpty())
    }

    @Test
    fun `params without hasParamClause is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = "bad",
                returnType = Scala3TypeRef.OBJECT,
                params = listOf(Scala3Param("x", Scala3TypeRef.OBJECT)),
                hasParamClause = false,
            )
        }
    }

    // --- Scala3ObjectDef module names ---

    @Test
    fun `moduleValueName is the base name and moduleClassName has a dollar suffix`() {
        val obj = objectDef("Solo")
        assertEquals("Solo", obj.moduleValueName)
        assertEquals($$"Solo$", obj.moduleClassName)
    }

    // --- File layout table rows (interfaces section), one test per row ---

    @Test
    fun `layout row - class Foo yields Foo tasty and Foo class only`() {
        val unit = Scala3SourceUnit(pkg, "Foo", classDef("Foo"), null)
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Foo.class", unit.classPath)
        assertNull(unit.moduleClassPath)
    }

    @Test
    fun `layout row - object Foo yields Foo tasty plus Foo class and Foo dollar class`() {
        val unit = Scala3SourceUnit(pkg, "Foo", null, objectDef("Foo"))
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals($$"kettle/emitted/Foo$.class", unit.moduleClassPath)
    }

    @Test
    fun `layout row - class Foo plus object Foo share one tasty file`() {
        val unit = Scala3SourceUnit(pkg, "Foo", classDef("Foo"), objectDef("Foo"))
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Foo.class", unit.classPath)
        assertEquals($$"kettle/emitted/Foo$.class", unit.moduleClassPath)
        assertTrue(unit.isCompanionPair)
    }

    @Test
    fun `layout row - top-level defs in Tops-kt yield Tops dollar package tasty`() {
        val facade = Scala3ObjectDef(packageName = pkg, simpleName = $$"Tops$package", isSynthetic = true)
        val unit = Scala3SourceUnit(pkg, $$"Tops$package", null, facade)
        assertEquals($$"kettle/emitted/Tops$package.tasty", unit.tastyPath)
        assertEquals($$"kettle/emitted/Tops$package$.class", unit.moduleClassPath)
    }

    // --- Phase 4 (04-02): nested/applied Scala3TypeRef ---

    private val colorRef = Scala3TypeRef("kettle.sample", "Color")

    @Test
    fun `owner-qualified ref has a dotted name through the owner chain and is nested`() {
        val ref =
            Scala3TypeRef(packageName = "", simpleName = "Product", owner = Scala3TypeRef("scala.deriving", "Mirror"))
        assertEquals("scala.deriving.Mirror.Product", ref.dottedName)
        assertTrue(ref.isNested)
    }

    @Test
    fun `applied ref renders type arguments and isApplied is true`() {
        val ref = Scala3TypeRef("scala", "Array", typeArguments = listOf(colorRef))
        assertTrue(ref.isApplied)
        assertEquals("scala.Array[kettle.sample.Color]", ref.toString())
    }

    @Test
    fun `a type-param ref cannot also be owner-qualified`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3TypeRef(packageName = "", simpleName = "T", isTypeParamRef = true, owner = colorRef)
        }
    }

    // --- Phase 4 (04-02): Scala3ClassDef case-class shape ---

    @Test
    fun `a case class with matching ctorParams and caseAccessors constructs and reports its arity`() {
        val cls =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Point",
                classParent = Scala3TypeRef.OBJECT,
                isCase = true,
                ctorParams = listOf(Scala3Param("x", Scala3TypeRef.INT)),
                caseAccessors = listOf(Scala3ValDef("x", Scala3TypeRef.INT)),
            )
        assertEquals(1, cls.arity)
    }

    @Test
    fun `case accessors that do not match ctorParams one-to-one are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Point",
                classParent = Scala3TypeRef.OBJECT,
                isCase = true,
                ctorParams = emptyList(),
                caseAccessors = listOf(Scala3ValDef("x", Scala3TypeRef.INT)),
            )
        }
    }

    @Test
    fun `a trait cannot be a case class`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Tr",
                isTrait = true,
                classParent = null,
                isCase = true,
            )
        }
    }

    // --- Phase 4 (04-02): Scala3ClassDef enum-root shape ---

    @Test
    fun `an enum root carries ENUM SEALED ABSTRACT flags and the scala-reflect-Enum parent`() {
        val root =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Color",
                classParent = Scala3TypeRef.REFLECT_ENUM,
                isEnum = true,
                isSealed = true,
                isAbstract = true,
            )
        assertTrue(root.isEnum)
        assertTrue(root.isSealed)
        assertTrue(root.isAbstract)
        assertEquals(Scala3TypeRef.REFLECT_ENUM, root.classParent)
    }

    // --- Phase 4 (04-02): Scala3ObjectDef enum-case companion ---

    @Test
    fun `an object with distinct contiguous enum case ordinals constructs`() {
        val obj =
            Scala3ObjectDef(
                packageName = pkg,
                simpleName = "Color",
                enumCases = listOf(Scala3EnumCase("Red", 0, colorRef), Scala3EnumCase("Green", 1, colorRef)),
            )
        assertEquals(2, obj.enumCases.size)
    }

    @Test
    fun `duplicate enum case names are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ObjectDef(
                packageName = pkg,
                simpleName = "Color",
                enumCases = listOf(Scala3EnumCase("Red", 0, colorRef), Scala3EnumCase("Red", 1, colorRef)),
            )
        }
    }

    @Test
    fun `non-contiguous enum case ordinals are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ObjectDef(
                packageName = pkg,
                simpleName = "Color",
                enumCases = listOf(Scala3EnumCase("Red", 0, colorRef), Scala3EnumCase("Green", 2, colorRef)),
            )
        }
    }

    // --- Phase 4 (04-02): Scala3Annotation ---

    @Test
    fun `an annotation with a term argument is attachable to an enum root`() {
        val annotation =
            Scala3Annotation(
                type = Scala3TypeRef.CHILD_ANNOTATION,
                termArgumentOwner = colorRef,
                termArgumentName = "Red",
            )
        val root =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Color",
                classParent = Scala3TypeRef.REFLECT_ENUM,
                isEnum = true,
                isSealed = true,
                annotations = listOf(annotation),
            )
        assertEquals(listOf(annotation), root.annotations)
    }

    // --- Phase 5 (05-03): sealed @Child argument shapes ---

    private val circleRef = Scala3TypeRef("kettle.emitted", "Circle")

    @Test
    fun `an annotation with a class-shaped type argument constructs`() {
        val annotation = Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = circleRef)
        assertEquals(circleRef, annotation.typeArgument)
        assertTrue(annotation.hasTypeArgument)
    }

    @Test
    fun `an annotation with a top-level term argument constructs`() {
        val annotation =
            Scala3Annotation(
                Scala3TypeRef.CHILD_ANNOTATION,
                termArgumentPackage = "kettle.emitted",
                termArgumentName = "Loading",
            )
        assertEquals("kettle.emitted", annotation.termArgumentPackage)
        assertEquals("Loading", annotation.termArgumentName)
        assertFalse(annotation.hasTypeArgument)
    }

    @Test
    fun `an annotation with a companion-owned term argument still constructs exactly as it did in Phase 4`() {
        val annotation =
            Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, termArgumentOwner = colorRef, termArgumentName = "RED")
        assertEquals(colorRef, annotation.termArgumentOwner)
        assertEquals("RED", annotation.termArgumentName)
        assertFalse(annotation.hasTypeArgument)
    }

    @Test
    fun `a type argument and a term argument together are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3Annotation(
                Scala3TypeRef.CHILD_ANNOTATION,
                typeArgument = circleRef,
                termArgumentName = "Loading",
                termArgumentPackage = "p",
            )
        }
    }

    @Test
    fun `a term argument with both an owner and a package qualifier is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3Annotation(
                Scala3TypeRef.CHILD_ANNOTATION,
                termArgumentOwner = colorRef,
                termArgumentPackage = "p",
                termArgumentName = "RED",
            )
        }
    }

    @Test
    fun `a package qualifier without a name is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, termArgumentPackage = "p")
        }
    }

    @Test
    fun `a name without any qualifier is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, termArgumentName = "Loading")
        }
    }

    @Test
    fun `a sealed trait root carries a class-shaped child annotation`() {
        val root =
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Shape",
                isTrait = true,
                isSealed = true,
                annotations = listOf(Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = circleRef)),
            )
        assertTrue(root.isSealed)
        assertEquals(1, root.annotations.size)
    }

    // --- Phase 4 (04-02) regression: existing construction is unaffected ---

    @Test
    fun `plain Scala3ClassDef has all-default Phase 4 fields`() {
        val cls = classDef("Plain")
        assertFalse(cls.isCase)
        assertFalse(cls.isEnum)
        assertTrue(cls.ctorParams.isEmpty())
        assertTrue(cls.annotations.isEmpty())
    }

    // --- Phase 6 (06-02): Scala3DefDef.receiverParam ---

    @Test
    fun `a Scala3DefDef with a receiverParam constructs and reports isExtension true`() {
        val defDef =
            Scala3DefDef(
                name = "double",
                returnType = Scala3TypeRef.INT,
                receiverParam = Scala3Param("self", colorRef),
            )
        assertTrue(defDef.isExtension)
        assertTrue(defDef.hasParamClause)
    }

    @Test
    fun `a Scala3DefDef with no receiverParam reports isExtension false`() {
        val defDef = Scala3DefDef(name = "greet", returnType = Scala3TypeRef.OBJECT)
        assertFalse(defDef.isExtension)
    }

    @Test
    fun `a receiverParam with hasParamClause false is rejected -- extension functions are always fully parenthesized`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = "bad",
                returnType = Scala3TypeRef.INT,
                receiverParam = Scala3Param("self", colorRef),
                hasParamClause = false,
            )
        }
    }

    @Test
    fun `a receiverParam whose name collides with an own param is rejected`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                Scala3DefDef(
                    name = "bad2",
                    returnType = Scala3TypeRef.INT,
                    receiverParam = Scala3Param("self", colorRef),
                    params = listOf(Scala3Param("self", Scala3TypeRef.INT)),
                )
            }
        assertTrue(exception.message!!.contains("bad2"))
        assertTrue(exception.message!!.contains("self"))
    }

    // --- Phase 10 (10-03): Scala3DefDef.contextParams ---

    @Test
    fun `a Scala3DefDef with a contextParams entry constructs and reports isContextual true`() {
        val defDef =
            Scala3DefDef(
                name = "greet",
                returnType = Scala3TypeRef.STRING,
                contextParams = listOf(Scala3Param("logger", colorRef)),
            )
        assertTrue(defDef.isContextual)
        assertTrue(defDef.hasParamClause)
    }

    @Test
    fun `a Scala3DefDef with no contextParams reports isContextual false`() {
        val defDef = Scala3DefDef(name = "greet", returnType = Scala3TypeRef.OBJECT)
        assertFalse(defDef.isContextual)
    }

    @Test
    fun `contextParams with hasParamClause false is rejected -- a contextual function is always fully parenthesized`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = "bad3",
                returnType = Scala3TypeRef.STRING,
                contextParams = listOf(Scala3Param("logger", colorRef)),
                hasParamClause = false,
            )
        }
    }

    @Test
    fun `a contextParams entry whose name collides with an own param is rejected`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                Scala3DefDef(
                    name = "bad4",
                    returnType = Scala3TypeRef.STRING,
                    contextParams = listOf(Scala3Param("logger", colorRef)),
                    params = listOf(Scala3Param("logger", Scala3TypeRef.STRING)),
                )
            }
        assertTrue(exception.message!!.contains("bad4"))
        assertTrue(exception.message!!.contains("logger"))
    }

    @Test
    fun `a contextParams entry whose name collides with the receiverParam is rejected`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                Scala3DefDef(
                    name = "bad5",
                    returnType = Scala3TypeRef.STRING,
                    receiverParam = Scala3Param("logger", colorRef),
                    contextParams = listOf(Scala3Param("logger", colorRef)),
                )
            }
        assertTrue(exception.message!!.contains("bad5"))
        assertTrue(exception.message!!.contains("logger"))
    }

    @Test
    fun `two contextParams entries sharing the same name are rejected`() {
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                Scala3DefDef(
                    name = "bad6",
                    returnType = Scala3TypeRef.STRING,
                    contextParams = listOf(Scala3Param("logger", colorRef), Scala3Param("logger", colorRef)),
                )
            }
        assertTrue(exception.message!!.contains("bad6"))
        assertTrue(exception.message!!.contains("logger"))
    }

    // --- Phase 8 (08-07): Scala3ObjectDef.nestedClasses/nestedObjects and Scala3ClassDef.owner ---

    private fun nestedClassDef(
        name: String,
        owner: Scala3TypeRef,
    ) = Scala3ClassDef(
        packageName = pkg,
        simpleName = name,
        classParent = Scala3TypeRef.OBJECT,
        owner = owner,
    )

    @Test
    fun `a Scala3ObjectDef with a valid nestedClasses entry constructs`() {
        val ownerRef = Scala3TypeRef(pkg, "Either")
        val obj = objectDef("Either").copy(nestedClasses = listOf(nestedClassDef("Left", ownerRef)))
        assertEquals(1, obj.nestedClasses.size)
        assertEquals("Left", obj.nestedClasses.single().simpleName)
    }

    @Test
    fun `a nestedClasses entry with a dotted simpleName is rejected`() {
        val ownerRef = Scala3TypeRef(pkg, "Either")
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(nestedClasses = listOf(nestedClassDef("Either.Left", ownerRef)))
        }
    }

    @Test
    fun `duplicate nestedClasses names are rejected`() {
        val ownerRef = Scala3TypeRef(pkg, "Either")
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(
                nestedClasses = listOf(nestedClassDef("Left", ownerRef), nestedClassDef("Left", ownerRef)),
            )
        }
    }

    @Test
    fun `a nestedObjects entry with no matching nestedClasses entry but no apply method is a standalone singleton and constructs`() {
        // Phase 31 / DATAOBJ-01: the pre-31 blanket rejection is narrowed to an explicit partition -- a
        // standalone nested singleton (no nestedClasses sibling, no synthesised `apply`) is now a legal
        // shape: a Kotlin `object`/`data object` that is a sealed-hierarchy child declared in its parent's
        // class body (see 31-NESTED-OBJECT-VERDICT.md).
        val obj = objectDef("Either").copy(nestedObjects = listOf(objectDef("Left")))
        assertEquals(1, obj.nestedObjects.size)
        assertTrue(obj.nestedClasses.isEmpty())
    }

    @Test
    fun `a nestedObjects entry with no matching nestedClasses entry that DOES carry an apply method is still rejected as an orphaned companion`() {
        // The narrowed invariant's discriminator is [Scala3ObjectDef.methods] carrying a synthesised
        // `apply` -- a nested case-class companion ALWAYS carries one (CaseClassSynthesis.companionMembers),
        // so an unpaired entry with `apply` is a real bug (an orphaned companion), not DATAOBJ-01's new
        // standalone-singleton shape.
        val applyMethod = Scala3DefDef(name = "apply", returnType = Scala3TypeRef(pkg, "Left"))
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(nestedObjects = listOf(objectDef("Left").copy(methods = listOf(applyMethod))))
        }
    }

    @Test
    fun `a nestedObjects entry with an operator-alias apply forwarder is a legitimate standalone singleton, not an orphaned companion`() {
        // Measured false-positive (DATAOBJ-01, found deriving real org.http4k:http4k-core:6.58.0.0):
        // BodyMode.Memory/.Stream each declare a real `operator fun invoke(InputStream): Body`, which
        // FIDELITY-02's operator-alias mechanism forwards to a Scala method literally named "apply" --
        // a genuine business method, not CaseClassSynthesis output. The discriminator must key off
        // `operatorAlias == null`, not mere method name, or every such real-world singleton would be
        // wrongly rejected as an "orphaned companion".
        val aliasedApply = Scala3DefDef(name = "apply", returnType = Scala3TypeRef(pkg, "Body"), operatorAlias = "invoke")
        val obj = objectDef("BodyMode").copy(nestedObjects = listOf(objectDef("Memory").copy(methods = listOf(aliasedApply))))
        assertEquals(1, obj.nestedObjects.size)
    }

    @Test
    fun `a nestedObjects entry with a dotted simpleName is rejected even when standalone`() {
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(nestedObjects = listOf(objectDef("Body2.Mem")))
        }
    }

    @Test
    fun `duplicate nestedObjects names are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(nestedObjects = listOf(objectDef("Mem"), objectDef("Mem")))
        }
    }

    @Test
    fun `a nestedClasses entry with no owner is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            objectDef("Either").copy(
                nestedClasses = listOf(classDef("Left")),
            )
        }
    }

    @Test
    fun `a nestedClasses entry with a matching nestedObjects companion constructs`() {
        val ownerRef = Scala3TypeRef(pkg, "Either")
        val obj =
            objectDef("Either").copy(
                nestedClasses = listOf(nestedClassDef("Left", ownerRef)),
                nestedObjects = listOf(objectDef("Left")),
            )
        assertEquals(1, obj.nestedObjects.size)
    }

    @Test
    fun `Scala3ClassDef owner requires a non-empty packageName`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ClassDef(
                packageName = "",
                simpleName = "Left",
                classParent = Scala3TypeRef.OBJECT,
                owner = Scala3TypeRef(pkg, "Either"),
            )
        }
    }

    @Test
    fun `Scala3ClassDef with no owner defaults to null (top-level, unaffected)`() {
        val cls = classDef("Plain2")
        assertNull(cls.owner)
    }

    // --- ABSTRACT-01 (Phase 32, 32-04): Scala3DefDef.isAbstract / Scala3ValDef.isAbstract ---

    @Test
    fun `Scala3DefDef without isAbstract defaults to false, preserving every existing construction site`() {
        val defDef = Scala3DefDef(name = "f", returnType = Scala3TypeRef.OBJECT)
        assertFalse(defDef.isAbstract)
    }

    @Test
    fun `Scala3DefDef copy with isAbstract true reports isAbstract true and is not equal to the original`() {
        val defDef = Scala3DefDef(name = "f", returnType = Scala3TypeRef.OBJECT)
        val abstractCopy = defDef.copy(isAbstract = true)
        assertTrue(abstractCopy.isAbstract)
        assertFalse(defDef == abstractCopy)
    }

    @Test
    fun `Scala3ValDef without isAbstract defaults to false, preserving every existing construction site`() {
        val valDef = Scala3ValDef("x", Scala3TypeRef.INT)
        assertFalse(valDef.isAbstract)
    }

    @Test
    fun `Scala3ValDef copy with isAbstract true reports isAbstract true and is not equal to the original`() {
        val valDef = Scala3ValDef("x", Scala3TypeRef.INT)
        val abstractCopy = valDef.copy(isAbstract = true)
        assertTrue(abstractCopy.isAbstract)
        assertFalse(valDef == abstractCopy)
    }
}
