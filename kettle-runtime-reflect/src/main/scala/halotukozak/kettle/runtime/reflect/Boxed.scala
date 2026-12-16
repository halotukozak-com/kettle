package halotukozak.kettle.runtime.reflect

import scala.quoted.*

/** Names, in its type argument, the type a Java generic signature has to spell for `T`. */
final class Boxed[T]

object Boxed:
  /**
   * A `Boxed[B]`, where `B` is `T` with every primitive type argument replaced by its Java box, which a generic
   * signature can name (`List[Int]` as `List[Integer]`, not `List[Object]`). Fails to compile when `T` mentions an
   * abstract type, which no signature can name.
   */
  transparent inline def of[T]: Any = ${ ofImpl[T] }

  def ofImpl[T: Type](using Quotes): Expr[Any] =
    import quotes.reflect.*
    def boxed(tpe: TypeRepr): TypeRepr =
      val dealiased = tpe.dealias
      val symbol = dealiased.typeSymbol
      if symbol == defn.BooleanClass then TypeRepr.of[java.lang.Boolean]
      else if symbol == defn.ByteClass then TypeRepr.of[java.lang.Byte]
      else if symbol == defn.ShortClass then TypeRepr.of[java.lang.Short]
      else if symbol == defn.CharClass then TypeRepr.of[java.lang.Character]
      else if symbol == defn.IntClass then TypeRepr.of[java.lang.Integer]
      else if symbol == defn.LongClass then TypeRepr.of[java.lang.Long]
      else if symbol == defn.FloatClass then TypeRepr.of[java.lang.Float]
      else if symbol == defn.DoubleClass then TypeRepr.of[java.lang.Double]
      else
        dealiased match
          // An array of a primitive is its own JVM class, so its element type stays.
          case AppliedType(constructor, arguments) if constructor.typeSymbol != defn.ArrayClass =>
            constructor.appliedTo(arguments.map {
              case bounds: TypeBounds => bounds
              case argument => boxed(argument)
            })
          case reference: TypeRef if !reference.typeSymbol.isClassDef && !reference.isOpaqueAlias =>
            report.errorAndAbort(s"kettle: cannot capture the abstract type ${reference.show}; use a concrete type or make the caller inline")
          case reference: ParamRef => report.errorAndAbort(s"kettle: cannot capture the abstract type ${reference.show}")
          case other => other
    boxed(TypeRepr.of[T]).asType match
      case '[b] => '{ new Boxed[b] }
