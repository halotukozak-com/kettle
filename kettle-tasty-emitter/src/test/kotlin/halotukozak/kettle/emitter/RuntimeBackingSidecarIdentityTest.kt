package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

/** Writing back a parsed sidecar reproduces the original bytes, whatever the internal-name representation. */
class RuntimeBackingSidecarIdentityTest {
    private fun sidecar(
        kind: String,
        root: String,
        module: String?,
        simple: String,
        vararg lines: String
    ): String =
        listOf("kettle-backing 1", "kind $kind", "root $root", "module ${module.orEmpty()}", "simple $simple", *lines)
            .joinToString("\n", postfix = "\n")

    private val corpus: Map<String, String> = mapOf(
        "case" to sidecar(
            "case",
            "kettle/sample/Point",
            "kettle/sample/Point$",
            "Point",
            "accessor x I",
            "accessor y I mutable",
            "copyoverload 0",
        ),
        "enum" to sidecar(
            "enum",
            "kettle/sample/Color",
            "kettle/sample/Color$",
            "Color",
            "entry RED",
            "entry GREEN",
        ),
        "facade with interfaces and forwarders" to sidecar(
            "facade",
            "kettle/sample/Greet",
            "kettle/sample/Greet$",
            "Greet",
            "interface kettle/sample/Named",
            "interface java/io/Serializable",
            "forwarder greet greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/GreetKt static",
            "forwarder scale scale-abc123 (D)D kettle/sample/Money static companion kettle/sample/Money Companion mangled",
            "fieldforwarder limit I kettle/sample/Money limit",
        ),
        "facade without module" to sidecar("facade", "kettle/sample/Solo", null, "Solo"),
        "facade with nested host" to sidecar(
            "facade",
            "kettle/sample/Outer\$Inner",
            "kettle/sample/Outer\$Inner$",
            "Inner",
            "forwarder run run ()V kettle/sample/Outer\$Inner instance",
        ),
        "default forward" to sidecar(
            "default_forward",
            "kettle/sample/Greet",
            "kettle/sample/Greet$",
            "Greet",
            "defaultforward greet (Ljava/lang/String;)Ljava/lang/String; kettle/sample/GreetKt " +
                "(Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String; 1 none Ljava/lang/String;",
        ),
        "operator alias" to sidecar(
            "operator_alias",
            "kettle/sample/Vec",
            "kettle/sample/Vec$",
            "Vec",
            "operatoralias plus (Lkettle/sample/Vec;)Lkettle/sample/Vec; kettle/sample/Vec plus this",
        ),
        "direct box bridge" to sidecar(
            "direct_box_bridge",
            "kettle/sample/Money",
            "kettle/sample/Money$",
            "Money",
            "directboxbridge scale (D)Lkettle/sample/Money; kettle/sample/MoneyKt scale-abc (D)D 1 - none",
        ),
        "direct box bridge with a nullable parameter" to sidecar(
            "direct_box_bridge",
            "kettle/sample/Box",
            "kettle/sample/Box$",
            "Box",
            "directboxbridge show (Lkettle/sample/Box;)Ljava/lang/String; kettle/sample/BoxKt show-abc " +
                "(Ljava/lang/CharSequence;)Ljava/lang/String; 0 0 none nullparams 0",
        ),
        "value class member bridge" to sidecar(
            "value_class_member_bridge",
            "kettle/sample/Id",
            null,
            "Id",
            "valueclassmemberbridge show ()Ljava/lang/String; kettle/sample/Id show-abc value",
        ),
        "ctor default forward" to sidecar(
            "ctor_default_forward",
            "kettle/sample/Point",
            "kettle/sample/Point$",
            "Point",
            "ctordefaultforward (I)V (IILkotlin/jvm/internal/DefaultConstructorMarker;)V 2 I",
        ),
        "interface static forwarders" to sidecar(
            "interface_static_forwarders",
            "kettle/sample/Named",
            null,
            "Named",
        ),
    )

    @Test
    fun `parse then render reproduces every sidecar in the corpus byte for byte`() {
        corpus.forEach { (_, text) ->
            RuntimeBackingSpec.render(RuntimeBackingSpec.parse(text)) shouldEqual text
        }
    }
}
