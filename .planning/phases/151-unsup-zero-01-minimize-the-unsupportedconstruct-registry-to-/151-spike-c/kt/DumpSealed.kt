import kotlin.metadata.jvm.KotlinClassMetadata
import java.io.File
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode

fun main(args: Array<String>) {
    for (name in args.drop(1)) {
        val bytes = File(args[0], name.replace('.', '/') + ".class").readBytes()
        val cn = ClassNode(); ClassReader(bytes).accept(cn, 0)
        val ann = cn.visibleAnnotations.first { it.desc == "Lkotlin/Metadata;" }
        val vals = ann.values.chunked(2).associate { it[0] as String to it[1] }
        @Suppress("UNCHECKED_CAST")
        val md = Metadata(
            kind = vals["k"] as Int,
            metadataVersion = (vals["mv"] as List<Int>).toIntArray(),
            data1 = (vals["d1"] as List<String>).toTypedArray(),
            data2 = (vals["d2"] as List<String>).toTypedArray(),
            extraInt = (vals["xi"] as? Int) ?: 0,
        )
        val cm = KotlinClassMetadata.readStrict(md) as KotlinClassMetadata.Class
        println("$name metadata.sealedSubclasses=" + cm.kmClass.sealedSubclasses.sorted())
        println("$name PermittedSubclasses=" + (cn.permittedSubclasses ?: emptyList()).map { it.replace('/', '.') }.sorted())
    }
}
