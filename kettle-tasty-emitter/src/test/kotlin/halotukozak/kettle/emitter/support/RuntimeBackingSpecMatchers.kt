package halotukozak.kettle.emitter.support

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

fun haveNames(
    root: String,
    module: String?,
    simple: String
): Matcher<RuntimeBackingSpec> = Matcher { spec ->
    val actualModule = spec.moduleInternalName?.toString()
    MatcherResult(
        spec.rootInternalName.toString() == root && actualModule == module && spec.simpleName.toString() == simple,
        {
            "spec should have root $root, module $module, simple name $simple " +
                "but had root ${spec.rootInternalName}, module $actualModule, simple name ${spec.simpleName}"
        },
        { "spec should not have root $root, module $module, simple name $simple" },
    )
}

fun haveRootAndModule(root: String, module: String?): Matcher<RuntimeBackingSpec> = Matcher { spec ->
    val actualModule = spec.moduleInternalName?.toString()
    MatcherResult(
        spec.rootInternalName.toString() == root && actualModule == module,
        {
            "spec should have root $root and module $module " +
                "but had root ${spec.rootInternalName} and module $actualModule"
        },
        { "spec should not have root $root and module $module" },
    )
}

/** Asserts the root and module internal names and the simple name; a null [module] means no module class. */
@IgnorableReturnValue
fun <T : RuntimeBackingSpec> T.shouldHaveNames(
    root: String,
    module: String?,
    simple: String
): T = apply { this should haveNames(root, module, simple) }

/** Asserts the root and module internal names; a null [module] means no module class. */
@IgnorableReturnValue
fun <T : RuntimeBackingSpec> T.shouldHaveRootAndModule(root: String, module: String?): T =
    apply { this should haveRootAndModule(root, module) }
