package dev.kettle.testkit.consumer

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.util.Name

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
    private val POINT_INTERNAL_NAME = Name("kettle/sample/Point")
    private val BOX_INTERNAL_NAME = Name("kettle/sample/Box")

    /** `class Point(val x: Int, val y: Int) { fun sum(): Int = x + y }`. */
    private val POINT: KClassDecl = KClassDecl(
        packageName = Name("kettle.sample"),
        simpleName = Name("Point"),
        shape = KPlainClass(),
        primaryConstructorParams = [
            KValueParam(Name("x"), KTypeRef.INT),
            KValueParam(Name("y"), KTypeRef.INT),
        ],
        properties = [
            KPropertyDecl(Name("x"), KTypeRef.INT, jvmOwnerInternalName = POINT_INTERNAL_NAME),
            KPropertyDecl(Name("y"), KTypeRef.INT, jvmOwnerInternalName = POINT_INTERNAL_NAME),
        ],
        functions = [
            KFunctionDecl(Name("sum"), returnType = KTypeRef.INT),
        ],
    )

    /** `class Box<T>(val value: T)`. */
    private val BOX: KClassDecl = KClassDecl(
        packageName = Name("kettle.sample"),
        simpleName = Name("Box"),
        shape = KPlainClass(),
        typeParameters = [KTypeParam(Name("T"))],
        primaryConstructorParams = [
            KValueParam(Name("value"), KTypeRef.typeParameter(Name("T"))),
        ],
        properties = [
            KPropertyDecl(Name("value"), KTypeRef.typeParameter(Name("T")), jvmOwnerInternalName = BOX_INTERNAL_NAME),
        ],
    )

    val TOY_MODULE: KModule = KModule(
        files = [
            KFileDecl(
                packageName = Name("kettle.sample"),
                fileName = Name("Point.kt"),
                classes = [POINT, BOX],
            ),
        ],
    )
}
