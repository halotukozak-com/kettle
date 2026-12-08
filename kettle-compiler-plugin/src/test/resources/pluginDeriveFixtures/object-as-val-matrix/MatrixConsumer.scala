package kettle.consumer.objval

import kettle.sample.*

class ScalaSource extends Source:
  def pick(r: Loud.type): String = "scala-" + r.volume()
  def give(): Loud.type = Loud

object MatrixConsumer:
  private def row(name: String)(value: => Any): Unit =
    try println(s"$name: $value")
    catch
      case e: Exception => println(s"$name: THREW $e")
      case e: LinkageError => println(s"$name: THREW $e")

  private def maybe(m: Maybe): String = m match
    case Maybe.Empty => "case-empty"
    case Maybe.Full(v) => s"case-full $v"

  private def opt(o: Opt[Int]): String = o match
    case Nada => "case-none"
    case Some(v) => s"case-some $v"

  private def takes(l: Loud.type): Int = l.volume()

  def run(): Unit =
    val top = Marker
    row("1 identity")(isMarker(top))
    row("2 when")(describe(Maybe.Empty) + " " + isEmptyRef(Maybe.Empty))
    row("3 generic")(fold[Int](Nada))
    row("4 interface")(callNamed(Impl) + " " + isImpl(Impl))
    row("5 base")(showBase(Derived))
    row("6 data")(datum(Datum) + " " + Datum)
    row("7 override")(callFromKotlin(new ScalaSource))
    row("8 kotlin-impl")(callFromKotlin(new KotlinSource) + " " + new KotlinSource().pick(Loud) + " " + (new KotlinSource().give() eq Loud))
    row("9 fun")(Members.twice(4))
    row("9 default")(Members.withDefault())
    row("9 vararg")(Members.sum(1, 2, 3))
    row("9 val")(Members.label)
    row("9 var") { Members.counter = 9; s"${Members.counter} ${Members.readCounter()}" }
    row("9 jvmfield") { Members.field = 4; Members.field }
    row("9 const")(Members.LIMIT)
    row("9 jvmstatic")(Statics.st())
    row("9 type")(takes(Loud))
    row("9 match")(maybe(Maybe.Empty) + " " + maybe(new Maybe.Full(2)) + " " + opt(Nada) + " " + opt(new Some(1)))
    row("10 companion")(callNamed(Owner.Companion) + " " + isOwnerCompanion(Owner.Companion))
    row("10 named")(callNamed(Factory.Fac) + " " + isFac(Factory.Fac))
    row("10 bare companion")(isOwnerCompanion(Owner) + " " + isFac(Factory))
    row("11 names")(pureNames())
    row("11 sameClass")(sameClass(Marker))
    row("11 objectInstance")(reflectObjectInstance())
    row("11 sealedSubclasses")(reflectSealed())
    row("11 serialization")(serialize(Ser))
    row("11 serialization-kotlin")(serializeFromKotlin())
