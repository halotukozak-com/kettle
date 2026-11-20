package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * A reference to a Kotlin `object` is recognised from the Kotlin metadata of the referenced class, including
 * when that class lives in ANOTHER jar than the one being read. The user jar mentions the objects of the
 * library jar as receiver, parameter, return and member types; reading it with the library on the classpath
 * must flag them, reading it without the library must leave the references unflagged and still succeed.
 */
class MetadataObjectTypeReferenceTest {
    private fun fixtureJar(property: String): Path = Path.of(
        withClue("system property $property is not set -- see kettle-metadata-frontend/build.gradle.kts") {
            System.getProperty(property).shouldNotBeNull()
        },
    )

    private val libJar = fixtureJar("kettle.objectTypeLibFixture.jar")
    private val userJar = fixtureJar("kettle.objectTypeUserFixture.jar")

    private fun userFile(classpath: List<Path>): KFileDecl = MetadataModuleExtractor
        .extractFrom(userJar, classpath)
        .module.files
        .single { it.topLevelFunctions.isNotEmpty() }

    private fun KFileDecl.holder(): KClassDecl = classes.single { it.simpleName == NES("Holder") }

    private fun KFileDecl.parameterTypes(): List<KTypeRef> =
        topLevelFunctions.single { it.name == NES("use") }.valueParameters.map { it.type }

    @Test
    fun `an object defined in another jar is flagged at every position when that jar is on the classpath`() {
        val file = userFile([libJar, kotlinStdlibJar])

        val [registry, inner, companion, plain] = file.parameterTypes()
        registry.isObject.shouldBeTrue()
        inner.isObject.shouldBeTrue()
        companion.isObject.shouldBeFalse()
        plain.isObject.shouldBeFalse()

        file.topLevelFunctions
            .single { it.name == NES("describe") }
            .extensionReceiver
            .shouldNotBeNull()
            .type
            .isObject
            .shouldBeTrue()

        val holder = file.holder()
        holder.functions
            .single { it.name == NES("take") }
            .valueParameters
            .single()
            .type.isObject
            .shouldBeTrue()
        holder.functions
            .single { it.name == NES("takeInner") }
            .valueParameters
            .single()
            .type.isObject
            .shouldBeTrue()
        holder.functions
            .single { it.name == NES("give") }
            .returnType.isObject
            .shouldBeTrue()
    }

    @Test
    fun `without the defining jar on the classpath the references stay unflagged and extraction still succeeds`() {
        val file = userFile([kotlinStdlibJar])

        file.parameterTypes().forEach { it.isObject.shouldBeFalse() }
        file
            .holder()
            .functions
            .single { it.name == NES("give") }
            .returnType.isObject
            .shouldBeFalse()
    }
}
