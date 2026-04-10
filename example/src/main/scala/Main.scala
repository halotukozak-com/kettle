import kotlin._ktInterop.*
import kotlin.collections._ktInterop.*
import kotlin.interop.*
import kotlin.interop.conversions.{*, given}
import kotlin.text._ktInterop.*

import scala.jdk.CollectionConverters.*

@main def demo(): Unit =
  println("=== Kotlin Interop for Scala 3 ===\n")

  // ── Kotlin stdlib String extensions ────────────────────────
  println("--- String extensions ---")
  println("  |Hello\n  |World".trimMargin("|"))
  println("com.example.Foo".substringAfterLast(".", ""))
  println("42".padStart(6, '0'))
  println("hello world".capitalize())

  // ── Scope functions ────────────────────────────────────────
  println("\n--- Scope functions ---")
  val result = "hello"
    .let(_.toUpperCase)
    .also(s => println(s"  also: $s"))
    .let(_.length)
  println(s"  result: $result")

  // ── Collection extensions ──────────────────────────────────
  println("\n--- Collections ---")
  val list = java.util.List.of(1, 2, 3, 4, 5)
  val chunks = (list: java.lang.Iterable[Int]).chunked(2)
  println(s"  chunked(2): ${chunks.asScala.map(_.asScala.toList).toList}")

  // ── Conversions ────────────────────────────────────────────
  println("\n--- Conversions ---")
  val kPair = kotlin.Pair("key", 42)
  val (k, v) = kPair.toScala
  println(s"  Pair -> Tuple: ($k, $v)")

  // ── Arrow-kt ──────────────────────────────────────────────
  println("\n--- Arrow-kt ---")
  val right = new arrow.core.Either.Right(42)
  println(s"  Right(42).isRight: ${right.isRight}")
  println(s"  Either types work from Scala")

  // ── kotlinx-datetime ──────────────────────────────────────
  println("\n--- kotlinx-datetime ---")
  val now = kotlinx.datetime.Clock.System.INSTANCE.now()
  println(s"  now: $now")

  println("\n=== Done! ===")
  
  
