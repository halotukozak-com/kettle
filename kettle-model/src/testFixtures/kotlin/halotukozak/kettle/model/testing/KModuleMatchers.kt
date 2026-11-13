package halotukozak.kettle.model.testing

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KDeclKind
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

/** The declaration is of [kind]. */
fun haveKind(kind: KDeclKind): Matcher<KClassDecl> = Matcher { decl ->
    MatcherResult(
        decl.kind == kind,
        { "${decl.simpleName} should be $kind but was ${decl.kind}" },
        { "${decl.simpleName} should not be $kind" },
    )
}

/** The declaration extends no class. */
fun haveNoSuperClass(): Matcher<KClassDecl> = Matcher { decl ->
    MatcherResult(
        decl.superClass == null,
        { "${decl.simpleName} should have no superclass but extended ${decl.superClass?.dottedName}" },
        { "${decl.simpleName} should extend a class but has no superclass" },
    )
}

/** Asserts the declaration is of [kind]. */
@IgnorableReturnValue
infix fun KClassDecl.shouldHaveKind(kind: KDeclKind): KClassDecl = apply { this should haveKind(kind) }

/** Asserts the declaration extends no class. */
@IgnorableReturnValue
fun KClassDecl.shouldHaveNoSuperClass(): KClassDecl = apply { this should haveNoSuperClass() }
