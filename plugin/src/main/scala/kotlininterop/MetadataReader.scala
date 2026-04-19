package kotlininterop

import org.objectweb.asm.*
import java.io.{File, InputStream}
import java.util.jar.JarFile
import scala.collection.mutable
import scala.jdk.CollectionConverters.*
import scala.util.control.NonFatal
import kotlin.metadata.*
import kotlin.metadata.jvm.*

case class ScanResult(
  functions: List[KotlinExtensionFunction],
  properties: List[KotlinExtensionProperty],
  topLevelFunctions: List[KotlinTopLevelFunction] = Nil,
  inlineClasses: List[InlineClassInfo] = Nil,
):
  /** Merge another ScanResult into this one (used for multi-jar pipelines). */
  def merge(other: ScanResult): ScanResult = ScanResult(
    functions ++ other.functions,
    properties ++ other.properties,
    topLevelFunctions ++ other.topLevelFunctions,
    inlineClasses ++ other.inlineClasses,
  )

object ScanResult:
  val empty: ScanResult = ScanResult(Nil, Nil, Nil, Nil)

object MetadataReader:

  def scanJar(jarPath: String): List[KotlinExtensionFunction] =
    scanJarFull(jarPath).functions

  def scanJarFull(jarPath: String): ScanResult =
    val jar = new JarFile(jarPath)
    try
      val fns = mutable.ListBuffer.empty[KotlinExtensionFunction]
      val props = mutable.ListBuffer.empty[KotlinExtensionProperty]
      val topLevel = mutable.ListBuffer.empty[KotlinTopLevelFunction]
      val inlineClasses = mutable.ListBuffer.empty[InlineClassInfo]
      val entries = jar.entries()
      while entries.hasMoreElements do
        val entry = entries.nextElement()
        if entry.getName.endsWith(".class") && !entry.getName.contains("module-info") then
          try
            val is = jar.getInputStream(entry)
            try
              val result = readClass(is)
              fns ++= result.functions
              props ++= result.properties
              topLevel ++= result.topLevelFunctions
              inlineClasses ++= result.inlineClasses
            finally is.close()
          catch case NonFatal(_) => ()
      ScanResult(fns.toList, props.toList, topLevel.toList, inlineClasses.toList)
    finally jar.close()

  def scanClasspath(classpath: Seq[File]): List[KotlinExtensionFunction] =
    classpath
      .filter(f => f.getName.endsWith(".jar") && f.exists())
      .flatMap { jar =>
        try scanJar(jar.getAbsolutePath)
        catch case NonFatal(_) => Nil
      }
      .toList

  private def readClass(is: InputStream): ScanResult =
    val reader = new ClassReader(is)
    val collector = MetadataCollector()
    reader.accept(collector, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES)
    collector.result

  private class MetadataCollector extends ClassVisitor(Opcodes.ASM9):
    private var className: String = ""
    private var metaValues: MetadataValues | Null = null
    // method names that carry @kotlin.Deprecated annotation at the JVM level
    // Key = JVM method name, Value = verbatim @Deprecated.message (or "Deprecated in Kotlin" as fallback)
    private val deprecatedMethods = mutable.Map.empty[String, String]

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
        val mv = MetadataValues()
        metaValues = mv
        mv
      else null

    override def visitMethod(access: Int, name: String, descriptor: String, signature: String, exceptions: Array[String])
      : MethodVisitor | Null =
      new MethodVisitor(Opcodes.ASM9):
        override def visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor | Null =
          if descriptor == "Lkotlin/Deprecated;" then
            new AnnotationVisitor(Opcodes.ASM9):
              private var message: String = "Deprecated in Kotlin"
              // The inner `name` parameter is the annotation field name (e.g. "message")
              // The outer `name` (JVM method name) is captured via closure
              override def visit(name: String, value: Any): Unit =
                if name == "message" && value != null then
                  val msg = value.toString.trim
                  if msg.nonEmpty then message = msg
              override def visitEnd(): Unit =
                deprecatedMethods += (name -> message)
          else null

    def result: ScanResult =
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
            extractAll(metadata)
          catch case NonFatal(_) => ScanResult(Nil, Nil)
        }
        .getOrElse(ScanResult(Nil, Nil))

    private def extractAll(metadata: KotlinClassMetadata): ScanResult =
      metadata match
        case ff: KotlinClassMetadata.FileFacade =>
          extractFromPackage(ff.getKmPackage, className, None)
        case mp: KotlinClassMetadata.MultiFileClassPart =>
          extractFromPackage(mp.getKmPackage, className, Some(mp.getFacadeClassName))
        case cls: KotlinClassMetadata.Class =>
          val kmClass = cls.getKmClass
          if Attributes.isValue(kmClass) && Attributes.getVisibility(kmClass) == Visibility.PUBLIC then
            val tpMap = kmClass.getTypeParameters.asScala.map(tp => (tp.getId, tp.getName)).toMap
            val tpNames = kmClass.getTypeParameters.asScala.toList.map(_.getName)
            val underlyingType = kmClass.getInlineClassUnderlyingType()
            val underlyingPropName = kmClass.getInlineClassUnderlyingPropertyName()
            if underlyingType != null && underlyingPropName != null then
              val inlineInfo = InlineClassInfo(
                className = className,
                underlyingPropertyName = underlyingPropName,
                underlyingType = toKotlinType(underlyingType, tpMap),
                typeParams = tpNames,
              )

              // Protocol methods already provided by the opaque type wrapper — exclude them
              val inlineClassProtocolMethods = Set(
                "toString-impl",
                "hashCode-impl",
                "equals-impl",
                "compareTo-impl",
                "constructor-impl",
                "box-impl",
                "unbox-impl",
                "equals-impl0",
              )

              val memberFns = kmClass.getFunctions.asScala.toList
                .filter(fn => Attributes.getVisibility(fn) == Visibility.PUBLIC)
                .flatMap { fn =>
                  val jvmSig: Option[String] =
                    try Option(JvmExtensionsKt.getSignature(fn)).map(_.nn.getName.nn)
                    catch case NonFatal(_) => None
                  jvmSig.filterNot(inlineClassProtocolMethods.contains).map { jvmName =>
                    KotlinExtensionFunction(
                      name = jvmName,
                      receiverType = KotlinType(
                        className,
                        arguments = tpNames.map: name =>
                          KotlinTypeArg(Some(KotlinType("__TP__" + name))),
                      ),
                      returnType = toKotlinType(fn.getReturnType, tpMap),
                      parameters = fn.getValueParameters.asScala.toList.map { vp =>
                        KotlinParam(vp.getName, toKotlinType(vp.getType, tpMap), Attributes.getDeclaresDefaultValue(vp))
                      },
                      containingClass = className,
                      facadeClass = None,
                      isOperator = Attributes.isOperator(fn),
                      isInfix = Attributes.isInfix(fn),
                      isInline = Attributes.isInline(fn),
                      isDeprecated = deprecatedMethods.contains(jvmName),
                      deprecationMessage = deprecatedMethods.get(jvmName),
                    )
                  }
                }

              // Also extract property getters from value class members.
              // Kotlin value class properties (e.g. Result.isSuccess) are backed by static
              // -impl methods (e.g. isSuccess-impl). The getter signature is the JVM name
              // of the backing static method. No receiver parameter — the receiver is passed
              // as the first argument (same pattern as member functions above).
              val memberProps = kmClass.getProperties.asScala.toList
                .filter(prop => Attributes.getVisibility(prop) == Visibility.PUBLIC)
                .flatMap { prop =>
                  val getterSig: Option[String] =
                    try
                      Option(JvmExtensionsKt.getGetterSignature(prop))
                        .map(_.nn.getName.nn)
                    catch case NonFatal(_) => None
                  getterSig.filterNot(inlineClassProtocolMethods.contains).map { jvmName =>
                    KotlinExtensionFunction(
                      name = jvmName,
                      receiverType = KotlinType(
                        className,
                        arguments = tpNames.map: name =>
                          KotlinTypeArg(Some(KotlinType("__TP__" + name))),
                      ),
                      returnType = toKotlinType(prop.getReturnType, tpMap),
                      parameters = Nil,
                      containingClass = className,
                      facadeClass = None,
                      isDeprecated = deprecatedMethods.contains(jvmName),
                      deprecationMessage = deprecatedMethods.get(jvmName),
                    )
                  }
                }

              ScanResult(memberFns ++ memberProps, Nil, Nil, List(inlineInfo))
            else ScanResult(Nil, Nil)
          else ScanResult(Nil, Nil)
        case _ => ScanResult(Nil, Nil)

    private def extractFromPackage(pkg: KmPackage, cls: String, facade: Option[String]): ScanResult =
      val allFns = pkg.getFunctions.asScala.toList
        .filter(fn => Attributes.getVisibility(fn) == Visibility.PUBLIC)

      val fns = allFns.flatMap { fn =>
        val receiver = fn.getReceiverParameterType
        if receiver != null then
          // Build type parameter id → name mapping for this function
          val tpMap = fn.getTypeParameters.asScala.map(tp => (tp.getId, tp.getName)).toMap
          val typeParams = fn.getTypeParameters.asScala.toList.map { tp =>
            KotlinTypeParam(
              tp.getId,
              tp.getName,
              tp.getVariance match
                case KmVariance.IN => TypeVariance.In
                case KmVariance.OUT => TypeVariance.Out
                case _ => TypeVariance.Invariant
              ,
              tp.getUpperBounds.asScala.toList.map(toKotlinType(_, tpMap)),
              isReified = Attributes.isReified(tp),
            )
          }
          val isDeprecated = deprecatedMethods.contains(fn.getName)
          val deprecationMessage = deprecatedMethods.get(fn.getName)
          Some(
            KotlinExtensionFunction(
              name = fn.getName,
              receiverType = toKotlinType(receiver, tpMap),
              returnType = toKotlinType(fn.getReturnType, tpMap),
              parameters = fn.getValueParameters.asScala.toList.map { vp =>
                val varargElem = Option(vp.getVarargElementType).map(toKotlinType(_, tpMap))
                KotlinParam(
                  vp.getName,
                  toKotlinType(vp.getType, tpMap),
                  Attributes.getDeclaresDefaultValue(vp),
                  isVararg = varargElem.isDefined,
                  varargElementType = varargElem,
                )
              },
              containingClass = cls,
              facadeClass = facade,
              isOperator = Attributes.isOperator(fn),
              isInfix = Attributes.isInfix(fn),
              isInline = Attributes.isInline(fn),
              typeParameters = typeParams,
              isDeprecated = isDeprecated,
              deprecationMessage = deprecationMessage,
            ),
          )
        else None
      }

      // Also extract non-extension inline functions with function-type params
      val topLevel = allFns.flatMap { fn =>
        val receiver = fn.getReceiverParameterType
        if receiver == null && Attributes.isInline(fn) then
          val tpMap = fn.getTypeParameters.asScala.map(tp => (tp.getId, tp.getName)).toMap
          val params = fn.getValueParameters.asScala.toList.map { vp =>
            val varargElem = Option(vp.getVarargElementType).map(toKotlinType(_, tpMap))
            KotlinParam(
              vp.getName,
              toKotlinType(vp.getType, tpMap),
              Attributes.getDeclaresDefaultValue(vp),
              isVararg = varargElem.isDefined,
              varargElementType = varargElem,
            )
          }
          // Only keep functions that have at least one function-type parameter
          if params.exists(_.paramType.isFunctionType) then
            val typeParams = fn.getTypeParameters.asScala.toList.map { tp =>
              KotlinTypeParam(
                tp.getId,
                tp.getName,
                tp.getVariance match
                  case KmVariance.IN => TypeVariance.In
                  case KmVariance.OUT => TypeVariance.Out
                  case _ => TypeVariance.Invariant
                ,
                tp.getUpperBounds.asScala.toList.map(toKotlinType(_, tpMap)),
                isReified = Attributes.isReified(tp),
              )
            }
            Some(
              KotlinTopLevelFunction(
                name = fn.getName,
                returnType = toKotlinType(fn.getReturnType, tpMap),
                parameters = params,
                containingClass = cls,
                facadeClass = facade,
                isInline = true,
                typeParameters = typeParams,
              ),
            )
          else None
        else None
      }

      val props = pkg.getProperties.asScala.toList
        .filter(p => Attributes.getVisibility(p) == Visibility.PUBLIC)
        .flatMap { prop =>
          val receiver = prop.getReceiverParameterType
          if receiver != null then
            val tpMap = prop.getTypeParameters.asScala.map(tp => (tp.getId, tp.getName)).toMap
            Some(
              KotlinExtensionProperty(
                name = prop.getName,
                receiverType = toKotlinType(receiver, tpMap),
                returnType = toKotlinType(prop.getReturnType, tpMap),
                isVar = Attributes.isVar(prop),
                containingClass = cls,
                facadeClass = facade,
              ),
            )
          else None
        }

      ScanResult(fns, props, topLevel)

    /** @param tpMap type parameter id → name mapping from the enclosing function */
    private def toKotlinType(t: KmType | Null, tpMap: Map[Int, String] = Map.empty): KotlinType =
      if t == null then KotlinType("kotlin/Any")
      else
        val clsName = t.getClassifier match
          case c: KmClassifier.Class => c.getName
          case ta: KmClassifier.TypeAlias => ta.getName
          case tp: KmClassifier.TypeParameter =>
            // Map type parameter id to its name, prefixed with __TP__ to distinguish
            tpMap.get(tp.getId).map("__TP__" + _).getOrElse("kotlin/Any")

        val args = t.getArguments.asScala.toList.map { proj =>
          val variance = proj.getVariance match
            case null => TypeVariance.Invariant
            case KmVariance.INVARIANT => TypeVariance.Invariant
            case KmVariance.IN => TypeVariance.In
            case KmVariance.OUT => TypeVariance.Out
          KotlinTypeArg(
            argType = Option(proj.getType).map(toKotlinType(_, tpMap)),
            variance = variance,
          )
        }
        val isExtFun =
          try
            JvmExtensionsKt
              .getAnnotations(t)
              .asScala
              .exists(_.getClassName == "kotlin/ExtensionFunctionType")
          catch case NonFatal(_) => false

        KotlinType(clsName, args, isNullable = Attributes.isNullable(t), isExtensionFunctionType = isExtFun)

  private class MetadataValues extends AnnotationVisitor(Opcodes.ASM9):
    var k: Int = 0
    var mv: Array[Int] = Array.emptyIntArray
    var d1: Array[String] = Array.empty[String]
    var d2: Array[String] = Array.empty[String]
    var xi: Int = 0
    var xs: String = ""
    var pn: String = ""

    override def visit(name: String, value: Any): Unit =
      name match
        case "k" => k = value.asInstanceOf[Int]
        case "xi" => xi = value.asInstanceOf[Int]
        case "xs" => xs = value.asInstanceOf[String]
        case "pn" => pn = value.asInstanceOf[String]
        case "mv" => mv = value.asInstanceOf[Array[Int]]
        case _ =>

    override def visitArray(name: String): AnnotationVisitor =
      name match
        case "d1" => StringArrayCollector(arr => d1 = arr)
        case "d2" => StringArrayCollector(arr => d2 = arr)
        case _ => IgnoreVisitor()

  private class StringArrayCollector(cb: Array[String] => Unit) extends AnnotationVisitor(Opcodes.ASM9):
    private val buf = mutable.ArrayBuffer[String]()
    override def visit(name: String, value: Any): Unit = buf += value.asInstanceOf[String]
    override def visitEnd(): Unit = cb(buf.toArray)

  private class IgnoreVisitor extends AnnotationVisitor(Opcodes.ASM9)
