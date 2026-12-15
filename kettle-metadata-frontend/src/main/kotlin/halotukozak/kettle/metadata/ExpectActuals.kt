package halotukozak.kettle.metadata

import org.objectweb.asm.Type
import java.nio.file.Path
import kotlin.metadata.ClassName
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmFunction
import kotlin.metadata.KmPackage
import kotlin.metadata.KmType
import kotlin.metadata.isSuspend
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.getterSignature
import kotlin.metadata.jvm.signature

/**
 * The JVM class behind every `expect` class the scanned jar mentions but ships no class file for.
 *
 * The stdlib's `kotlin.concurrent.atomics` classes are `expect` classes whose `actual typealias` lives in source
 * only: no class file, no typealias in any facade's metadata, none in `atomics.kotlin_builtins`. What the jar
 * does record is the real JVM descriptor of every member that mentions them (`incrementAndFetch(Ljava/util/
 * concurrent/atomic/AtomicInteger;)I` next to a Kotlin receiver type `kotlin/concurrent/atomics/AtomicInt`), so
 * pairing the two lists position by position yields the actual. A library whose `actual typealias` is in
 * metadata (kotlinx.coroutines, Arrow) never reaches this, because its use sites are already expanded.
 *
 * A pair is learned only when the Kotlin classifier is a top-level class that is neither a compiler built-in nor
 * resolvable on the classpath and the descriptor position is a class type; a class mapped to two different JVM
 * classes is dropped. Nested names are skipped on purpose: the nested classifiers without a class file
 * (`Double.Companion`, `MutableMap.MutableEntry`) are the compiler's own platform mappings, not `expect` classes.
 * Members whose arity differs between the Kotlin and the JVM signature (suspend, inner constructors, context
 * parameters) teach nothing.
 */
internal fun expectActualsOf(parsed: List<Pair<*, KotlinClassFile>>, index: ClasspathIndex): Map<ClassName, ClassName> {
    val learner = ExpectActualLearner(index)
    for ([_, classFile] in parsed) {
        when (val metadata = classFile.metadata) {
            is KotlinClassMetadata.FileFacade -> learner.learnPackage(metadata.kmPackage)

            is KotlinClassMetadata.MultiFileClassPart -> learner.learnPackage(metadata.kmPackage)

            is KotlinClassMetadata.Class -> {
                for (function in metadata.kmClass.functions) learner.learnFunction(function)
                for (constructor in metadata.kmClass.constructors) {
                    val descriptor = constructor.signature?.descriptor ?: continue
                    learner.learnAll(constructor.valueParameters.map { it.type }, Type.getArgumentTypes(descriptor))
                }
            }

            else -> {}
        }
    }
    return learner.result()
}

private class ExpectActualLearner(private val index: ClasspathIndex) {
    private val learned = mutableMapOf<ClassName, ClassName>()
    private val conflicting = mutableSetOf<ClassName>()

    fun result(): Map<ClassName, ClassName> = learned - conflicting

    fun learnPackage(kmPackage: KmPackage) {
        for (function in kmPackage.functions) learnFunction(function)
        for (property in kmPackage.properties) {
            val descriptor = property.getterSignature?.descriptor ?: continue
            val receiver = listOfNotNull(property.receiverParameterType)
            if (Type.getArgumentTypes(descriptor).size == receiver.size) {
                learnAll(
                    receiver + property.returnType,
                    Type.getArgumentTypes(descriptor) + Type.getReturnType(descriptor),
                )
            }
        }
    }

    fun learnFunction(function: KmFunction) {
        val descriptor = function.signature?.descriptor ?: return
        if (function.isSuspend) return
        val kotlinTypes = listOfNotNull(function.receiverParameterType) + function.valueParameters.map { it.type }
        val jvmTypes = Type.getArgumentTypes(descriptor)
        if (kotlinTypes.size == jvmTypes.size) {
            learnAll(kotlinTypes + function.returnType, jvmTypes + Type.getReturnType(descriptor))
        }
    }

    fun learnAll(kotlinTypes: List<KmType>, jvmTypes: Array<Type>) {
        if (kotlinTypes.size == jvmTypes.size) kotlinTypes.zip(jvmTypes).forEach { (kotlin, jvm) -> learn(kotlin, jvm) }
    }

    private fun learn(kotlinType: KmType, jvmType: Type) {
        val kotlinName = (kotlinType.classifier as? KmClassifier.Class)?.name
        if (kotlinName == null || jvmType.sort != Type.OBJECT) return
        val actual = jvmType.internalName
        val isExpectWithoutClassFile = kotlinName.toAsmInternalName().toString() != actual &&
            '.' !in kotlinName &&
            !kotlinName.isKnownUnbackedBuiltin() &&
            index.resolve(kotlinName.toAsmInternalName()) == null
        if (isExpectWithoutClassFile) {
            val previous = learned.putIfAbsent(kotlinName, actual)
            if (previous != null && previous != actual) conflicting += kotlinName
        }
    }
}

/**
 * Answers "which JVM class backs this `expect` class?" for a front end that has no jar of its own to scan, such as
 * the compiler plugin reading IR. The pairs are learned by [expectActualsOf] from the metadata of the classpath jars
 * that declare the classifier's package, so a jar is parsed only when a type from it needs the answer, and only once.
 */
public class ClasspathExpectActuals(private val roots: List<Path>) {
    private val index by lazy { ClasspathIndex.of(roots) }
    private val learnedPerRoot = mutableMapOf<Path, Map<ClassName, ClassName>>()

    /** The JVM class (dot-separated) behind the `expect` class [fqName] (dot-separated), or null when none is known. */
    public fun actualOf(fqName: String): String? {
        val kotlinName = fqName.replace('.', '/')
        val packagePrefix = kotlinName.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        return index
            .rootsDeclaring(packagePrefix)
            .firstNotNullOfOrNull { root -> learnedFrom(root)[kotlinName] }
            ?.replace('/', '.')
    }

    private fun learnedFrom(root: Path): Map<ClassName, ClassName> = learnedPerRoot.getOrPut(root) {
        val parsed = index.internalNames(root).mapNotNull { name ->
            index.bytesOf(name)?.let { name to MetadataReader.read(it) }
        }
        expectActualsOf(parsed, index)
    }
}
