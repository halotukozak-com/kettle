package halotukozak.kettle.runtime.reflect

import java.lang.reflect.Type
import kotlin.reflect.{KType, TypesJVMKt}

/**
 * The full generic type of `T` in the two shapes JVM libraries ask for: the `kotlin.reflect.KType` that kotlinc's
 * `typeOf<T>()` produces, and the `java.lang.reflect.Type` that Kotlin's own `KType.javaType` computes from it.
 *
 * It is derived from [[KTypeOf]], so it has the same coverage and the same limits. A nullable type argument is not
 * visible in `javaType` (the Java type system has no such notion); `kType` keeps it.
 */
final class KTypeReference[T] private (val kType: KType, val javaType: Type):
  override def equals(other: Any): Boolean = other match
    case that: KTypeReference[?] => kType == that.kType
    case _ => false

  override def hashCode: Int = kType.hashCode

  override def toString: String = s"KTypeReference($kType)"

object KTypeReference:
  def apply[T](kType: KType): KTypeReference[T] = new KTypeReference(kType, TypesJVMKt.getJavaType(kType))

  given kTypeReference[T](using kTypeOf: KTypeOf[T]): KTypeReference[T] = apply(kTypeOf)
