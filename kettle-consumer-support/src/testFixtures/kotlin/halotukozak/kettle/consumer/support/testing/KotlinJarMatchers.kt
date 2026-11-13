package halotukozak.kettle.consumer.support.testing

import halotukozak.kettle.consumer.support.KotlinJarClassifier
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import java.io.File

private const val CLASSIFIER_CALL = "KotlinJarClassifier.isKotlinRuntimeJar"

/** [KotlinJarClassifier.isKotlinRuntimeJar] classifies the jar as a Kotlin runtime jar (a missing file never does). */
fun beKotlinRuntimeJar(): Matcher<File> = Matcher { jar ->
    MatcherResult(
        KotlinJarClassifier.isKotlinRuntimeJar(jar),
        { "jar $jar should be classified as a Kotlin runtime jar but $CLASSIFIER_CALL was false" },
        { "jar $jar should not be classified as a Kotlin runtime jar but $CLASSIFIER_CALL was true" },
    )
}

/** Asserts the jar is classified as a Kotlin runtime jar. */
@IgnorableReturnValue
fun File.shouldBeKotlinRuntimeJar(): File = apply { this should beKotlinRuntimeJar() }

/** Asserts the jar is not classified as a Kotlin runtime jar. */
@IgnorableReturnValue
fun File.shouldNotBeKotlinRuntimeJar(): File = apply { this shouldNot beKotlinRuntimeJar() }
