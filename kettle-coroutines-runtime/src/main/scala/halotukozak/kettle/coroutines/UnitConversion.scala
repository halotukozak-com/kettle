package halotukozak.kettle.coroutines

/** Opt-in `() => kotlin.Unit.INSTANCE` conversion, for classfile-read Kotlin signatures only.
  *
  * A library read from its classfile (mockk's `MockKDsl`, a plain Kotlin jar) exposes `kotlin.Unit` as a class
  * type whose only value is `kotlin.Unit.INSTANCE`. Derived signatures already map `kotlin.Unit` to
  * `scala.Unit`, so they do not need this. Use it with `import halotukozak.kettle.coroutines.unit.given` and
  * `scala.language.implicitConversions`.
  */
object unit:
  given Conversion[Unit, kotlin.Unit] = _ => kotlin.Unit.INSTANCE
