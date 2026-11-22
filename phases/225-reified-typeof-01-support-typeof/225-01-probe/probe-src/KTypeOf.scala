package kt

import scala.quoted.*
import kotlin.reflect.{KType, KTypeProjection}
import kotlin.jvm.internal.{Reflection, TypeReference}

final class KTypeOf[T](val value: KType)

object KTypeOf:
  def nullable(k: KType): KType = new TypeReference(k.getClassifier, k.getArguments, true)
  def plain(c: Class[?], args: List[KTypeProjection]): KType =
    if args.isEmpty then Reflection.typeOf(c) else Reflection.typeOf(c, args*)
  def nullablePlain(c: Class[?], args: List[KTypeProjection]): KType =
    if args.isEmpty then Reflection.nullableTypeOf(c) else Reflection.nullableTypeOf(c, args*)
  def invariant(k: KType): KTypeProjection = KTypeProjection.Companion.invariant(k)
  def covariant(k: KType): KTypeProjection = KTypeProjection.Companion.covariant(k)
  def contravariant(k: KType): KTypeProjection = KTypeProjection.Companion.contravariant(k)
  def star: KTypeProjection = KTypeProjection.Companion.getSTAR()

  inline given kTypeOf[T]: KTypeOf[T] = ${ impl[T] }

  private val Primitives = Set(
    "scala.Int", "scala.Long", "scala.Short", "scala.Byte", "scala.Char",
    "scala.Boolean", "scala.Double", "scala.Float"
  )

  def impl[T: Type](using Quotes): Expr[KTypeOf[T]] =
    import quotes.reflect.*

    val NullT = TypeRepr.of[Null]
    val NothingT = TypeRepr.of[Nothing]
    val AnyT = TypeRepr.of[Any]

    def classOfExpr(t: TypeRepr): Expr[Class[?]] =
      val c = t match
        case AppliedType(tycon, _) if tycon.typeSymbol.fullName != "scala.Array" => tycon
        case _ => t
      Literal(ClassOfConstant(c)).asExprOf[Class[?]]

    def projection(arg: TypeRepr): Expr[KTypeProjection] = arg match
      case TypeBounds(lo, hi) if lo =:= NothingT && hi =:= AnyT => '{ KTypeOf.star }
      case TypeBounds(lo, hi) if lo =:= NothingT => '{ KTypeOf.covariant(${ go(hi, false) }) }
      case TypeBounds(lo, hi) if hi =:= AnyT => '{ KTypeOf.contravariant(${ go(lo, false) }) }
      case TypeBounds(_, _) => report.errorAndAbort(s"KTypeOf: bounded wildcard ${arg.show} has no Kotlin projection")
      case _ => '{ KTypeOf.invariant(${ go(arg, false) }) }

    def go(t0: TypeRepr, nullable: Boolean): Expr[KType] =
      val t = t0.dealias
      t match
        case OrType(a, b) if b =:= NullT => go(a, true)
        case OrType(a, b) if a =:= NullT => go(b, true)
        case OrType(_, _) => report.errorAndAbort(s"KTypeOf: union ${t.show} has no Kotlin type")
        case AppliedType(tycon, args) =>
          checkClass(tycon)
          build(classOfExpr(t), args.map(projection), nullable)
        case _ if t.typeSymbol.isTypeParam || t.typeSymbol.isAbstractType =>
          t.asType match
            case '[x] =>
              Expr.summon[KTypeOf[x]] match
                case Some(e) => if nullable then '{ KTypeOf.nullable($e.value) } else '{ $e.value }
                case None => report.errorAndAbort(s"KTypeOf: no KTypeOf given for abstract ${t.show}")
        case _ =>
          checkClass(t)
          build(classOfExpr(t), Nil, nullable)

    def checkClass(t: TypeRepr): Unit =
      val fn = t.typeSymbol.fullName
      if fn.startsWith("scala.") && !Primitives(fn) && fn != "scala.Array" && fn != "scala.Any" && fn != "scala.AnyRef" then
        report.errorAndAbort(s"KTypeOf: Scala-only type $fn has no Kotlin counterpart")

    def build(cls: Expr[Class[?]], ps: List[Expr[KTypeProjection]], nullable: Boolean): Expr[KType] =
      val args = Expr.ofList(ps)
      if nullable then '{ KTypeOf.nullablePlain($cls, $args) } else '{ KTypeOf.plain($cls, $args) }

    val res = go(TypeRepr.of[T], false)
    '{ new KTypeOf[T]($res) }
