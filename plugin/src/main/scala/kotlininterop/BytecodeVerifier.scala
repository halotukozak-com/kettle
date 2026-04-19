package kotlininterop

import org.objectweb.asm.*
import java.util.jar.JarFile
import scala.collection.mutable
import scala.util.control.NonFatal

object BytecodeVerifier:

  // Named constants for Kotlin class name prefixes used in JVM type-matching logic (RN-03).
  private val KtFunctionPrefix = "kotlin/Function"
  private val KtJvmFunctionPrefix = "kotlin/jvm/functions/Function"

  private val inlineClassJvmTypes: mutable.Map[String, String] = mutable.Map.empty

  /** Ambiguous skip reasons collected during the last verify call. Available for skip reporting. */
  @volatile var lastAmbiguousSkips: List[(KotlinExtensionFunction, SkipReason)] = Nil

  def registerInlineClasses(classes: List[InlineClassInfo]): Unit =
    for ic <- classes do
      val jvmDesc = ic.underlyingType.className match
        case "kotlin/Long" => "J"
        case "kotlin/Int" => "I"
        case "kotlin/Short" => "S"
        case "kotlin/Byte" => "B"
        case "kotlin/Double" => "D"
        case "kotlin/Float" => "F"
        case "kotlin/Boolean" => "Z"
        case "kotlin/Char" => "C"
        case other if other.startsWith("__TP__") => "java/lang/Object" // type params erase to Object
        case other => other
      inlineClassJvmTypes(ic.className) = jvmDesc

  case class StaticMethod(
    className: String,
    methodName: String,
    paramCount: Int,
    paramTypes: List[String] = Nil,
    returnType: String = "",
    isPrivate: Boolean = false,
  )

  def collectStaticMethods(jarPath: String): Set[StaticMethod] =
    val methods = mutable.Set.empty[StaticMethod]
    val jar = new JarFile(jarPath)
    try
      val entries = jar.entries()
      while entries.hasMoreElements do
        val entry = entries.nextElement()
        if entry.getName.endsWith(".class") && !entry.getName.contains("module-info") then
          try
            val is = jar.getInputStream(entry)
            try
              val reader = new ClassReader(is)
              val collector = StaticMethodCollector(methods)
              reader.accept(collector, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES)
            finally is.close()
          catch case NonFatal(_) => ()
    finally jar.close()
    methods.toSet

  /** Primitive array Kotlin class names: these receivers generate PrimitiveArrayAmbiguity on conflict */
  private val primitiveArrayClassNames = Set(
    "kotlin/IntArray",
    "kotlin/LongArray",
    "kotlin/ByteArray",
    "kotlin/ShortArray",
    "kotlin/FloatArray",
    "kotlin/DoubleArray",
    "kotlin/CharArray",
    "kotlin/BooleanArray",
  )

  /** Filter extensions to those whose JVM static method signatures match */
  def verify(
    extensions: List[KotlinExtensionFunction],
    staticMethods: Set[StaticMethod],
    conflictingClasses: Set[String] = Set.empty,
  ): List[KotlinExtensionFunction] =
    val ambiguousSkips = mutable.ListBuffer.empty[(KotlinExtensionFunction, SkipReason)]
    val lookup = staticMethods.groupBy(m => (m.className, m.methodName))
    val result = extensions.filter { ext =>
      val expectedParamCount = ext.parameters.size + 1 // +1 for receiver
      val key = (ext.containingClass, ext.name)
      // Inline class member functions may be compiled as ACC_PRIVATE static when annotated @InlineOnly.
      // This includes both -impl suffix methods and hash-mangled operator methods (e.g. plus-WZ4Q5Ns).
      // The wrapper proxy uses setAccessible(true) to call them via reflection, so they are accessible
      // at runtime even though they're private.
      // We allow them through verification IF:
      //  - They are non-conflicting (not in conflictingClasses — conflicting classes use relay files)
      //  - They have no non-private public overload that would cause ambiguity
      val isInlineClassMember = ext.containingClass == ext.receiverType.className && ext.name.contains("-")
      val isConflicting = conflictingClasses.contains(ext.containingClass)
      lookup.get(key).exists { methods =>
        // For non-conflicting inline class members: also accept private static methods via reflection proxy.
        // For all others: only accept public methods (normal dispatch path).
        val candidateMethods = if isInlineClassMember && !isConflicting then methods else methods.filter(!_.isPrivate)
        // Find methods matching our expected signature
        val matching = candidateMethods.filter { m =>
          m.paramCount == expectedParamCount &&
          receiverTypeMatches(ext.receiverType, m.paramTypes.headOption.getOrElse("")) && allParamTypesMatch(ext, m) &&
          returnTypeCompatible(ext.returnType, m.returnType)
        }
        // Check for ambiguous overloads: same name, same arity, same receiver type,
        // AND same non-receiver param types (erasure makes them look identical to Scala)
        if matching.isEmpty then false
        else
          val bestMatch = matching.head
          // Check if another overload could also accept our args (ambiguous resolution)
          val ambiguous = candidateMethods.exists { m =>
            m != bestMatch && m.paramCount == expectedParamCount &&
            // All params of the OTHER overload are supertypes of our expected types
            // (meaning Scala might pick the wrong one)
            m.paramTypes.zip(bestMatch.paramTypes).forall { (other, ours) =>
              other == ours || isSupertype(other, ours)
            }
          }
          if ambiguous then
            val reason =
              if primitiveArrayClassNames.contains(ext.receiverType.className) then
                SkipReason.PrimitiveArrayAmbiguity(ext.name)
              else SkipReason.OverloadConflict(ext.name)
            ambiguousSkips += ((ext, reason))
            false
          else true
      }
    }
    lastAmbiguousSkips = ambiguousSkips.toList
    result

  /** Check if `sup` is a JVM supertype that could cause ambiguous overload resolution */
  private def isSupertype(sup: String, sub: String): Boolean =
    // Only flag truly ambiguous supertypes where Scala's overload resolution
    // might pick the wrong one due to boxing/widening
    sup == "java/lang/Object"

  /**
   * Verify return type isn't erased to something incompatible.
   * e.g. ClosedFloatingPointRange[Double] erases to Comparable on JVM
   */
  private def returnTypeCompatible(kotlinReturn: KotlinType, jvmReturn: String): Boolean =
    if jvmReturn.isEmpty then true
    else
      val expected = kotlinTypeToJvm(kotlinReturn.className)
      expected == jvmReturn || jvmReturn == "java/lang/Object" || jvmReturn == "java/lang/String" ||
      isBoxedMatch(expected, jvmReturn) ||
      (expected == "V" && jvmReturn == "V") || expected == "V" ||
      // Generic return types erase - e.g. kotlin/collections/List returns java/util/List
      kotlinTypeToJvm(expected) == jvmReturn

  /** Filter properties to those with verified getter methods */
  def verifyProperties(properties: List[KotlinExtensionProperty], staticMethods: Set[StaticMethod])
    : List[KotlinExtensionProperty] =
    val lookup = staticMethods.groupBy(m => (m.className, m.methodName))
    properties.filter { prop =>
      val getterName = "get" + prop.name.capitalize
      val key = (prop.containingClass, getterName)
      lookup
        .get(key)
        .exists(_.exists { m =>
          m.paramCount == 1 && receiverTypeMatches(prop.receiverType, m.paramTypes.headOption.getOrElse(""))
        })
    }

  /** Check that the receiver type in metadata matches the JVM first parameter */
  private def receiverTypeMatches(kotlinType: KotlinType, jvmType: String): Boolean =
    if jvmType.isEmpty then true // no info
    else
      val expected = kotlinTypeToJvm(kotlinType.className)
      expected == jvmType || jvmType == "java/lang/Object" ||
      (expected == "java/lang/String" && jvmType == "java/lang/CharSequence") ||
      (expected == "java/lang/CharSequence" && jvmType == "java/lang/String") ||
      // Iterable ↔ Collection on JVM (Kotlin uses Iterable, JVM uses Collection for some methods)
      (expected == "java/lang/Iterable" && jvmType == "java/util/Collection") ||
      (expected == "java/util/Collection" && jvmType == "java/lang/Iterable")

  /** Check ALL parameter types match (not just receiver) - catches erasure mismatches */
  private def allParamTypesMatch(ext: KotlinExtensionFunction, method: StaticMethod): Boolean =
    method.paramTypes.size == ext.parameters.size + 1 &&
      // Check each parameter (skip receiver at index 0)
      ext.parameters.zip(method.paramTypes.drop(1)).forall { (param, jvmType) =>
        val expected = kotlinTypeToJvm(param.paramType.className)
        expected == jvmType || jvmType == "java/lang/Object" ||
        // Varargs: Kotlin metadata has array type, JVM has array type
        param.isVararg ||
        // CharSequence ↔ String interop
        (expected == "java/lang/String" && jvmType == "java/lang/CharSequence") ||
        (expected == "java/lang/CharSequence" && jvmType == "java/lang/String") ||
        // Boxed primitives in nullable positions
        isBoxedMatch(expected, jvmType) ||
        // Function types: kotlin/FunctionN in metadata → kotlin/jvm/functions/FunctionN on JVM
        (expected.startsWith(KtFunctionPrefix) && jvmType.startsWith(KtJvmFunctionPrefix))
      }

  private def isBoxedMatch(expected: String, actual: String): Boolean =
    val boxedPairs = Map(
      ("I", "java/lang/Integer"),
      ("J", "java/lang/Long"),
      ("S", "java/lang/Short"),
      ("B", "java/lang/Byte"),
      ("F", "java/lang/Float"),
      ("D", "java/lang/Double"),
      ("Z", "java/lang/Boolean"),
      ("C", "java/lang/Character"),
    )
    boxedPairs.get(expected).contains(actual) || boxedPairs.get(actual).contains(expected)

  private def kotlinTypeToJvm(name: String): String = name match
    case "kotlin/String" => "java/lang/String"
    case "kotlin/CharSequence" => "java/lang/CharSequence"
    case "kotlin/Int" => "I"
    case "kotlin/Long" => "J"
    case "kotlin/Boolean" => "Z"
    case "kotlin/Byte" => "B"
    case "kotlin/Short" => "S"
    case "kotlin/Float" => "F"
    case "kotlin/Double" => "D"
    case "kotlin/Char" => "C"
    case "kotlin/Any" => "java/lang/Object"
    case "kotlin/Unit" => "V"
    case "kotlin/Number" => "java/lang/Number"
    // Kotlin collections → Java collections on JVM
    case "kotlin/collections/Iterable" => "java/lang/Iterable"
    case "kotlin/collections/MutableIterable" => "java/lang/Iterable"
    case "kotlin/collections/List" => "java/util/List"
    case "kotlin/collections/MutableList" => "java/util/List"
    case "kotlin/collections/Set" => "java/util/Set"
    case "kotlin/collections/MutableSet" => "java/util/Set"
    case "kotlin/collections/Map" => "java/util/Map"
    case "kotlin/collections/MutableMap" => "java/util/Map"
    case "kotlin/collections/Iterator" => "java/util/Iterator"
    case "kotlin/collections/MutableIterator" => "java/util/Iterator"
    case "kotlin/collections/Collection" => "java/util/Collection"
    case "kotlin/collections/MutableCollection" => "java/util/Collection"
    case "kotlin/sequences/Sequence" => "kotlin/sequences/Sequence"
    case "kotlin/Comparable" => "java/lang/Comparable"
    case "kotlin/CharArray" => "[C"
    case "kotlin/IntArray" => "[I"
    case "kotlin/LongArray" => "[J"
    case "kotlin/ByteArray" => "[B"
    case "kotlin/BooleanArray" => "[Z"
    // Kotlin exception types alias Java types on JVM
    case "kotlin/Throwable" => "java/lang/Throwable"
    case "kotlin/Exception" => "java/lang/Exception"
    case "kotlin/RuntimeException" => "java/lang/RuntimeException"
    case "kotlin/Error" => "java/lang/Error"
    case n if inlineClassJvmTypes.contains(n) => inlineClassJvmTypes(n)
    case n if n.startsWith("__TP__") => "java/lang/Object" // type params erase to Object
    case n if n.startsWith("kotlin/") => n
    case other => other

  private class StaticMethodCollector(methods: mutable.Set[StaticMethod]) extends ClassVisitor(Opcodes.ASM9):
    private var className: String = ""

    override def visit(
      version: Int,
      access: Int,
      name: String,
      signature: String,
      superName: String,
      interfaces: Array[String],
    ): Unit =
      className = name

    override def visitMethod(access: Int, name: String, descriptor: String, signature: String, exceptions: Array[String])
      : MethodVisitor | Null =
      val isStatic = (access & Opcodes.ACC_STATIC) != 0
      val isPublic = (access & Opcodes.ACC_PUBLIC) != 0
      // Also collect private static -impl methods: Kotlin value class member functions annotated
      // with @InlineOnly are compiled as ACC_PRIVATE static. The wrapper proxy uses setAccessible(true)
      // to call them via reflection, so they are accessible at runtime even though they're private.
      val isPrivate = (access & Opcodes.ACC_PRIVATE) != 0
      val isPrivateImpl = isPrivate && name.endsWith("-impl")
      // Also collect private static hash-mangled methods (e.g. plus-WZ4Q5Ns, minus-7apg3OU):
      // Kotlin inline class operators are compiled as ACC_PRIVATE static with hash-mangled JVM names.
      // The WrapperGenerator proxy uses getDeclaredMethod + setAccessible(true) to call them via
      // reflection, so they are accessible at runtime even though they're private.
      val isPrivateMangled = isPrivate && name.contains("-") && !name.endsWith("-impl")
      if isStatic && (isPublic || isPrivateImpl || isPrivateMangled) then
        val argTypes = Type.getArgumentTypes(descriptor)
        val retType = Type.getReturnType(descriptor).getInternalName
        val paramTypes = argTypes.map(_.getInternalName).toList
        methods += StaticMethod(className, name, argTypes.length, paramTypes, retType, isPrivate = isPrivate)
      null
