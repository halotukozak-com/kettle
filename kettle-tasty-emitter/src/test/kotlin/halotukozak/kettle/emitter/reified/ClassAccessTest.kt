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
}
