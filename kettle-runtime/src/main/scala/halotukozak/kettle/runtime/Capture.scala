package halotukozak.kettle.runtime

import java.lang.invoke.MethodHandles
import java.lang.reflect.{GenericArrayType, ParameterizedType, Type, TypeVariable, WildcardType}
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

import scala.annotation.nowarn
import scala.reflect.ClassTag

/**
 * Evidence that carries the full type `T` of a call site to a derived reified Kotlin function.
 *
 * Some Kotlin libraries read a type argument back from the generic superclass of an anonymous object
 * (`object : TypeReference<T>() {}`). A derived variant of such a function takes a `using Capture[T]`; scalac
 * expands [[Capture.derived]] at the call site into `new Capture[T] {}`, whose `Signature` attribute holds the
 * full `T`. [[CapturedClasses.instantiate]] reads it from there.
 *
 * A primitive type argument is written as `Object` in a Scala `Signature` attribute, so `List[Int]` and
 * `List[Long]` are the same captured type.
 */
abstract class Capture[T](val classTag: ClassTag[T]):
  /** The erasure of `T`; the primitive class for `Int`, like `T::class.java` in Kotlin. */
  final def runtimeClass: Class[?] = classTag.runtimeClass

  /** The captured type, read from this object's own generic superclass. */
  final def capturedType: Type =
    try
      getClass.getGenericSuperclass match
        case p: ParameterizedType => p.getActualTypeArguments()(0)
        case other => throw new IllegalStateException(s"Capture is not parameterized: $other")
    catch
      // An abstract type argument is a type variable of a scope the anonymous class cannot see.
      case e: TypeNotPresentException =>
        throw new IllegalArgumentException(
          s"cannot capture the abstract type ${e.typeName}: call this function with a concrete type",
          e,
        )

object Capture:
  // The anonymous class is copied to each call site on purpose: its generic superclass carries the call site's type.
  @nowarn("msg=anonymous class definition will be duplicated")
  inline given derived[T](using classTag: ClassTag[T]): Capture[T] = new Capture[T](classTag) {}

/** Runtime half of [[Capture]]: instantiates a Kotlin anonymous class with its generic superclass rewritten. */
object CapturedClasses:
  private val defined = new ConcurrentHashMap[(Class[?], String), Class[?]]()

  /**
   * An instance of a copy of [[original]], an anonymous `object : Super<T>() {}` with a no-argument constructor,
   * whose generic superclass is `Super<` + the type captured by [[capture]] + `>`. The copy is a hidden class in
   * the package of [[original]], defined once for each captured type.
   */
  def instantiate(capture: Capture[?], original: Class[?]): AnyRef =
    val signature = signatureOf(capture.capturedType)
    val copy = defined.computeIfAbsent((original, signature), _ => define(original, signature))
    copy.getDeclaredConstructor().newInstance().asInstanceOf[AnyRef]

  private def define(original: Class[?], argument: String): Class[?] =
    val superName = original.getSuperclass.getName.replace('.', '/')
    val bytes = withClassSignature(readClass(original), s"L$superName<$argument>;")
    MethodHandles.privateLookupIn(original, MethodHandles.lookup()).defineHiddenClass(bytes, true).lookupClass()

  private def readClass(original: Class[?]): Array[Byte] =
    val resource = original.getName.replace('.', '/') + ".class"
    val stream = Option(original.getClassLoader.getResourceAsStream(resource))
      .getOrElse(throw new IllegalStateException(s"cannot read the class file of ${original.getName}"))
    try stream.readAllBytes()
    finally stream.close()

  /** The JVM signature of a captured type; a type variable has none and is refused. */
  private[runtime] def signatureOf(tpe: Type): String = tpe match
    case c: Class[?] if c.isArray => "[" + signatureOf(c.getComponentType)
    case c: Class[?] if c.isPrimitive => c.descriptorString
    case c: Class[?] => "L" + c.getName.replace('.', '/') + ";"
    case p: ParameterizedType =>
      val raw = p.getRawType.asInstanceOf[Class[?]].getName.replace('.', '/')
      "L" + raw + p.getActualTypeArguments.map(argumentSignature).mkString("<", "", ">") + ";"
    case g: GenericArrayType => "[" + signatureOf(g.getGenericComponentType)
    case v: TypeVariable[?] =>
      throw new IllegalArgumentException(
        s"cannot capture the abstract type ${v.getName}: call this function with a concrete type",
      )
    case other => throw new IllegalArgumentException(s"cannot capture the type $other")

  private def argumentSignature(tpe: Type): String = tpe match
    case w: WildcardType =>
      (w.getLowerBounds.headOption, w.getUpperBounds.headOption) match
        case (Some(lower), _) => "-" + signatureOf(lower)
        case (None, Some(upper)) if upper != classOf[Object] => "+" + signatureOf(upper)
        case _ => "*"
    case other => signatureOf(other)

  /**
   * [[classFile]] with the signature of the class replaced. The new text is appended to the constant pool as a
   * fresh entry and the class's `Signature` attribute is pointed at it, so a text that other attributes share
   * stays as it was.
   */
  private def withClassSignature(classFile: Array[Byte], signature: String): Array[Byte] =
    val in = ByteBuffer.wrap(classFile)
    in.position(8)
    val poolCount = in.getShort.toInt & 0xffff
    val utf8 = scala.collection.mutable.Map.empty[Int, String]
    var index = 1
    while index < poolCount do
      val tag = in.get.toInt & 0xff
      tag match
        case 1 =>
          val length = in.getShort.toInt & 0xffff
          val text = new Array[Byte](length)
          in.get(text)
          utf8(index) = new String(text, StandardCharsets.UTF_8)
        case 3 | 4 | 9 | 10 | 11 | 12 | 17 | 18 => in.position(in.position + 4)
        case 5 | 6 => in.position(in.position + 8); index += 1
        case 7 | 8 | 16 | 19 | 20 => in.position(in.position + 2)
        case 15 => in.position(in.position + 3)
        case other => throw new IllegalStateException(s"unknown constant pool tag $other")
      index += 1
    val poolEnd = in.position
    in.position(poolEnd + 6)
    val interfaces = in.getShort.toInt & 0xffff
    in.position(in.position + 2 * interfaces)
    skipMembers(in)
    skipMembers(in)
    val attributes = in.getShort.toInt & 0xffff
    var signaturePosition = -1
    var i = 0
    while i < attributes do
      val name = utf8(in.getShort.toInt & 0xffff)
      val length = in.getInt
      if name == "Signature" then signaturePosition = in.position
      in.position(in.position + length)
      i += 1
    if signaturePosition < 0 then throw new IllegalStateException("the class has no Signature attribute")
    val text = signature.getBytes(StandardCharsets.UTF_8)
    val entry = ByteBuffer.allocate(3 + text.length).put(1.toByte).putShort(text.length.toShort).put(text).array()
    val out = ByteBuffer.allocate(classFile.length + entry.length)
    out.put(classFile, 0, 8).putShort((poolCount + 1).toShort)
    out.put(classFile, 10, poolEnd - 10).put(entry)
    out.put(classFile, poolEnd, classFile.length - poolEnd)
    out.putShort(signaturePosition + entry.length, poolCount.toShort)
    out.array()

  private def skipMembers(in: ByteBuffer): Unit =
    var members = in.getShort.toInt & 0xffff
    while members > 0 do
      in.position(in.position + 6)
      var attributes = in.getShort.toInt & 0xffff
      while attributes > 0 do
        in.position(in.position + 2)
        val length = in.getInt
        in.position(in.position + length)
        attributes -= 1
      members -= 1
