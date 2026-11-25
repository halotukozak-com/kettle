package halotukozak.kettle.runtime.reflect

import kotlin.jvm.JvmClassMappingKt
import kotlin.jvm.internal.Reflection
import kotlin.reflect.{KClass, KType, KTypeProjection}

import scala.annotation.tailrec
import scala.jdk.CollectionConverters.*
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
  inline given kTypeOf[T]: KTypeOf[T] = ${ derive[T] }

  /**
   * The nullable form of `kType`, built from its class and arguments the way kotlinc compiles `typeOf<X?>()`, so it
   * equals that value whether or not kotlin-reflect is on the class path. A type that is already nullable stays
   * equal to itself.
   */
  private[reflect] def nullable(kType: KType): KType =
    val cls = JvmClassMappingKt.getJavaClass(kType.getClassifier.asInstanceOf[KClass[?]])
    nullablePlain(cls, kType.getArguments.asScala.toList)

  private def plain(cls: Class[?], arguments: List[KTypeProjection]): KType =
    if arguments.isEmpty then Reflection.typeOf(cls) else Reflection.typeOf(cls, arguments*)

  private def nullablePlain(cls: Class[?], arguments: List[KTypeProjection]): KType =
    if arguments.isEmpty then Reflection.nullableTypeOf(cls) else Reflection.nullableTypeOf(cls, arguments*)

  private def invariant(kType: KType): KTypeProjection = KTypeProjection.Companion.invariant(kType)

  private def covariant(kType: KType): KTypeProjection = KTypeProjection.Companion.covariant(kType)

  private def contravariant(kType: KType): KTypeProjection = KTypeProjection.Companion.contravariant(kType)

  private def star: KTypeProjection = KTypeProjection.Companion.getSTAR

  def derive[T: Type](using Quotes): Expr[KTypeOf[T]] = {
    import quotes.reflect.*

    val nullType = defn.NullClass.typeRef
    val nothingType = defn.NothingClass.typeRef
    val anyType = defn.AnyClass.typeRef

    val scalaPrimitives = Set(
      defn.IntClass,
      defn.LongClass,
      defn.ShortClass,
      defn.ByteClass,
      defn.CharClass,
      defn.BooleanClass,
      defn.DoubleClass,
      defn.FloatClass,
    )
    val scalaTypesWithKotlinCounterpart = scalaPrimitives ++ Set(defn.ArrayClass, defn.AnyClass, defn.ObjectClass)

    def classLiteral(tpe: TypeRepr): Expr[Class[?]] =
      val erased = tpe match
        case AppliedType(constructor, _) if constructor.typeSymbol != defn.ArrayClass => constructor
        case _ => tpe
      Literal(ClassOfConstant(erased)).asExprOf[Class[?]]

    def requireKotlinCounterpart(tpe: TypeRepr): Unit =
      val symbol = tpe.dealias.typeSymbol
      val name = symbol.fullName
      if name.startsWith("scala.") && !scalaTypesWithKotlinCounterpart(symbol) then
        report.errorAndAbort(s"KTypeOf: Scala-only type $name has no Kotlin counterpart")

    def projection(argument: TypeRepr): Expr[KTypeProjection] = argument match
      case TypeBounds(low, high) if low =:= nothingType && high =:= anyType => '{ star }
      case TypeBounds(low, high) if low =:= nothingType => '{ covariant(${ kType(high, false) }) }
      case TypeBounds(low, high) if high =:= anyType => '{ contravariant(${ kType(low, false) }) }
      case TypeBounds(_, _) =>
        report.errorAndAbort(s"KTypeOf: bounded wildcard ${argument.show} has no Kotlin projection")
      case _ => '{ invariant(${ kType(argument, false) }) }

    def build(cls: Expr[Class[?]], arguments: List[Expr[KTypeProjection]], isNullable: Boolean): Expr[KType] =
      val argumentList = Expr.ofList(arguments)
      if isNullable then '{ nullablePlain($cls, $argumentList) } else '{ plain($cls, $argumentList) }

    @tailrec def kType(tpe: TypeRepr, isNullable: Boolean): Expr[KType] = tpe.dealias match {
      case OrType(inner, right) if right =:= nullType => kType(inner, true)
      case OrType(left, inner) if left =:= nullType => kType(inner, true)
      case or @ OrType(_, _) => report.errorAndAbort(s"KTypeOf: union ${or.show} has no Kotlin type")
      case and @ AndType(_, _) => report.errorAndAbort(s"KTypeOf: intersection ${and.show} has no Kotlin type")
      case primitiveArray @ AppliedType(constructor, List(element))
          if constructor.typeSymbol == defn.ArrayClass && scalaPrimitives(element.dealias.typeSymbol) =>
        build(classLiteral(primitiveArray), Nil, isNullable)
      case applied @ AppliedType(constructor, arguments) =>
        requireKotlinCounterpart(constructor)
        build(classLiteral(applied), arguments.map(projection), isNullable)
      case abstractTpe if abstractTpe.typeSymbol.isTypeParam || abstractTpe.typeSymbol.isAbstractType =>
        abstractTpe.asType match
          case '[abstractType] =>
            val evidence = Expr
              .summon[KTypeOf[abstractType]]
              .getOrElse(report.errorAndAbort(s"KTypeOf: no KTypeOf given for abstract ${abstractTpe.show}"))

            if isNullable then '{ nullable($evidence) } else '{ $evidence: KType }
      case other =>
        requireKotlinCounterpart(other)
        build(classLiteral(other), Nil, isNullable)
    }

    kType(TypeRepr.of[T], false)
  }
