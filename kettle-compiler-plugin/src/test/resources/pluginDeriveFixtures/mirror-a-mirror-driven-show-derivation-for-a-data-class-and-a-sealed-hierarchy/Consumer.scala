package kettle.consumer.mirror
import kettle.sample.{Point, Shape, Circle, Square}
import scala.deriving.Mirror
import scala.compiletime.{constValue, constValueTuple, erasedValue, summonFrom, summonInline}

trait Show[T]:
  def show(t: T): String

extension [T](t: T) def show(using s: Show[T]): String = s.show(t)

object Show:
  given Show[Int] = (t: Int) => t.toString
  given Show[Double] = (t: Double) => t.toString

  // Uses the Show[T] in scope when there is one, and derives it otherwise, so the children of a sealed
  // type need no given of their own.
  inline def showFor[T]: Show[T] =
    summonFrom:
      case existing: Show[T] => existing
      case _                 => derived[T](using summonInline[Mirror.Of[T]])

  inline def summonAll[T <: Tuple]: List[Show[?]] =
    inline erasedValue[T] match
      case _: EmptyTuple => Nil
      case _: (t *: ts)  => showFor[t] :: summonAll[ts]

  inline def derived[T](using m: Mirror.Of[T]): Show[T] =
    val shows = summonAll[m.MirroredElemTypes]
    inline m match
      case _: Mirror.ProductOf[T] =>
        val label = constValue[m.MirroredLabel]
        val names = constValueTuple[m.MirroredElemLabels].productIterator.map(_.toString).toList
        (t: T) =>
          names
            .zip(t.asInstanceOf[Product].productIterator.toList)
            .zip(shows)
            .map { case ((n, v), s) => n + "=" + s.asInstanceOf[Show[Any]].show(v) }
            .mkString(label + "(", ",", ")")
      case s: Mirror.SumOf[T] =>
        (t: T) => shows(s.ordinal(t)).asInstanceOf[Show[Any]].show(t)

object ShowDemo:
  def run: Unit =
    given Show[Point] = Show.derived
    given Show[Shape] = Show.derived

    val shapes: List[Shape] = List(Circle(1.5), Square(2.0))
    println(Point(3, 4).show)
    shapes.foreach(shape => println(shape.show))
