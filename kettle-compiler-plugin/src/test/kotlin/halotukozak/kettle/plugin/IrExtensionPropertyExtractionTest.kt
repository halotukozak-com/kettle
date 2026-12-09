package halotukozak.kettle.plugin

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.contextParametersFlagArgs
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

/**
 * An extension property reaches the mapper as the accessor functions it compiles to, in the IR mode too: a
 * getter named after the property and, for a `var`, a setter named `<name>_=`, each carrying the receiver, the
 * property's own type parameters and the real accessor name.
 */
class IrExtensionPropertyExtractionTest {
    private fun extract(source: String, extraArgs: List<String> = []): KFileDecl {
        val result = KettleCompilation.compile("Props.kt" to source, extraArgs = extraArgs)
        result.shouldCompile()
        return result.extractedModules
            .single()
            .files
            .single { it.fileName == NES("Props.kt") }
    }

    //language=kotlin
    private val source = """
        package kettle.sample

        class Box<T>(var raw: T)

        var <T> Box<T>.value: T
            get() = raw
            set(v) { raw = v }

        val String.shout: String get() = uppercase()
        val String?.len: Int get() = this?.length ?: -1
        val <T : CharSequence> T.firstChar: Char get() = this[0]
        val Int.twice: Int get() = this * 2

        @get:JvmName("fetchThrice")
        val Int.thrice: Int get() = this * 3

        class Host {
            val Box<Int>.baz: Int get() = raw
            var String.qux: String
                get() = this
                set(v) {}
        }

        interface Stm {
            val Box<Int>.stmValue: Int
        }
    """.trimIndent()

    @Test
    fun `a generic var extension property extracts a getter and a setter with the receiver and the type parameter`() {
        val file = extract(source)
        val getter = file.topLevelFunctions.single { it.name == NES("value") }
        val setter = file.topLevelFunctions.single { it.name == NES("value_=") }

        getter.jvmMethodName shouldEqual NES("getValue")
        getter.hasParameterClause.shouldBeFalse()
        getter.valueParameters.shouldBeEmpty()
        getter.typeParameters.map { it.name } shouldEqual listOf(NES("T"))
        getter.extensionReceiver
            .shouldNotBeNull()
            .type.dottedName shouldEqual NES("kettle.sample.Box")
        getter.returnType.isTypeParameterRef.shouldBeTrue()

        setter.jvmMethodName shouldEqual NES("setValue")
        setter.typeParameters.map { it.name } shouldEqual listOf(NES("T"))
        setter.extensionReceiver
            .shouldNotBeNull()
            .type.dottedName shouldEqual NES("kettle.sample.Box")
        setter.valueParameters
            .single()
            .type.isTypeParameterRef
            .shouldBeTrue()
        setter.returnType.dottedName shouldEqual NES("kotlin.Unit")
        file.topLevelProperties.map { it.name } shouldNotContain NES("value")
    }

    @Test
    fun `a val extension property extracts a getter only`() {
        val file = extract(source)

        file.topLevelFunctions.single { it.name == NES("shout") }.jvmMethodName shouldEqual NES("getShout")
        file.topLevelFunctions.map { it.name } shouldNotContain NES("shout_=")
    }

    @Test
    fun `a nullable receiver stays nullable`() {
        val file = extract(source)

        file.topLevelFunctions
            .single { it.name == NES("len") }
            .extensionReceiver
            .shouldNotBeNull()
            .type.isNullable
            .shouldBeTrue()
    }

    @Test
    fun `a bounded type parameter keeps its bound`() {
        val file = extract(source)

        val firstChar = file.topLevelFunctions.single { it.name == NES("firstChar") }
        firstChar.typeParameters
            .single()
            .upperBounds
            .map { it.dottedName } shouldEqual listOf(NES("kotlin.CharSequence"))
    }

    @Test
    fun `a primitive receiver is carried as the kotlin primitive`() {
        val file = extract(source)

        file.topLevelFunctions
            .single { it.name == NES("twice") }
            .extensionReceiver
            .shouldNotBeNull()
            .type.dottedName shouldEqual NES("kotlin.Int")
    }

    @Test
    fun `a member extension property of a class is extracted into the class owned by it`() {
        val host = extract(source).classes.single { it.simpleName == NES("Host") }

        host.functions.map { it.name } shouldContain NES("baz")
        host.functions.map { it.name } shouldContain NES("qux")
        host.functions.map { it.name } shouldContain NES("qux_=")
        host.functions.single { it.name == NES("baz") }.jvmOwnerInternalName shouldEqual
            JvmInternalName("kettle/sample/Host")
        host.properties.shouldBeEmpty()
    }

    @Test
    fun `an abstract member extension property of an interface extracts an abstract getter`() {
        val stm = extract(source).classes.single { it.simpleName == NES("Stm") }

        stm.functions
            .single { it.name == NES("stmValue") }
            .isAbstract
            .shouldBeTrue()
    }

    @Test
    fun `an extension property with a renamed JVM getter is extracted under its real accessor name`() {
        val file = extract(source)

        file.topLevelFunctions.single { it.name == NES("thrice") }.jvmMethodName shouldEqual NES("fetchThrice")
        file.topLevelProperties.map { it.name } shouldNotContain NES("thrice")
    }

    @Test
    fun `a contextual extension property is extracted with its context parameter on the getter`() {
        val file = extract(
            """
            package kettle.sample
            class Logger
            context(logger: Logger)
            val Int.described: String get() = "d"
            """.trimIndent(),
            contextParametersFlagArgs(),
        )

        file.topLevelFunctions
            .single { it.name == NES("described") }
            .contextParameters
            .map { it.name } shouldEqual
            [NES("logger")]
        file.topLevelProperties.map { it.name } shouldNotContain NES("described")
    }
}
