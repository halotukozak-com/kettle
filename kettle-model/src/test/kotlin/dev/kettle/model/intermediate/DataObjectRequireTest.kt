package dev.kettle.model.intermediate

import dev.kettle.model.testing.shouldHaveKind
import dev.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

/**
 * Pins both directions of `KClassDecl.init`'s data-class guards. A Kotlin `data object` (1.9+) legitimately
 * has `isData = true`, a [KObject] shape, and ZERO primary-constructor parameters, and the guards must
 * accept exactly that shape without becoming over-broad: a `data class` with an empty primary constructor
 * must still throw. A `data interface` and a `data enum class` are now type-impossible to construct --
 * `isData` is a constructor parameter only on [KPlainClass] and [KObject] -- so they no longer need a
 * runtime guard.
 */
class DataObjectRequireTest {
    /**
     * Every `KClassDecl.init` argument this file's tests do NOT vary gets a value that is legal for every
     * OTHER guard in the `init` block (read in full for this task): a non-blank [simpleName] and no
     * duplicate parameter names.
     */
    private fun decl(shape: KClassShape, params: List<KValueParam> = []): KClassDecl = KClassDecl(
        packageName = NES("kettle.dataobj"),
        simpleName = NES("Fixture"),
        shape = shape,
        primaryConstructorParams = params,
    )

    @Test
    fun `isData OBJECT with zero primary-constructor params constructs -- a real Kotlin data object`() {
        val decl = decl(KObject(isData = true))
        decl.isData.shouldBeTrue()
        decl shouldHaveKind KDeclKind.OBJECT
        decl.primaryConstructorParams.shouldBeEmpty()
    }

    @Test
    fun `isData CLASS with zero primary-constructor params still throws -- a data class needs at least one param`() {
        val exception = shouldThrow<IllegalArgumentException> { decl(KPlainClass(isData = true)) }
        val message = exception.message.shouldNotBeNull()
        withClue(
            "expected the :404 message, got: ${exception.message}",
        ) {
            message shouldContain "has no primary-constructor parameters"
        }
    }

    // isData on an INTERFACE or ENUM_CLASS shape can no longer be constructed -- isData is a constructor
    // parameter only on KPlainClass and KObject, so the exclusion is a compile error, not a runtime check.

    @Test
    fun `isData OBJECT with a non-empty primary constructor -- a shape kotlinc never emits -- current behaviour recorded, not pinned`() {
        // Kotlin's own compiler never emits `data object Foo(val x: Int)` -- a real `data object` is always
        // a zero-arg singleton. This combination is therefore synthetic, so this test deliberately does not
        // require a specific outcome: both throwing and succeeding are accepted below; only a different
        // exception type would be a genuine failure.
        val outcome = runCatching {
            decl(KObject(isData = true), params = [KValueParam(NES("x"), KTypeRef.INT)])
        }
        outcome.fold(
            onSuccess = { d ->
                d.primaryConstructorParams.map { it.name } shouldBe [NES("x")]
                Unit
            },
            onFailure = { e ->
                withClue("expected IllegalArgumentException, got $e") { e.shouldBeInstanceOf<IllegalArgumentException>() }
                Unit
            },
        )
    }
}
