package halotukozak.kettle.runtime.reflect

import java.lang.invoke.{MethodHandles, MethodType}
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

import kotlin.jvm.JvmClassMappingKt
import kotlin.reflect.{KClass, KType, KTypeProjection, KVariance}

import scala.jdk.CollectionConverters.*

/**
 * Runtime half of a derived reified function that reads its type argument from the generic superclass of an
 * anonymous object (`object : TypeReference<T>() {}`): instantiates that class with its generic superclass rewritten
 * to carry the type of the call site, which the function's `using KTypeOf[T]` supplies.
 */
object CapturedClasses:
  private val defined = new ConcurrentHashMap[(Class[?], String), Class[?]]()

  /**
   * An instance of a copy of [[original]], an anonymous `object : Super<T>() {}` with a no-argument constructor,
   * whose generic superclass is `Super<` + [[tpe]] + `>`. The copy is a hidden class in the package of
   * [[original]], defined once for each type. The copy is not an instance of [[original]] but of its superclass, so
   * `S` is that superclass or a supertype of it, never [[original]] itself.
   */
  def instantiate[S <: AnyRef](tpe: KType, original: Class[? <: S]): S =
    val signature = signatureOf(tpe)
    val copy = defined.computeIfAbsent((original, signature), _ => define(original, signature))
    copy.getDeclaredConstructor().newInstance().asInstanceOf[S]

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

  /**
   * The JVM generic signature of [[tpe]], built from its classifier and arguments. A primitive is boxed (a
   * `Signature` type argument is a reference type), so `List[Int]` and `List[Long]` differ. Nullability has no
   * signature form and is dropped, and a star projection is `*`.
   */
  private[reflect] def signatureOf(tpe: KType): String =
    val arguments = tpe.getArguments.asScala.toList
    val cls = tpe.getClassifier match
      case kClass: KClass[?] => JvmClassMappingKt.getJavaClass(kClass)
      case other => throw new IllegalStateException(s"cannot capture a type whose classifier is not a class: $other")
    if cls.isArray then
      "[" + arguments.headOption.fold(cls.getComponentType.descriptorString)(a => signatureOf(a.getType))
    else
      val raw = boxed(cls).getName.replace('.', '/')
      "L" + raw + (if arguments.isEmpty then "" else arguments.map(argumentSignature).mkString("<", "", ">")) + ";"

  private def boxed(cls: Class[?]): Class[?] = MethodType.methodType(cls).wrap().returnType()

  private def argumentSignature(argument: KTypeProjection): String =
    val tpe = argument.getType
    if tpe == null then "*"
    else
      argument.getVariance match
        case KVariance.OUT => "+" + signatureOf(tpe)
        case KVariance.IN => "-" + signatureOf(tpe)
        case _ => signatureOf(tpe)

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
