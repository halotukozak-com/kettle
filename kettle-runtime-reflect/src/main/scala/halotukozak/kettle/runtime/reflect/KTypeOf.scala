package halotukozak.kettle.runtime.reflect

import kotlin.jvm.internal.{Reflection, TypeReference}
import kotlin.reflect.{KType, KTypeProjection}
import scala.quoted.*

/**
 * Evidence that is a `kotlin.reflect.KType`: the one that kotlinc's `typeOf<T>()` produces for `T`.
 *
 * A nullable Kotlin type (`T?`) is derived for `T | Null` only when the consumer compiles with
 * `-Yexplicit-nulls`; without that flag the union collapses to `T` before the macro runs. Collections map to the
 * read-only Kotlin view.
 */
opaque type KTypeOf[T] <: KType = KType

object KTypeOf:
  extension [T](self: KTypeOf[T]) def value: KType = self

  def evidence[T](kType: KType): KTypeOf[T] = kType

  inline given kTypeOf[T]: KTypeOf[T] = ${ derive[T] }

  // The helpers below are called from the expanded macro. They are plain Scala functions so that the call sites in
  // a consumer compiled with -Yexplicit-nulls never see a Java method returning `X | Null`.

  def nullable(kType: KType): KType = new TypeReference(kType.getClassifier, kType.getArguments, true)

  def plain(cls: Class[?], arguments: List[KTypeProjection]): KType =
    if arguments.isEmpty then Reflection.typeOf(cls) else Reflection.typeOf(cls, arguments*)

  def nullablePlain(cls: Class[?], arguments: List[KTypeProjection]): KType =
    if arguments.isEmpty then Reflection.nullableTypeOf(cls) else Reflection.nullableTypeOf(cls, arguments*)

  def invariant(kType: KType): KTypeProjection = KTypeProjection.Companion.invariant(kType)

  def covariant(kType: KType): KTypeProjection = KTypeProjection.Companion.covariant(kType)

  def contravariant(kType: KType): KTypeProjection = KTypeProjection.Companion.contravariant(kType)

  def star: KTypeProjection = KTypeProjection.Companion.getSTAR()

  private val ScalaPrimitives =
    Set(
      "scala.Int",
      "scala.Long",
      "scala.Short",
      "scala.Byte",
      "scala.Char",
      "scala.Boolean",
      "scala.Double",
      "scala.Float",
    )

  private val ScalaTypesWithKotlinCounterpart = ScalaPrimitives ++ Set("scala.Array", "scala.Any", "scala.AnyRef")

  def derive[T: Type](using Quotes): Expr[KTypeOf[T]] = {
    import quotes.reflect.*

    val nullType = TypeRepr.of[Null]
    val nothingType = TypeRepr.of[Nothing]
    val anyType = TypeRepr.of[Any]

    def classLiteral(tpe: TypeRepr): Expr[Class[?]] =
      val erased = tpe match
        case AppliedType(constructor, _) if constructor.typeSymbol.fullName != "scala.Array" => constructor
        case _ => tpe
      Literal(ClassOfConstant(erased)).asExprOf[Class[?]]

    def requireKotlinCounterpart(tpe: TypeRepr): Unit =
      val name = tpe.typeSymbol.fullName
      if name.startsWith("scala.") && !ScalaTypesWithKotlinCounterpart(name) then
        report.errorAndAbort(s"KTypeOf: Scala-only type $name has no Kotlin counterpart")

    def projection(argument: TypeRepr): Expr[KTypeProjection] = argument match
      case TypeBounds(low, high) if low =:= nothingType && high =:= anyType => '{ KTypeOf.star }
      case TypeBounds(low, high) if low =:= nothingType => '{ KTypeOf.covariant(${ kType(high, false) }) }
      case TypeBounds(low, high) if high =:= anyType => '{ KTypeOf.contravariant(${ kType(low, false) }) }
      case TypeBounds(_, _) =>
        report.errorAndAbort(s"KTypeOf: bounded wildcard ${argument.show} has no Kotlin projection")
      case _ => '{ KTypeOf.invariant(${ kType(argument, false) }) }

    def build(cls: Expr[Class[?]], arguments: List[Expr[KTypeProjection]], isNullable: Boolean): Expr[KType] =
      val argumentList = Expr.ofList(arguments)
      if isNullable then '{ KTypeOf.nullablePlain($cls, $argumentList) } else '{ KTypeOf.plain($cls, $argumentList) }

    def kType(tpe: TypeRepr, isNullable: Boolean): Expr[KType] =
      val dealiased = tpe.dealias
      dealiased match
        case OrType(inner, right) if right =:= nullType => kType(inner, true)
        case OrType(left, inner) if left =:= nullType => kType(inner, true)
        case OrType(_, _) => report.errorAndAbort(s"KTypeOf: union ${dealiased.show} has no Kotlin type")
        case AppliedType(constructor, arguments) =>
          requireKotlinCounterpart(constructor)
          build(classLiteral(dealiased), arguments.map(projection), isNullable)
        case _ if dealiased.typeSymbol.isTypeParam || dealiased.typeSymbol.isAbstractType =>
          dealiased.asType match
            case '[abstractType] =>
              Expr.summon[KTypeOf[abstractType]] match
                case Some(evidence) =>
                  if isNullable then '{ KTypeOf.nullable($evidence.value) } else '{ $evidence.value }
                case None =>
                  report.errorAndAbort(s"KTypeOf: no KTypeOf given for abstract ${dealiased.show}")
        case _ =>
          requireKotlinCounterpart(dealiased)
          build(classLiteral(dealiased), Nil, isNullable)

    val derived = kType(TypeRepr.of[T], false)
    '{ KTypeOf.evidence[T]($derived) }
  }
