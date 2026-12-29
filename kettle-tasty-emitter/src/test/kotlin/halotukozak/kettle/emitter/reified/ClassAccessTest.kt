package halotukozak.kettle.emitter.reified

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Test

enum class AccessProbeColor { RED }

class ClassAccessTest {
    private val color = JvmInternalName("halotukozak/kettle/emitter/reified/AccessProbeColor")

    private val access = ClassAccess { name ->
        if (name == color) javaClass.classLoader.getResourceAsStream("$name.class")?.use { it.readBytes() } else null
    }

    @Test
    fun `a public member inherited from a platform superclass outside the classpath is public`() {
        access.isPublicMember(color, NES("ordinal"), Descriptor("()I"), isField = false).shouldBeTrue()
    }

    @Test
    fun `a protected member inherited from a platform superclass is not public`() {
        access.isPublicMember(color, NES("clone"), Descriptor("()Ljava/lang/Object;"), isField = false).shouldBeFalse()
    }

    @Test
    fun `a public class of a JDK module outside java and javax is public`() {
        access.isPublicClass(JvmInternalName("org/w3c/dom/Node")).shouldBeTrue()
    }

    @Test
    fun `a public member of a JDK class outside java and javax is public`() {
        val node = JvmInternalName("org/w3c/dom/Node")
        val descriptor = Descriptor("()Ljava/lang/String;")
        val isPublic = access.isPublicMember(node, NES("getNodeName"), descriptor, isField = false)
        isPublic.shouldBeTrue()
    }

    @Test
    fun `a public class of a package the JDK does not export is not public`() {
        access.isPublicClass(JvmInternalName("jdk/internal/misc/Unsafe")).shouldBeFalse()
    }

    @Test
    fun `a class absent from the input and the runtime image is not public`() {
        access.isPublicClass(JvmInternalName("org/example/Missing")).shouldBeFalse()
    }
}
