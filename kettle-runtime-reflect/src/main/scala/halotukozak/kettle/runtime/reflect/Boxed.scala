package halotukozak.kettle.runtime.reflect

import scala.quoted.*

/**
 * Names, in its type argument, the type a Java generic signature has to spell for `T`. It has no instances: only
 * the static type of [[Boxed.of]] is read, by an `inline match`.
 */
sealed trait Boxed[T]

object Boxed:
  /**
   * An erased `Boxed[B]`, to be the scrutinee of an `inline match`, where `B` is `T` with every primitive type
   * argument and wildcard bound replaced by its Java box, which a generic signature can name (`List[Int]` as
   * `List[Integer]`, not `List[Object]`). Fails to compile when `T` mentions a type that no signature can name, which
   * would be written as `Object`: an abstract type, an opaque type, a union other than `X | Null`, an intersection,
   * a match type that does not reduce or a type lambda.
   */
  transparent inline def of[T]: Any = ${ ofImpl[T] }

  def ofImpl[T: Type](using Quotes): Expr[Any] = {
    import quotes.reflect.*

    val boxes = Map(
      defn.BooleanClass -> TypeRepr.of[java.lang.Boolean],
      defn.ByteClass -> TypeRepr.of[java.lang.Byte],
      defn.ShortClass -> TypeRepr.of[java.lang.Short],
      defn.CharClass -> TypeRepr.of[java.lang.Character],
      defn.IntClass -> TypeRepr.of[java.lang.Integer],
      defn.LongClass -> TypeRepr.of[java.lang.Long],
      defn.FloatClass -> TypeRepr.of[java.lang.Float],
      defn.DoubleClass -> TypeRepr.of[java.lang.Double],
    )
    val nullType = defn.NullClass.typeRef

    def refuse(reason: String): Nothing = report.errorAndAbort(s"kettle: cannot capture $reason")

    def boxed(tpe: TypeRepr): TypeRepr =
      val dealiased = tpe.dealias
      boxes.getOrElse(dealiased.typeSymbol, structural(dealiased))

    def structural(tpe: TypeRepr): TypeRepr = tpe match
      case AppliedType(array, List(element)) if array.typeSymbol == defn.ArrayClass =>
        array.appliedTo(arrayElement(element))
      case AppliedType(constructor, arguments) => boxed(constructor).appliedTo(arguments.map(boxed))
      case TypeBounds(low, high) => TypeBounds(boxed(low), boxed(high))
      case OrType(left, right) if right =:= nullType => OrType(boxed(left), right)
      case OrType(left, right) if left =:= nullType => OrType(left, boxed(right))
      case union: OrType => refuse(s"the union ${union.show}, which has no class of its own")
      case intersection: AndType =>
        refuse(s"the intersection ${intersection.show}, which has no class of its own")
      case AnnotatedType(underlying, _) => boxed(underlying)
      case Refinement(parent, _, _) => boxed(parent)
      case constant: ConstantType => boxed(constant.widen)
      case lambda: TypeLambda => unwrapped(lambda)
      case matched: MatchType => refuse(s"the match type ${matched.show}, which does not reduce")
      case parameter: ParamRef => refuse(s"the abstract type ${parameter.show}")
      case reference: TypeRef if reference.isOpaqueAlias =>
        refuse(s"the opaque type ${reference.show}, which has no class of its own; use a class or a value class")
      case reference: TypeRef if !reference.typeSymbol.isClassDef =>
        refuse(s"the abstract type ${reference.show}; use a concrete type or make the caller inline")
      case other => other

    // An array of a primitive is its own JVM class, so a primitive element stays.
    def arrayElement(element: TypeRepr): TypeRepr =
      if boxes.contains(element.dealias.typeSymbol) then element else boxed(element)

    // A higher-kinded argument can arrive as the eta expansion of a class (`[A] =>> List[A]`), which is the class.
    def unwrapped(lambda: TypeLambda): TypeRepr = lambda.resType match
      case AppliedType(constructor, arguments) if arguments == lambda.paramNames.indices.toList.map(lambda.param) =>
        boxed(constructor)
      case _ => refuse(s"the type lambda ${lambda.show}")

    boxed(TypeRepr.of[T]).asType match
      case '[b] => '{ scala.compiletime.erasedValue[Boxed[b]] }
  }
