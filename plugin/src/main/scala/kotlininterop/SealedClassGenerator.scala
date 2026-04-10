package kotlininterop

import org.objectweb.asm.*
import java.io.InputStream
import java.util.jar.JarFile
import scala.collection.mutable
import scala.jdk.CollectionConverters.*
import scala.util.control.NonFatal
import kotlin.metadata.*
import kotlin.metadata.jvm.*

/** Discovers Kotlin sealed classes and generates Scala 3 Mirror.SumOf instances. */
object SealedClassGenerator:

  case class SealedClassInfo(
    className: String, // JVM name e.g. "arrow/core/Either"
    typeParams: List[String], // e.g. ["A", "B"]
    subclasses: List[SubclassInfo], // ordered subclasses
  )

  case class SubclassInfo(
    className: String, // JVM name e.g. "arrow/core/Either$Left"
    simpleName: String, // e.g. "Left"
    typeParams: List[String], // subclass own type params e.g. ["A"]
    parentTypeArgs: List[String], // how parent type params map, e.g. ["A", "Nothing"]
  )

  def scanJar(jarPath: String): List[SealedClassInfo] =
    val jar = new JarFile(jarPath)
    try
      // First pass: find all sealed classes
      val sealedClasses = mutable.ListBuffer.empty[RawSealedClass]
      val entries = jar.entries()
      while entries.hasMoreElements do
        val entry = entries.nextElement()
        if entry.getName.endsWith(".class") && !entry.getName.contains("module-info") then
          try
            val is = jar.getInputStream(entry)
            try
              val reader = new ClassReader(is)
              val collector = SealedClassCollector()
              reader.accept(collector, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES)
              collector.result.foreach(sealedClasses += _)
            finally is.close()
          catch case NonFatal(_) => ()

      // Build map of sealed class name → info
      val sealedMap = sealedClasses.map(sc => (sc.className, sc)).toMap

      // Second pass: for each sealed class, resolve subclass info
      val subclassDetails = mutable.Map.empty[String, SubclassDetail]
      val entries2 = jar.entries()
      while entries2.hasMoreElements do
        val entry = entries2.nextElement()
        if entry.getName.endsWith(".class") && !entry.getName.contains("module-info") then
          try
            val is = jar.getInputStream(entry)
            try
              val reader = new ClassReader(is)
              val collector = SubclassCollector(sealedMap.keySet)
              reader.accept(collector, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES)
              collector.result.foreach(d => subclassDetails(d.className) = d)
            finally is.close()
          catch case NonFatal(_) => ()

      // Combine — normalize subclass names (metadata uses . for nested, JVM uses $)
      sealedClasses.toList.flatMap { sc =>
        if sc.isEnum then
          // Enum entries — no separate classes, just static fields
          val subs = sc.subclassNames.map { entryName =>
            val simpleName = entryName.split('.').last
            SubclassInfo(sc.className, simpleName, Nil, Nil)
          }
          Some(SealedClassInfo(sc.className, Nil, subs))
        else
          val subs = sc.subclassNames.flatMap { subName =>
            val jvmName = subName.replace('.', '$')
            subclassDetails.get(jvmName).map { d =>
              val simpleName = jvmName.split('/').last.split('$').last
              SubclassInfo(jvmName, simpleName, d.typeParams, d.parentTypeArgs)
            }
          }
          if subs.nonEmpty && sc.typeParams.nonEmpty then Some(SealedClassInfo(sc.className, sc.typeParams, subs))
          else if subs.nonEmpty then Some(SealedClassInfo(sc.className, Nil, subs))
          else None
      }
    finally jar.close()

  /** Generate Mirror.SumOf instances for sealed classes */
  def generate(sealedClasses: List[SealedClassInfo]): Map[String, String] =
    val byPackage = sealedClasses.groupBy { sc =>
      val i = sc.className.lastIndexOf('/')
      if i >= 0 then sc.className.substring(0, i).replace('/', '.') else ""
    }

    byPackage.map { (pkg, classes) =>
      val fileName = pkg.replace('.', '_') + "_mirrors.scala"
      val header = "// Auto-generated Mirror.SumOf instances for Kotlin sealed classes\n"
      val pkgDecl = if pkg.nonEmpty then s"package $pkg\n\n" else ""
      val importDecl = "import scala.deriving.Mirror\n\n"
      val mirrors = classes.flatMap(generateMirror).mkString("\n\n")
      (fileName, s"$header$pkgDecl$importDecl$mirrors\n")
    }

  private def generateMirror(sc: SealedClassInfo): Option[String] =
    val leaf = sc.className.split('/').last
    val shouldSkip =
      sc.subclasses.isEmpty
      // Skip internal/private classes
      || sc.className.contains("internal") || sc.className.contains("Impl")
      // Skip if any subclass is internal/Impl/Abstract or likely an implementation detail
      || sc.subclasses.exists(s =>
        s.className.contains("internal") || s.simpleName.contains("Impl") || s.simpleName.startsWith("Abstract") ||
          s.simpleName.endsWith("List"),
      )
      // Skip single-subclass sealed classes (implementation detail, not user-facing ADT)
      || sc.subclasses.size < 2
      // Skip classes with $ in leaf name (nested non-public)
      || (leaf.contains('$') && !sc.subclasses.forall(_.className.startsWith(sc.className + "$")))
      // Skip if subclass type params don't map cleanly to parent's
      || sc.subclasses.exists(s =>
        s.parentTypeArgs.exists(a => a != "Nothing" && !sc.typeParams.contains(a) && !s.typeParams.contains(a)),
      )
    if shouldSkip then None
    else
      val fqn = sc.className.replace('/', '.').replace('$', '.')
      val simpleName = leaf.split('$').last
      val tpClause = if sc.typeParams.isEmpty then "" else sc.typeParams.mkString("[", ", ", "]")
      val selfType = if sc.typeParams.isEmpty then fqn else s"$fqn$tpClause"

      // Build tuple of subclass types, mapping subclass type params to parent's
      val elemTypes = sc.subclasses
        .map { sub =>
          val subFqn = sub.className.replace('/', '.').replace('$', '.')
          if sub.typeParams.isEmpty then subFqn
          else
            // Build reverse map: subclass TP name → parent TP name
            val subTpToParentTp = sub.parentTypeArgs
              .zip(sc.typeParams)
              .flatMap { (subArg, parentTp) =>
                if subArg == "Nothing" then None
                else Some((subArg, parentTp))
              }
              .toMap
            val mappedArgs = sub.typeParams.map(tp => subTpToParentTp.getOrElse(tp, tp))
            s"$subFqn[${mappedArgs.mkString(", ")}]"
        }
        .mkString("(", ", ", ")")

      val elemLabels = sc.subclasses.map(s => s"\"${s.simpleName}\"").mkString("(", ", ", ")")

      // Check if enum (set during scanning)
      val isEnum = sc.typeParams.isEmpty && sc.subclasses.forall(_.className == sc.className)

      // Generate ordinal match cases
      val ordinalCases =
        if isEnum then
          // Enum: match by ordinal() method which Kotlin enums have
          s"      x.ordinal()"
        else
          sc.subclasses.zipWithIndex
            .map { (sub, i) =>
              val subFqn = sub.className.replace('/', '.').replace('$', '.')
              val wildcard =
                if sub.typeParams.nonEmpty then sub.typeParams.map(_ => "?").mkString("[", ", ", "]") else ""
              s"      case _: $subFqn$wildcard => $i"
            }
            .mkString("\n")

      // Wrap in given with type params — use Mirror.Sum (not SumOf which is a type alias)
      val givenTpClause = if sc.typeParams.isEmpty then "" else sc.typeParams.mkString("[", ", ", "]")
      val givenName = s"_mirror_$simpleName"

      val ordinalBody =
        if isEnum then s"  def ordinal(x: $selfType): Int =\n$ordinalCases"
        else s"  def ordinal(x: $selfType): Int = x match\n$ordinalCases"

      Some(s"""given $givenName$givenTpClause: Mirror.Sum with
  type MirroredType = $selfType
  type MirroredMonoType = $selfType
  type MirroredElemTypes = $elemTypes
  type MirroredElemLabels = $elemLabels
  type MirroredLabel = "$simpleName"
$ordinalBody""")

  // ── Internal data types ────────────────────────────────────

  private case class RawSealedClass(
    className: String,
    typeParams: List[String],
    subclassNames: List[String],
    isEnum: Boolean = false,
  )

  private case class SubclassDetail(
    className: String,
    typeParams: List[String],
    parentTypeArgs: List[String], // how this subclass fills in parent type params
  )

  // ── ASM Visitors ───────────────────────────────────────────

  private class SealedClassCollector extends ClassVisitor(Opcodes.ASM9):
    private var className = ""
    private var metaValues: MetaValues | Null = null

    override def visit(
      version: Int,
      access: Int,
      name: String,
      signature: String,
      superName: String,
      interfaces: Array[String],
    ): Unit =
      className = name

    override def visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor | Null =
      if descriptor == "Lkotlin/Metadata;" then
        val mv = MetaValues()
        metaValues = mv
        mv
      else null

    def result: Option[RawSealedClass] =
      Option(metaValues).map(_.nn).flatMap { mv =>
        try
          val header = KotlinClassHeader(
            if mv.k == 0 then null else Integer.valueOf(mv.k),
            mv.mv,
            mv.d1,
            mv.d2,
            mv.xs,
            mv.pn,
            if mv.xi == 0 then null else Integer.valueOf(mv.xi),
          )
          val metadata = KotlinClassMetadata.readLenient(header)
          metadata match
            case cls: KotlinClassMetadata.Class =>
              val kmClass = cls.getKmClass
              val isPublicEnum = Attributes.getKind(kmClass) == ClassKind.ENUM_CLASS &&
                Attributes.getVisibility(kmClass) == Visibility.PUBLIC
              val isPublicSealed = Attributes.getModality(kmClass) == Modality.SEALED &&
                Attributes.getVisibility(kmClass) == Visibility.PUBLIC
              // Also detect enum classes — entries act like sealed subclasses
              if isPublicEnum then
                val entries = kmClass.getEnumEntries.asScala.toList
                Option.when(entries.size >= 2) {
                  val subs = entries.map(e => s"$className.$e")
                  RawSealedClass(className, Nil, subs, isEnum = true)
                }
              else if isPublicSealed then
                val tpNames = kmClass.getTypeParameters.asScala.toList.map(_.getName)
                val subs = kmClass.getSealedSubclasses.asScala.toList
                Option.when(subs.nonEmpty)(RawSealedClass(className, tpNames, subs))
              else None
            case _ => None
        catch case NonFatal(_) => None
      }

  private class SubclassCollector(sealedParents: Set[String]) extends ClassVisitor(Opcodes.ASM9):
    private var className = ""
    private var metaValues: MetaValues | Null = null

    override def visit(
      version: Int,
      access: Int,
      name: String,
      signature: String,
      superName: String,
      interfaces: Array[String],
    ): Unit =
      className = name

    override def visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor | Null =
      if descriptor == "Lkotlin/Metadata;" then
        val mv = MetaValues()
        metaValues = mv
        mv
      else null

    def result: Option[SubclassDetail] =
      Option(metaValues).map(_.nn).flatMap { mv =>
        try
          val header = KotlinClassHeader(
            if mv.k == 0 then null else Integer.valueOf(mv.k),
            mv.mv,
            mv.d1,
            mv.d2,
            mv.xs,
            mv.pn,
            if mv.xi == 0 then null else Integer.valueOf(mv.xi),
          )
          val metadata = KotlinClassMetadata.readLenient(header)
          metadata match
            case cls: KotlinClassMetadata.Class =>
              val kmClass = cls.getKmClass
              val tpMap = kmClass.getTypeParameters.asScala.map(tp => (tp.getId, tp.getName)).toMap
              val tpNames = kmClass.getTypeParameters.asScala.toList.map(_.getName)

              // Find supertype that is a sealed parent
              val parentSupertype = kmClass.getSupertypes.asScala.toList.find { st =>
                st.getClassifier match
                  case c: KmClassifier.Class => sealedParents.contains(c.getName)
                  case _ => false
              }

              parentSupertype.map { st =>
                val parentArgs = st.getArguments.asScala.toList.map { arg =>
                  Option(arg.getType)
                    .flatMap { t =>
                      t.getClassifier match
                        case c: KmClassifier.Class =>
                          if c.getName == "kotlin/Nothing" then Some("Nothing")
                          else Some(c.getName.split('/').last)
                        case tp: KmClassifier.TypeParameter =>
                          tpMap.get(tp.getId)
                        case _ => None
                    }
                    .getOrElse("Any")
                }
                SubclassDetail(className, tpNames, parentArgs)
              }
            case _ => None
        catch case NonFatal(_) => None
      }

  private class MetaValues extends AnnotationVisitor(Opcodes.ASM9):
    var k = 0; var mv: Array[Int] = Array.emptyIntArray
    var d1: Array[String] = Array.empty; var d2: Array[String] = Array.empty
    var xi = 0; var xs = ""; var pn = ""
    override def visit(name: String, value: Any): Unit = name match
      case "k" => k = value.asInstanceOf[Int]
      case "xi" => xi = value.asInstanceOf[Int]
      case "xs" => xs = value.asInstanceOf[String]
      case "pn" => pn = value.asInstanceOf[String]
      case "mv" => mv = value.asInstanceOf[Array[Int]]
      case _ =>
    override def visitArray(name: String): AnnotationVisitor = name match
      case "d1" => ArrayCollector(arr => d1 = arr)
      case "d2" => ArrayCollector(arr => d2 = arr)
      case _ => new AnnotationVisitor(Opcodes.ASM9) {}

  private class ArrayCollector(cb: Array[String] => Unit) extends AnnotationVisitor(Opcodes.ASM9):
    private val buf = mutable.ArrayBuffer[String]()
    override def visit(name: String, value: Any): Unit = buf += value.asInstanceOf[String]
    override def visitEnd(): Unit = cb(buf.toArray)
