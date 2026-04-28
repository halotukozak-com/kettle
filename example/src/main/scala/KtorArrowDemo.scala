/**
 * KtorArrowDemo — advanced showcase of kettle's Kotlin↔Scala interop.
 *
 * Demonstrates:
 *   1. Arrow Raise DSL          — either/nullable builders with bind & raise
 *   2. Mirrors                  — compile-time structural dispatch on Arrow sealed types
 *   3. Scope functions          — let, also, run, apply, with, takeIf
 *   4. Kotlin Sequences         — lazy for-comprehensions
 *   5. DateTime conversions     — kotlinx.datetime ↔ java.time seamless interop
 *   6. Bidirectional conversions — Arrow Either ↔ Scala Either, Pair ↔ Tuple2
 *   7. Arrow Ior                — inclusive-or for warnings + result
 *   8. Ktor HttpClient          — non-suspend construction surface
 *   9. Kotlin string extensions — substringBefore/After, removeSurrounding, etc.
 */

// ── imports ─────────────────────────────────────────────────
import arrow.core.{Either as KtEither, given, *}
import arrow.core.raise.*
import kotlin._ktInterop.* // scope functions: let, also, run, apply, takeIf
import kotlin.`with` // top-level with
import kotlin.interop.* // repeat, SequenceForComprehension
import kotlin.interop.conversions.given // Pair↔Tuple2, Triple↔Tuple3, etc.
import kotlin.interop.conversions.*
import kotlin.interop.arrowConversions.{given, *}
import kotlin.interop.datetimeConversions.{given, *}
import kotlin.sequences._ktInterop.*
import kotlin.text._ktInterop.*
import scala.deriving.Mirror
import scala.jdk.CollectionConverters.*
import java.time.LocalDate as JLocalDate

// ── domain model ────────────────────────────────────────────
final case class User(name: String, email: String, birthDate: kotlinx.datetime.LocalDate)

// ── main ────────────────────────────────────────────────────
@main def ktorArrowDemo(): Unit =
  println("═══ Kettle Advanced Demo ═══\n")

  // ━━ 1. Arrow Raise DSL — typed error handling ━━━━━━━━━━━━
  println("── 1. Arrow Raise DSL ──")

  val parsed = either[String, User]:
    val r = summon[Raise[String]]
    val nameE: KtEither[String, String] = EitherRight("Alice")
    val emailE: KtEither[String, String] = EitherRight("alice@example.com")
    val name = r.bind(nameE)
    val email = r.bind(emailE)
    if name.isEmpty then r.raise("name is blank")
    User(name, email, kotlinx.datetime.LocalDate(1990, 6, 15))

  println(s"  either builder → ${if parsed.isRight then "✓" else "✗"} ${parsed.getOrNull}")

  val failed = either[String, User]:
    summon[Raise[String]].raise("email missing '@'")
    User("", "", kotlinx.datetime.LocalDate(2000, 1, 1)) // unreachable

  println(s"  raise short-circuit → isLeft=${failed.isLeft}, error=${failed.leftOrNull}")

  // nullable builder
  val okNull = nullable[String]:
    "hello"
  val noneNull = nullable[String]:
    summon[Raise[Null]].raise(null)
    "unreachable"
  println(s"  nullable → ok=$okNull, none=$noneNull")

  // ━━ 2. Mirrors — compile-time dispatch on Arrow sealed types ━━
  println("\n── 2. Mirrors ──")

  def describeEither[A, B](e: KtEither[A, B])(using m: Mirror.SumOf[KtEither[A, B]]): String =
    m.ordinal(e) match
      case 0 => s"Left(${e.leftOrNull})"
      case 1 => s"Right(${e.getOrNull})"
      case _ => "unknown"

  val eitherR: KtEither[String, Int] = EitherRight(42)
  val eitherL: KtEither[String, Int] = EitherLeft("err")
  println(s"  Mirror dispatch Right → ${describeEither(eitherR)}")
  println(s"  Mirror dispatch Left  → ${describeEither(eitherL)}")

  // Ior mirror — 3 variants (Both, Left, Right)
  val iorMirror = summon[Mirror.SumOf[Ior[String, Int]]]
  val iorBoth = Ior.Both("warning", 42)
  println(s"  Ior.Both ordinal=${iorMirror.ordinal(iorBoth)}, label=\"Both\"")
  println(s"  Ior.Both unwrap → ${iorBoth.unwrap().getOrNull}")

  // Option mirror — None/Some
  val optMirror = summon[Mirror.SumOf[Option[Integer]]]
  val some = Option.fromNullable[Integer](42)
  val none = Option.fromNullable[Integer](null)
  println(s"  Option.Some ordinal=${optMirror.ordinal(some)}, None ordinal=${optMirror.ordinal(none)}")

  // ━━ 3. Scope functions — Kotlin idioms in Scala ━━━━━━━━━
  println("\n── 3. Scope Functions ──")

  // let — transform
  val transformed = "  hello, kettle!  ".let(_.trim).let(_.toUpperCase)
  println(s"  let pipeline → \"$transformed\"")

  // also — side effects
  var sideLog = List.empty[String]
  val original = "data"
    .also(s => sideLog = sideLog :+ s"received: $s")
    .let(_.length)
    .also(n => sideLog = sideLog :+ s"length: $n")
  println(s"  also log → $sideLog (result=$original)")

  // run — receiver context
  val built = StringBuilder().run:
    val sb = summon[StringBuilder]
    sb.append("Kotlin")
    sb.append(" ♥ ")
    sb.append("Scala")
    sb.toString
  println(s"  run builder → \"$built\"")

  // apply — mutate and return self
  val sb = new java.lang.StringBuilder()
  val result = sb.`apply`:
    val self = summon[java.lang.StringBuilder]
    self.append("built with ")
    self.append("apply")
  println(s"  apply → \"$result\"")

  // with — top-level context
  val greeting = `with`(42):
    val n = summon[Int]
    s"$n is the answer"
  println(s"  with → \"$greeting\"")

  // takeIf / takeUnless
  val positive: Int | Null = 42.takeIf(_ > 0)
  val negative: Int | Null = (-1).takeIf(_ > 0)
  println(s"  takeIf(>0): 42→$positive, -1→$negative")

  // repeat
  var counter = 0
  kotlin.interop.repeat(5)(_ => counter += 1)
  println(s"  repeat(5) → counter=$counter")

  // ━━ 4. Kotlin Sequences — lazy for-comprehensions ━━━━━━━
  println("\n── 4. Lazy Sequences ──")

  def seqOf[T](items: T*): kotlin.sequences.Sequence[T] =
    items.asJava.iterator().asSequence()

  // map + filter (lazy until consumed)
  val pipeline = for
    x <- seqOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)
    if x % 2 == 0
    y = x * x
  yield y
  val squares = pipeline.toList().asScala.toList
  println(s"  even squares → $squares")

  // flatMap
  val expanded = for x <- seqOf("a", "b", "c"); y <- seqOf(1, 2) yield s"$x$y"
  println(s"  flatMap → ${expanded.toList().asScala.toList}")

  // laziness proof
  var evalCount = 0
  val lazySeq = seqOf(1, 2, 3, 4, 5).map: x =>
    evalCount += 1; x * 2
  println(s"  after map (before consume): evalCount=$evalCount")
  val first = lazySeq.iterator().next()
  println(s"  after taking 1 element: evalCount=$evalCount, first=$first")

  // ━━ 5. DateTime conversions — kotlinx↔java.time ━━━━━━━━━
  println("\n── 5. DateTime Interop ──")

  val ktDate = kotlinx.datetime.LocalDate(2026, 4, 27)
  val jDate: JLocalDate = ktDate // implicit conversion
  println(s"  kotlinx.datetime → java.time: $jDate (${jDate.getDayOfWeek})")

  val backToKt: kotlinx.datetime.LocalDate = jDate // round-trip
  println(s"  java.time → kotlinx.datetime: year=${backToKt.getYear}, month=${backToKt.getMonthNumber}, day=${backToKt.getDayOfMonth}")

  val ktNow = kotlinx.datetime.Instant.Companion.fromEpochSeconds(System.currentTimeMillis() / 1000, 0)
  val jInstant: java.time.Instant = ktNow
  println(s"  Instant round-trip: kt=${ktNow.getEpochSeconds}s → java=${jInstant.getEpochSecond}s")

  // ━━ 6. Bidirectional conversions ━━━━━━━━━━━━━━━━━━━━━━━━
  println("\n── 6. Conversions ──")

  // Pair ↔ Tuple2
  val sTuple = ("key", 42)
  val kPair: kotlin.Pair[String, Int] = sTuple.toKotlin
  val backTuple = kPair.toScala
  println(s"  Tuple2 → Pair → Tuple2: $sTuple → (${kPair.getFirst},${kPair.getSecond}) → $backTuple")

  // Arrow Either ↔ Scala Either
  val scalaRight: scala.Either[String, Int] = scala.Right(42)
  val arrowEither: KtEither[String, Int] = scalaRight.toKotlin
  val backScala: scala.Either[String, Int] = arrowEither.toScala
  println(s"  Scala Either → Arrow → Scala: $scalaRight → isRight=${arrowEither.isRight} → $backScala")

  // Arrow Option ↔ Scala Option
  val scalaOpt: scala.Option[Int] = scala.Some(99)
  val arrowOpt: arrow.core.Option[Int] = scalaOpt.toKotlin
  val backOpt: scala.Option[Int] = arrowOpt.toScala
  println(s"  Scala Option → Arrow → Scala: $scalaOpt → isSome=${arrowOpt.isSome} → $backOpt")

  // ━━ 7. Arrow Ior — warnings + result ━━━━━━━━━━━━━━━━━━━━
  println("\n── 7. Arrow Ior ──")

  val iorLeft = Ior.Left("degraded")
  val iorRight = Ior.Right(200)
  val iorBothVal = Ior.Both("partial timeout", 200)
  println(s"  Left:  isLeft=${iorLeft.isLeft}")
  println(s"  Right: isRight=${iorRight.isRight}")
  println(s"  Both:  isBoth=${iorBothVal.isBoth}, swap.isBoth=${iorBothVal.swap().isBoth}")

  // ━━ 8. Ktor HttpClient — non-suspend construction ━━━━━━━
  println("\n── 8. Ktor HttpClient ──")

  import io.ktor.client.engine.cio.CIO
  val client = io.ktor.client.HttpClientKt.HttpClient(CIO.INSTANCE, _ => ())
  try
    println(s"  created: ${client.getClass.getSimpleName}, engine: ${client.getEngine.getClass.getSimpleName}")
    println("  (suspend .get/.post requires Continuation bridge → v3)")
  finally client.close()

  // ━━ 9. Kotlin string extensions ━━━━━━━━━━━━━━━━━━━━━━━━━
  println("\n── 9. Kotlin String Extensions ──")

  val path = "com.example.app.MainClass"
  println(s"  substringBefore(\".\") → \"${path.substringBefore(".", "")}\"")
  println(s"  substringAfterLast(\".\") → \"${path.substringAfterLast(".", "")}\"")
  val unwrapped: String = "<tag>".removeSurrounding("<", ">")
  println(s"  removeSurrounding(\"<\",\">\") → \"$unwrapped\"")
  println(s"  padStart → \"${42.toString.padStart(6, '0')}\"")

  // scope functions + string extensions combined
  val extracted = "  |  Hello  |  World  "
    .let(_.trim)
    .let(_.substringAfter("|", ""))
    .let(_.trim)
    .let(_.substringBefore("|", ""))
    .let(_.trim)
  println(s"  combined let+string → \"$extracted\"")

  // ━━ Combined: realistic pipeline ━━━━━━━━━━━━━━━━━━━━━━━━
  println("\n── Combined: User Registration Pipeline ──")

  def registerUser(input: Map[String, String]): scala.Either[String, String] =
    val arrowResult = either[String, User]:
      val r = summon[Raise[String]]
      val name = input
        .get("name")
        .filter(_.nonEmpty)
        .getOrElse:
          r.raise("name required"); ""
      val email = input
        .get("email")
        .filter(_.contains("@"))
        .getOrElse:
          r.raise("valid email required"); ""
      val birthStr = input.getOrElse("birth", { r.raise("birth date required"); "" })
      val birth = kotlinx.datetime.LocalDate(
        birthStr.substringBefore("-", "").toInt,
        birthStr.substring(5, 7).toInt,
        birthStr.substring(8, 10).toInt,
      )
      val jBirth: JLocalDate = birth // implicit conversion
      val age = java.time.Period.between(jBirth, JLocalDate.now()).getYears
      if age < 13 then r.raise(s"must be ≥13 (age=$age)")
      User(name, email, birth)

    // Arrow Either → Scala Either for downstream Scala code
    arrowResult.toScala.map: user =>
      s"registered: ${user.name} <${user.email}> born ${user.birthDate}"

  val good = registerUser(Map("name" -> "Alice", "email" -> "alice@example.com", "birth" -> "1990-06-15"))
  val bad = registerUser(Map("name" -> "", "email" -> "nope"))
  println(s"  valid   → $good")
  println(s"  invalid → $bad")

  println("\n═══ Done ═══")
