package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.CompanionClassWriter
import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.Scala3TreePickler
import halotukozak.kettle.emitter.pickle.TastyFileWriter
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.emitter.classfile.KettleClassFileWriter
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.NES
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes.*
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ZzValueClassSpikeTest {
    private val pkg = NES("demo")
    private val id = Scala3TypeRef(pkg, NES("Id"))

    private fun emit(out: Path, traits: List<Scala3TypeRef>, methods: List<Scala3DefDef>) {
        val unit = Scala3ClassAndObjectUnit(
            packageName = pkg,
            rootName = NES("Id"),
            classDef = Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Id"),
                classParent = Scala3TypeRef(NES("scala"), NES("AnyVal")),
                traitParents = traits,
                ctorParams = [Scala3Param(NES("v"), Scala3TypeRef.INT)],
                methods = methods,
            ),
            objectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Id")),
        )
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)
        val bytes = TastyFileWriter.assemble(names, asts)
        Files.createDirectories(out.resolve("demo"))
        Files.write(out.resolve("demo/Id$.class"), moduleClass())
        Files.write(out.resolve(unit.tastyPath), bytes)
        val kotlin = Files.readAllBytes(Path.of(SPIKE, "sc/demo/Id.class"))
        Files.write(out.resolve(unit.classPath), CompanionClassWriter.addTastyAttributes(kotlin, TastyFileWriter.uuidBytes(names, asts)))
    }

    private fun report(label: String, tmp: Path, traits: List<Scala3TypeRef>, methods: List<Scala3DefDef>, body: String) {
        val dep = tmp.resolve("$label-dep")
        emit(dep, traits, methods)
        val source = "package use\nimport demo.Id\nobject Use:\n  def make(n: Int): Id = new Id(n)\n  def run(): String = $body\n"
        val stdlib = Path.of(Class.forName("kotlin.jvm.internal.Intrinsics").protectionDomain.codeSource.location.toURI())
        val outcome = runCatching {
            val compiled = ScalaOracle.compile(mapOf("Use.scala" to source), tmp.resolve("$label-out"), extraClasspath = [dep, stdlib])
            if (!compiled.success) {
                "COMPILE FAILED\n" + compiled.output.take(1500)
            } else {
                "OK " + ScalaOracle.invokeObjectMethod([tmp.resolve("$label-out"), dep, stdlib], "use.Use", "run")
            }
        }.getOrElse { "THREW " + generateSequence(it) { e -> e.cause }.joinToString(" <- ") { e -> e.toString().take(600) + "\n" + e.stackTrace.filter { it.className.startsWith("dotty") }.take(14).joinToString("\n") } }
        println("SPIKE[$label] $outcome")
    }

    @Test
    fun spike(
        @TempDir tmp: Path,
    ) {
        report("plain", tmp, [], [], "make(3).v.toString + \" \" + (make(1) == make(1)) + \" \" + List(make(2)).head.v")
        val comparable = Scala3TypeRef(NES("java.lang"), NES("Comparable"), typeArguments = [id])
        report("trait", tmp, [comparable], [], "{ val c: Comparable[Id] = make(1); (c != null).toString + make(1).v }")
        val method = Scala3DefDef(name = NES("toString"), returnType = Scala3TypeRef.STRING, hasParamClause = true)
        report("method", tmp, [], [method], "make(5).toString()")
        val compare = Scala3DefDef(
            name = NES("compareTo"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("other"), id)],
        )
        report("trait-method", tmp, [comparable], [compare], "{ val ids = new java.util.ArrayList[Id](); ids.add(make(3)); ids.add(make(1)); java.util.Collections.sort(ids); make(1).compareTo(make(2)).toString + \" \" + ids.get(0).compareTo(make(1)) }")
    }

    private fun moduleClass(): ByteArray {
        val w = ClassWriter(ClassWriter.COMPUTE_MAXS)
        w.visit(V17, ACC_PUBLIC or ACC_FINAL or ACC_SUPER, "demo/Id$", null, "java/lang/Object", null)
        w.visitField(ACC_PUBLIC or ACC_STATIC or ACC_FINAL, "MODULE$", "Ldemo/Id$;", null, null)
        w.method(ACC_STATIC, "<clinit>", "()V") {
            visitTypeInsn(NEW, "demo/Id$")
            visitInsn(DUP)
            visitMethodInsn(INVOKESPECIAL, "demo/Id$", "<init>", "()V", false)
            visitFieldInsn(PUTSTATIC, "demo/Id$", "MODULE$", "Ldemo/Id$;")
            visitInsn(RETURN)
        }
        w.method(ACC_PRIVATE, "<init>", "()V") {
            visitVarInsn(ALOAD, 0)
            visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            visitInsn(RETURN)
        }
        w.method(ACC_PUBLIC, $$"toString$extension", "(I)Ljava/lang/String;") {
            visitVarInsn(ILOAD, 1)
            visitMethodInsn(INVOKESTATIC, "demo/Id", "toString-impl", "(I)Ljava/lang/String;", false)
            visitInsn(ARETURN)
        }
        w.method(ACC_PUBLIC, $$"compareTo$extension", "(II)I") {
            visitVarInsn(ILOAD, 1)
            visitVarInsn(ILOAD, 2)
            visitMethodInsn(INVOKESTATIC, "demo/Id", "compareTo-5zXfNuc", "(II)I", false)
            visitInsn(IRETURN)
        }
        w.visitEnd()
        return w.toByteArray()
    }

    private fun ClassWriter.method(access: Int, name: String, descriptor: String, body: MethodVisitor.() -> Unit) {
        val m = visitMethod(access, name, descriptor, null, null)
        m.visitCode()
        m.body()
        m.visitMaxs(0, 0)
        m.visitEnd()
    }

    companion object {
        private const val SPIKE = "/private/tmp/claude-501/s/291736626879/scratchpad/vc-spike"
    }
}
