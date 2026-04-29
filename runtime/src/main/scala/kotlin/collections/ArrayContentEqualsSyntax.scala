package kotlin.collections

/**
 * Hand-written runtime shims for Kotlin `kotlin.collections.ArraysKt___ArraysJvmKt.contentEquals`
 * and `contentDeepEquals` — Phase 30 NULLSHIM-01..03.
 *
 * These methods are inline-only in Kotlin stdlib (`@kotlin.jvm.JvmName`-annotated inline functions
 * that delegate to `java.util.Arrays.equals` at the call site). No JVM static is generated in the
 * `ArraysKt___ArraysJvmKt` facade classfile, so the kettle generator cannot emit them via the normal
 * extension path. Instead, we provide them by hand on `Array[X] | Null` receivers, mirroring Kotlin's
 * `Array<*>?.contentEquals(other: Array<*>?)` null-aware contract:
 *
 *   - null.contentEquals(null)        == true
 *   - null.contentEquals(nonNull)     == false
 *   - nonNull.contentEquals(null)     == false
 *   - nonNull.contentEquals(nonNull2) == java.util.Arrays.equals(nonNull, nonNull2)
 *
 * Pattern follows `kotlin.time.DurationSyntax` (single file, package matches Kotlin namespace,
 * no `import scala.language.implicitConversions` because we expose extensions only).
 *
 * Phase 30 wires the corresponding `(ArraysKt___ArraysJvmKt, contentEquals)` and
 * `(ArraysKt___ArraysJvmKt, contentDeepEquals)` keys into `CodeGenerator.missingJvmClassMethods`
 * with reason "runtime shim provides extension" so SkipReductionTest reclassifies these 10 cases
 * from avoidable `NullableReceiver` to inherent `MissingFacadeMethod` (10-case drop: 16 -> 6).
 */
object ArrayContentEqualsSyntax:

  extension (self: Array[Byte] | Null)
    def contentEquals(other: Array[Byte] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

  extension (self: Array[Char] | Null)
    def contentEquals(other: Array[Char] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

  extension (self: Array[Short] | Null)
    def contentEquals(other: Array[Short] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

  extension (self: Array[Int] | Null)
    def contentEquals(other: Array[Int] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

  extension (self: Array[Long] | Null)
    def contentEquals(other: Array[Long] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

  extension (self: Array[Float] | Null)
    def contentEquals(other: Array[Float] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

  extension (self: Array[Double] | Null)
    def contentEquals(other: Array[Double] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

  extension (self: Array[Boolean] | Null)
    def contentEquals(other: Array[Boolean] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

  extension (self: Array[Object] | Null)
    def contentEquals(other: Array[Object] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.equals(self, other)

    def contentDeepEquals(other: Array[Object] | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else java.util.Arrays.deepEquals(self.asInstanceOf[Array[AnyRef]], other.asInstanceOf[Array[AnyRef]])
