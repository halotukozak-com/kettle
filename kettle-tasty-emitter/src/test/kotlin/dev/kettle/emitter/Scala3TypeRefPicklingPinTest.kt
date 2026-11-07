package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.security.MessageDigest

/**
 * Byte-level golden pins over every [Scala3TypeRef] dispatch path in `Scala3TreePickler`: the plain
 * top-level, owner-qualified-nested, alias (with and without a module), applied, type-param (class-level
 * and method-level), and self-referencing-bound branches. Each pin hashes both the AST bytes and the
 * name table, so a change to name-intern ORDER turns a pin red even when the AST bytes alone would not.
 */
class Scala3TypeRefPicklingPinTest {
    private val PKG = NES("kettle.pin")

    private fun pin(unit: Scala3SourceUnit): String {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        return sha256(asts) + "/" + sha256(names.toByteArray())
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `top-level ref pins the package-rooted typeRef branch`() {
        val unit = Scala3SourceUnit(
            PKG,
            NES("TopLevel"),
            objectDef = Scala3ObjectDef(
                PKG,
                NES("TopLevel"),
                methods = [Scala3DefDef(NES("get"), Scala3TypeRef.STRING)],
            ),
        )
        assertEquals(
            "38aedff2a15c623a7017cd302d1569f66c6b32feea5b6ec9e3d5a8a44c57e808/" +
                "3a52e549d3b1972756180a745ac67960f00dfb9d8066d979027b7ec51fde2a00",
            pin(unit),
        )
    }

    @Test
    fun `two-level nested ref pins the owner-chain ownerModuleTypeRef recursion`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))
        val mid = Scala3TypeRef(null, NES("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, NES("Leaf"), owner = mid)
        val unit = Scala3SourceUnit(
            PKG,
            NES("Nested"),
            objectDef = Scala3ObjectDef(
                PKG,
                NES("Nested"),
                methods = [Scala3DefDef(NES("get"), leaf)],
            ),
        )
        assertEquals(
            "154475bb5e630a0e4adac4e5edd70bda1ac4675b4fce7a5e41a7dc8598f1ce5a/" +
                "873b7b6d812df2bdd07ec6acd327bff80a77ac3e6179a3c3853c28fb8e05a5fc",
            pin(unit),
        )
    }

    @Test
    fun `same-package alias ref pins the TERMREF-module alias branch`() {
        val alias = Scala3TypeRef(
            NES("p.q"),
            NES("Str"),
            aliasExpansion = Scala3TypeRef.STRING,
            aliasModule = "Str\$package",
        )
        val unit = Scala3SourceUnit(
            PKG,
            NES("AliasModule"),
            objectDef = Scala3ObjectDef(
                PKG,
                NES("AliasModule"),
                methods = [Scala3DefDef(NES("get"), alias)],
            ),
        )
        assertEquals(
            "d7c3d32113f45708f2340d661626f07121df199916e6e5786c214711b79b401d/" +
                "2864d9447c8cb8d86a872a27dc061ab5c83cce957a9e63a3a9742812c6ebb7f1",
            pin(unit),
        )
    }

    @Test
    fun `cross-package alias ref pins the bare TERMREFpkg alias branch`() {
        val alias = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        val unit = Scala3SourceUnit(
            PKG,
            NES("AliasCross"),
            objectDef = Scala3ObjectDef(
                PKG,
                NES("AliasCross"),
                methods = [Scala3DefDef(NES("get"), alias)],
            ),
        )
        assertEquals(
            "a4096499ff55f7be1c0ddd28f452fcf9e05b3d147bed39b7334cb2177170a17e/" +
                "c4ac728485c3d5724026926d5b3e78a0614d4c762c2c0119f5cd251de1bcb242",
            pin(unit),
        )
    }

    @Test
    fun `a top-level class's own type-param reference pins the package-rooted enclosingRef branch`() {
        val cls = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("TopLevelTypeParam"),
            classParent = Scala3TypeRef.OBJECT,
            typeParams = [Scala3TypeParam(NES("A"))],
            methods = [Scala3DefDef(NES("get"), Scala3TypeRef.typeParam(NES("A")))],
        )
        val unit = Scala3SourceUnit(PKG, NES("TopLevelTypeParam"), classDef = cls)
        assertEquals(
            "49edcbffae2a245c5dc4ce4954f4ae8a5695a7faeb37fa203c4f4b8e2aeca966/" +
                "582b424517c720b98c4d5a79274a54ca88ab120a3c4863271687554b07af6e3e",
            pin(unit),
        )
    }

    @Test
    fun `a nested class's own type-param reference pins the owner-qualified enclosingRef branch`() {
        val outerRef = Scala3TypeRef(PKG, NES("NestedTypeParamOuter"))
        val inner = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Inner"),
            classParent = Scala3TypeRef.OBJECT,
            typeParams = [Scala3TypeParam(NES("A"))],
            methods = [Scala3DefDef(NES("get"), Scala3TypeRef.typeParam(NES("A")))],
            owner = outerRef,
        )
        val outer = Scala3ObjectDef(
            packageName = PKG,
            simpleName = NES("NestedTypeParamOuter"),
            nestedClasses = [inner],
        )
        val unit = Scala3SourceUnit(PKG, NES("NestedTypeParamOuter"), objectDef = outer)
        assertEquals(
            "1a3a93e189d2163b110bc0faec0022f29aa039ea6e1faf3f5f7f0be9e516585f/" +
                "7547fdec3cb75fb0baff8b63cdb2304aa4b391a8f3ec793afb43c53b5ea06c64",
            pin(unit),
        )
    }

    @Test
    fun `applied refs pin the appliedType branch, both raw-head and array shapes`() {
        val unit = Scala3SourceUnit(
            PKG,
            NES("Applied"),
            objectDef = Scala3ObjectDef(
                PKG,
                NES("Applied"),
                methods = [
                    Scala3DefDef(
                        NES("get"),
                        returnType = Scala3TypeRef(
                            NES("java.util"),
                            NES("List"),
                            typeArguments = [Scala3TypeRef.STRING],
                        ),
                        params = [Scala3Param(NES("arr"), Scala3TypeRef.array(Scala3TypeRef.INT))],
                    ),
                ],
            ),
        )
        assertEquals(
            "1a0210a3bcf80f7ccc632e7ddff7e530e618b230afd619bf70864a6643171bd3/" +
                "1e15a3b8d112a58a55c40ea3f64bf148b2807597f6e7682d882edcb65fe5b9f0",
            pin(unit),
        )
    }

    @Test
    fun `a method's own type-param used applied and as return type pins selfAwareApplied-selfReference`() {
        val unit = Scala3SourceUnit(
            PKG,
            NES("MethodTypeParam"),
            objectDef = Scala3ObjectDef(
                PKG,
                NES("MethodTypeParam"),
                methods = [
                    Scala3DefDef(
                        NES("f"),
                        returnType = Scala3TypeRef.typeParam(NES("A")),
                        typeParams = [Scala3TypeParam(NES("A"))],
                        params = [
                            Scala3Param(
                                NES("a"),
                                Scala3TypeRef(
                                    NES("java.util"),
                                    NES("List"),
                                    typeArguments = [Scala3TypeRef.typeParam(NES("A"))],
                                ),
                            ),
                        ],
                    ),
                ],
            ),
        )
        assertEquals(
            "4c2ae3a6ad55f930d8c28b59354beaaf4f187694ecb4029d73806842b9b5fa96/" +
                "56691c75f804d4d0d96c8b1d340e8831ee6bafdaa158ed1fe8a6958164eec965",
            pin(unit),
        )
    }

    @Test
    fun `a top-level CRTP class-level bound pins boundReferencesSelf-classSymbolRef`() {
        val cls = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Builder"),
            classParent = Scala3TypeRef.OBJECT,
            typeParams = [
                Scala3TypeParam(
                    NES("T"),
                    upperBound = Scala3TypeRef(
                        PKG,
                        NES("Builder"),
                        typeArguments = [Scala3TypeRef.typeParam(NES("T"))],
                    ),
                ),
            ],
        )
        val unit = Scala3SourceUnit(PKG, NES("Builder"), classDef = cls)
        assertEquals(
            "3193eea31a99ef37f99e1c15ff3e5da6390000144a04ac109c24edab704413f7/" +
                "cbcc73736816a20e27e4dce47839631d32f907ef9bde6ae3c945c7a8f9bfa7df",
            pin(unit),
        )
    }
}
