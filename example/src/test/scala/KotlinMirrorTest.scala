import scala.deriving.Mirror
import arrow.core.{given, *}

class KotlinMirrorTest extends munit.FunSuite:

  // ── Either Mirror ──────────────────────────────────────────

  test("Mirror.SumOf[Either] is available") {
    val mirror = summon[Mirror.SumOf[Either[String, Int]]]
    assert(mirror != null)
  }

  test("Either Mirror ordinal") {
    val mirror = summon[Mirror.SumOf[Either[String, Int]]]
    assertEquals(mirror.ordinal(EitherRight[String, Int](42)), 1)
    assertEquals(mirror.ordinal(EitherLeft[String, Int]("err")), 0)
  }

  test("Either Mirror has correct MirroredLabel") {
    summon[Mirror.SumOf[Either[String, Int]] { type MirroredLabel = "Either" }]
  }

  test("Either Mirror has correct MirroredElemLabels") {
    summon[
      Mirror.SumOf[Either[String, Int]] {
        type MirroredElemLabels = ("Left", "Right")
      },
    ]
  }

  test("Either Mirror has correct MirroredElemTypes") {
    summon[
      Mirror.SumOf[Either[String, Int]] {
        type MirroredElemTypes = (Either.Left[String], Either.Right[Int])
      },
    ]
  }

  test("Either Mirror enables type-safe dispatch") {
    def describe[A, B](e: Either[A, B])(using m: Mirror.SumOf[Either[A, B]]): String =
      m.ordinal(e) match
        case 0 => "left"
        case 1 => "right"
        case _ => "unknown"

    assertEquals(describe(EitherRight[String, Int](42)), "right")
    assertEquals(describe(EitherLeft[String, Int]("err")), "left")
  }

  // ── Option Mirror ──────────────────────────────────────────

  test("Mirror.SumOf[Option] is available") {
    val mirror = summon[Mirror.SumOf[Option[Integer]]]
    assert(mirror != null)
  }

  test("Option Mirror ordinal") {
    val mirror = summon[Mirror.SumOf[Option[Integer]]]
    assertEquals(mirror.ordinal(Option.fromNullable[Integer](42)), 1) // Some
    assertEquals(mirror.ordinal(Option.fromNullable[Integer](null)), 0) // None
  }

  test("Option Mirror has correct MirroredLabel") {
    summon[Mirror.SumOf[Option[Integer]] { type MirroredLabel = "Option" }]
  }

  test("Option Mirror has correct MirroredElemLabels") {
    summon[
      Mirror.SumOf[Option[Integer]] {
        type MirroredElemLabels = ("None", "Some")
      },
    ]
  }

  test("Option Mirror has correct MirroredElemTypes") {
    summon[
      Mirror.SumOf[Option[Integer]] {
        type MirroredElemTypes = (arrow.core.None, arrow.core.Some[Integer])
      },
    ]
  }

  // ── Ior Mirror ─────────────────────────────────────────────

  test("Mirror.SumOf[Ior] is available") {
    val mirror = summon[Mirror.SumOf[Ior[String, Int]]]
    assert(mirror != null)
  }

  test("Ior Mirror ordinal") {
    val mirror = summon[Mirror.SumOf[Ior[String, Int]]]
    assertEquals(mirror.ordinal(IorLeft[String, Int]("x")), 1)
    assertEquals(mirror.ordinal(IorRight[String, Int](42)), 2)
  }

  test("Ior Mirror has correct MirroredLabel") {
    summon[Mirror.SumOf[Ior[String, Int]] { type MirroredLabel = "Ior" }]
  }

  test("Ior Mirror has correct MirroredElemLabels") {
    summon[
      Mirror.SumOf[Ior[String, Int]] {
        type MirroredElemLabels = ("Both", "Left", "Right")
      },
    ]
  }

  test("Ior Mirror has correct MirroredElemTypes") {
    summon[
      Mirror.SumOf[Ior[String, Int]] {
        type MirroredElemTypes = (Ior.Both[String, Int], Ior.Left[String], Ior.Right[Int])
      },
    ]
  }
