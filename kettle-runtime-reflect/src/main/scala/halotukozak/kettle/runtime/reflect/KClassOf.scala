package halotukozak.kettle.runtime.reflect

import kotlin.reflect.KClass

/**
 * Evidence that is a `kotlin.reflect.KClass`: the one that kotlinc's `T::class` produces for `T`.
 *
 * It is the classifier of the [[KTypeOf]] for `T`, so it accepts the same types and refuses the same ones. Nullability
 * does not change it: `T::class` and `T?::class` do not exist in Kotlin, and `typeOf<T?>().classifier` is the class of
 * `T`.
 */
opaque type KClassOf[T] <: KClass[T] = KClass[T]

object KClassOf:
  given kClassOf[T](using kType: KTypeOf[T]): KClassOf[T] = kType.getClassifier.asInstanceOf[KClass[T]]
