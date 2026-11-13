package halotukozak.kettle.model.testing

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.should

private fun KClassDecl.withNested(): Sequence<KClassDecl> = sequence {
    yield(this@withNested)
    for (child in nested) yieldAll(child.withNested())
}

private fun KModule.allClasses(): Sequence<KClassDecl> = files.asSequence().flatMap { file ->
    file.classes.asSequence().flatMap {
        it.withNested()
    }
}

private fun KModule.allFunctions(): Sequence<KFunctionDecl> = files.asSequence().flatMap { file ->
    file.topLevelFunctions.asSequence() + file.classes
        .asSequence()
        .flatMap { it.withNested() }
        .flatMap { it.functions }
}

private fun KModule.findClass(simpleName: String): KClassDecl? = allClasses().firstOrNull {
    it.simpleName.toString() ==
        simpleName
}

private fun KModule.findFunction(name: String): KFunctionDecl? = allFunctions().firstOrNull {
    it.name.toString() == name
}

/** The module declares a class named [simpleName], top-level or nested. */
fun containClassNamed(simpleName: String): Matcher<KModule> = Matcher { module ->
    MatcherResult(
        module.findClass(simpleName) != null,
        { "class $simpleName not found in module (files: ${module.files.map { it.fileName }})" },
        { "module should not declare a class named $simpleName but does" },
    )
}

/** The module declares a function named [name], top-level or as a member of any class. */
fun containFunctionNamed(name: String): Matcher<KModule> = Matcher { module ->
    MatcherResult(
        module.findFunction(name) != null,
        { "function '$name' not found (found: ${module.allFunctions().map { it.name }.toList()})" },
        { "module should not declare a function named '$name' but does" },
    )
}

/** Asserts the module declares a class named [simpleName] (depth-first over files and nested classes) and returns it. */
infix fun KModule.shouldContainClassNamed(simpleName: String): KClassDecl {
    this should containClassNamed(simpleName)
    return findClass(simpleName).shouldNotBeNull()
}

/** Asserts the module declares a function named [name] (top-level functions first, then members) and returns it. */
infix fun KModule.shouldContainFunctionNamed(name: String): KFunctionDecl {
    this should containFunctionNamed(name)
    return findFunction(name).shouldNotBeNull()
}
