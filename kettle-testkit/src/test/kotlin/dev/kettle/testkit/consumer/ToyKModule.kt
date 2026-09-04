package dev.kettle.testkit.consumer

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam

/**
 * Phase 19 / CSPIKE-01 (Blocker A): a HAND-BUILT [KModule] for exactly the two classes kotlinc compiled
 * into the toy fixture jar (`kettle.sample.Point` / `kettle.sample.Box<T>`).
 *
 * Hand-built because Phase 19 has no `@Metadata` front-end — Phase 20's front-end must produce an
 * equivalent `KModule` from the same jar; this file is the target shape.
 *
 * Every member below carries a real `jvmOwnerInternalName` pointing at kotlinc's OWN compiled class
 * (`kettle/sample/Point`, `kettle/sample/Box`) — an empty value makes `RuntimeBackingPass` skip rather
 * than guess (08-05), so the toy would otherwise silently show up as a skip instead of proving anything.
 */
object ToyKModule {
    private val INT: KTypeRef = KTypeRef(packageName = "kotlin", simpleName = "Int")

    private const val POINT_INTERNAL_NAME = "kettle/sample/Point"
    private const val BOX_INTERNAL_NAME = "kettle/sample/Box"

    /** `class Point(val x: Int, val y: Int) { fun sum(): Int = x + y }`. */
    private val POINT: KClassDecl =
        KClassDecl(
            packageName = "kettle.sample",
            simpleName = "Point",
            kind = KDeclKind.CLASS,
            primaryConstructorParams =
                listOf(
                    KValueParam("x", INT),
                    KValueParam("y", INT),
                ),
            properties =
                listOf(
                    KPropertyDecl("x", INT, jvmOwnerInternalName = POINT_INTERNAL_NAME),
                    KPropertyDecl("y", INT, jvmOwnerInternalName = POINT_INTERNAL_NAME),
                ),
            functions =
                listOf(
                    KFunctionDecl("sum", returnType = INT),
                ),
        )

    /** `class Box<T>(val value: T)`. */
    private val BOX: KClassDecl =
        KClassDecl(
            packageName = "kettle.sample",
            simpleName = "Box",
            kind = KDeclKind.CLASS,
            typeParameters = listOf(KTypeParam("T")),
            primaryConstructorParams =
                listOf(
                    KValueParam("value", KTypeRef.typeParameter("T")),
                ),
            properties =
                listOf(
                    KPropertyDecl("value", KTypeRef.typeParameter("T"), jvmOwnerInternalName = BOX_INTERNAL_NAME),
                ),
        )

    val TOY_MODULE: KModule =
        KModule(
            files =
                listOf(
                    KFileDecl(
                        packageName = "kettle.sample",
                        fileName = "Point.kt",
                        classes = listOf(POINT, BOX),
                    ),
                ),
        )
}
