package halotukozak.kettle.runtime

import kotlin.coroutines.intrinsics.IntrinsicsKt

import java.lang.invoke.{MethodHandles, MethodType}

// A suspend function returns either its value or this sentinel; the opaque type makes `T | CoroutineSuspended`
// a real, checkable union instead of `T | Any`.
opaque type CoroutineSuspended = AnyRef

object CoroutineSuspended:
  // IntrinsicsKt inherits getCOROUTINE_SUSPENDED from a package-private multifile part, which scalac does not
  // expose as a static member of IntrinsicsKt. A public lookup on the facade reaches the same method.
  val instance: CoroutineSuspended =
    MethodHandles
      .publicLookup()
      .findStatic(classOf[IntrinsicsKt], "getCOROUTINE_SUSPENDED", MethodType.methodType(classOf[Object]))
      .invokeWithArguments()

  // Reference identity only: the sentinel is a singleton and equals() must never decide suspension.
  def unapply(value: Any): Boolean = value.asInstanceOf[AnyRef] eq instance
