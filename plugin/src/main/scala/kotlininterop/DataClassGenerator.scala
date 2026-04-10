package kotlininterop

import org.objectweb.asm.*
import java.io.{File, InputStream}
import java.util.jar.JarFile
import scala.collection.mutable
import scala.jdk.CollectionConverters.*
import scala.meta.*
import scala.util.control.NonFatal
import kotlin.metadata.*
import kotlin.metadata.jvm.*

/** Discovers Kotlin data classes and generates Scala unapply extractors. */
object DataClassGenerator:

  case class DataClassInfo(
    className: String, // JVM name e.g. "com/example/User"
    typeParams: List[String],
    constructorParams: List[(String, KotlinType)], // (name, type)
    sealedParent: Option[SealedParentInfo] = None,
  )

  /** Info about a sealed parent type where some type params are Nothing */
  case class SealedParentInfo(
    parentClassName: String, // e.g. "arrow/core/Either"
    parentTypeParams: List[String], // e.g. ["Nothing", "B"] — maps parent's type params
    parentTpCount: Int, // total type param count on parent
  )

  /** Scan a jar for Kotlin data classes */
  def scanJar(jarPath: String): List[DataClassInfo] =
    val jar = new JarFile(jarPath)
    try
      val results = mutable.ListBuffer.empty[DataClassInfo]
      val entries = jar.entries()
      while entries.hasMoreElements do
        val entry = entries.nextElement()
        if entry.getName.endsWith(".class") && !entry.getName.contains("module-info") then
          try
            val is = jar.getInputStream(entry)
            try results ++= readClass(is)
            finally is.close()
          catch case NonFatal(_) => ()
      results.toList
    finally jar.close()

  private def readClass(is: InputStream): List[DataClassInfo] =
    val reader = new ClassReader(is)
    val collector = DataClassCollector()
    reader.accept(collector, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES)
    collector.result

  /** Filter data classes to only those whose componentN methods are accessible */
  def verifyDataClasses(dataClasses: List[DataClassInfo], statics: Set[BytecodeVerifier.StaticMethod])
    : List[DataClassInfo] =
    // componentN methods are instance methods, not static. Check class file directly.
    // For now: filter out classes with kotlin.time types (inline classes)
    dataClasses.filter { dc =>
      dc.constructorParams.forall { (_, t) =>
        !t.className.startsWith("kotlin/time") && !t.className.startsWith("kotlin/UInt") &&
        !t.className.startsWith("kotlin/ULong")
      }
    }

  /** Generate unapply objects for data classes */
  def generate(dataClasses: List[DataClassInfo]): Map[String, String] =
    val byPackage = dataClasses.groupBy { dc =>
      val i = dc.className.lastIndexOf('/')
      if i >= 0 then dc.className.substring(0, i).replace('/', '.') else ""
    }

    byPackage.map { (pkg, classes) =>
      val fileName = pkg.replace('.', '_') + "_data_extractors.scala"
      val header = "// Auto-generated unapply extractors for Kotlin data classes\n"
      val pkgDecl = if pkg.nonEmpty then s"package $pkg\n\n" else ""

      // Detect conflicting factory names within same package
      val factoryNames = classes.flatMap(_.sealedParent.map { sp =>
        val simpleName = classes.find(_.sealedParent.contains(sp)).get.className.split('/').last
        if simpleName.contains('$') then simpleName.split('$').last else simpleName
      })
      val duplicateNames = factoryNames.groupBy(identity).filter(_._2.size > 1).keySet

      val extractors = classes.map(generateExtractor(_, duplicateNames)).mkString("\n\n")
      (fileName, s"$header$pkgDecl$extractors\n")
    }

  private def generateExtractor(dc: DataClassInfo, conflictingNames: Set[String] = Set.empty): String =
    val simpleName = dc.className.split('/').last
    val fqName = dc.className.replace('/', '.')
    val tpClause = if dc.typeParams.isEmpty then "" else dc.typeParams.mkString("[", ", ", "]")

    val paramTypes = dc.constructorParams.map((_, t) => TypeMapper.toScala(t))

    val resultType = dc.constructorParams.size match
      case 1 => paramTypes.head
      case n => paramTypes.mkString("(", ", ", ")")

    val components = dc.constructorParams.zipWithIndex.map { case ((name, _), i) =>
      s"x.component${i + 1}()"
    }
    val componentExpr = dc.constructorParams.size match
      case 1 => components.head
      case _ => components.mkString("(", ", ", ")")

    // Parse and render via scalameta for proper formatting
    val selfType = if dc.typeParams.isEmpty then fqName else s"$fqName$tpClause"

    val objectName = simpleName.replace('$', '_') + "_extract"

    // Factory: top-level def Right[E, A](...): Either[E, A] for sealed subclasses with Nothing
    val factoryDef = dc.sealedParent
      .map { sp =>
        val parentFqName = sp.parentClassName.replace('/', '.')
        var phantomIdx = 0
        val fullTpNames = sp.parentTypeParams.map { tp =>
          if tp == "Nothing" then
            phantomIdx += 1
            s"_E$phantomIdx"
          else tp
        }
        val factoryTpClause = fullTpNames.mkString("[", ", ", "]")
        val parentType = s"$parentFqName[${fullTpNames.mkString(", ")}]"
        val ctorArgs = dc.constructorParams.map((name, _) => name).mkString(", ")
        val ctorParams = dc.constructorParams.map((name, t) => s"$name: ${TypeMapper.toScala(t)}").mkString(", ")
        val subName = if simpleName.contains('$') then simpleName.split('$').last else simpleName
        val parentSimple = sp.parentClassName.split('/').last
        // Use clean name (Right, Left) when unique; prefix with parent (EitherRight) when conflicting
        val cleanName = if conflictingNames.contains(subName) then s"$parentSimple$subName" else subName
        s"\ndef $cleanName$factoryTpClause($ctorParams): $parentType = new $fqName($ctorArgs).asInstanceOf[$parentType]"
      }
      .getOrElse("")

    val src = s"""object $objectName {
                 |  def unapply$tpClause(x: $selfType): Some[$resultType] = Some($componentExpr)
                 |}""".stripMargin + factoryDef
    src.parse[Stat] match
      case scala.meta.parsers.Parsed.Success(tree) => tree.syntax + factoryDef
      case _ => src

  private class DataClassCollector extends ClassVisitor(Opcodes.ASM9):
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

    def result: List[DataClassInfo] =
      Option(metaValues)
        .map(_.nn)
        .map { mv =>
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
                if Attributes.isData(kmClass) && Attributes.getVisibility(kmClass) == Visibility.PUBLIC then
                  val tpMap = kmClass.getTypeParameters.asScala.map(tp => (tp.getId, tp.getName)).toMap
                  val tpNames = kmClass.getTypeParameters.asScala.toList.map(_.getName)
                  val primaryCtor = kmClass.getConstructors.asScala.headOption

                  // Check supertypes for sealed parent with Nothing type params
                  val sealedParent = kmClass.getSupertypes.asScala.toList
                    .filter(st => st.getClassifier.isInstanceOf[KmClassifier.Class])
                    .flatMap { st =>
                      val parentName = st.getClassifier.asInstanceOf[KmClassifier.Class].getName
                      val parentArgs = st.getArguments.asScala.toList
                      if parentArgs.nonEmpty && parentArgs.exists { arg =>
                          Option(arg.getType).exists { t =>
                            t.getClassifier match
                              case c: KmClassifier.Class => c.getName == "kotlin/Nothing"
                              case _ => false
                          }
                        }
                      then
                        val mappedArgs = parentArgs.map { arg =>
                          Option(arg.getType)
                            .flatMap { t =>
                              t.getClassifier match
                                case c: KmClassifier.Class =>
                                  if c.getName == "kotlin/Nothing" then Some("Nothing")
                                  else None
                                case tp: KmClassifier.TypeParameter =>
                                  tpMap.get(tp.getId)
                                case _ => None
                            }
                            .getOrElse("Any")
                        }
                        Some(SealedParentInfo(parentName, mappedArgs, parentArgs.size))
                      else None
                    }
                    .headOption

                  primaryCtor.toList.map { ctor =>
                    val params = ctor.getValueParameters.asScala.toList.map { vp =>
                      (vp.getName, toKotlinType(vp.getType, tpMap))
                    }
                    DataClassInfo(className, tpNames, params, sealedParent)
                  }
                else Nil
              case _ => Nil
          catch case NonFatal(_) => Nil
        }
        .getOrElse(Nil)

    private def toKotlinType(t: KmType | Null, tpMap: Map[Int, String]): KotlinType =
      if t == null then KotlinType("kotlin/Any")
      else
        val clsName = t.getClassifier match
          case c: KmClassifier.Class => c.getName
          case ta: KmClassifier.TypeAlias => ta.getName
          case tp: KmClassifier.TypeParameter =>
            tpMap.get(tp.getId).map("__TP__" + _).getOrElse("kotlin/Any")

        val args = t.getArguments.asScala.toList.map { proj =>
          KotlinTypeArg(
            argType = Option(proj.getType).map(toKotlinType(_, tpMap)),
            variance = proj.getVariance match
              case null => TypeVariance.Invariant
              case KmVariance.IN => TypeVariance.In
              case KmVariance.OUT => TypeVariance.Out
              case _ => TypeVariance.Invariant,
          )
        }
        KotlinType(clsName, args, isNullable = Attributes.isNullable(t))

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
