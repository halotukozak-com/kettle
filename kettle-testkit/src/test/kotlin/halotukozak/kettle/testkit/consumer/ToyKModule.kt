package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES

/**
 * A HAND-BUILT [KModule] for exactly the two classes kotlinc compiled
 * into the toy fixture jar (`kettle.sample.Point` / `kettle.sample.Box<T>`).
 *
 * Hand-built because there is no `@Metadata` front-end yet — a later front-end must produce an
 * equivalent `KModule` from the same jar; this file is the target shape.
 *
 * Every member below carries a real `jvmOwnerInternalName` pointing at kotlinc's OWN compiled class
 * (`kettle/sample/Point`, `kettle/sample/Box`) — an empty value makes `RuntimeBackingPass` skip rather
 * than guess, so the toy would otherwise silently show up as a skip instead of proving anything.
 */
object ToyKModule {
    private val POINT_INTERNAL_NAME = JvmInternalName("kettle/sample/Point")
    private val BOX_INTERNAL_NAME = JvmInternalName("kettle/sample/Box")

    /** `class Point(val x: Int, val y: Int) { fun sum(): Int = x + y }`. */
    private val POINT: KClassDecl = KClassDecl(
        packageName = NES("kettle.sample"),
        simpleName = NES("Point"),
        shape = KPlainClass(),
        primaryConstructorParams = [
            KValueParam(NES("x"), KTypeRef.INT),
            KValueParam(NES("y"), KTypeRef.INT),
        ],
        properties = [
            KPropertyDecl(NES("x"), KTypeRef.INT, jvmOwnerInternalName = POINT_INTERNAL_NAME),
            KPropertyDecl(NES("y"), KTypeRef.INT, jvmOwnerInternalName = POINT_INTERNAL_NAME),
        ],
        functions = [
            KFunctionDecl(NES("sum"), returnType = KTypeRef.INT),
        ],
    )

    /** `class Box<T>(val value: T)`. */
    private val BOX: KClassDecl = KClassDecl(
        packageName = NES("kettle.sample"),
        simpleName = NES("Box"),
        shape = KPlainClass(),
        typeParameters = [KTypeParam(NES("T"))],
        primaryConstructorParams = [
            KValueParam(NES("value"), KTypeRef.typeParameter(NES("T"))),
        ],
        properties = [
            KPropertyDecl(
                NES("value"),
                KTypeRef.typeParameter(NES("T")),
                jvmOwnerInternalName = BOX_INTERNAL_NAME,
            ),
        ],
    )

    val TOY_MODULE: KModule = KModule(
        files = [
            KFileDecl(
                packageName = NES("kettle.sample"),
                fileName = NES("Point.kt"),
                classes = [POINT, BOX],
            ),
        ],
    )
}
