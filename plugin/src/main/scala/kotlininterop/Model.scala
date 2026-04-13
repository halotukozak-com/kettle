package kotlininterop

/** A type parameter like `T : Comparable<T>` */
case class KotlinTypeParam(
  id: Int,
  name: String,
  variance: TypeVariance = TypeVariance.Invariant,
  upperBounds: List[KotlinType] = Nil, // e.g. Comparable<T>
  isReified: Boolean = false,
)

case class KotlinExtensionFunction(
  name: String,
  receiverType: KotlinType,
  returnType: KotlinType,
  parameters: List[KotlinParam],
  containingClass: String,
  facadeClass: Option[String],
  isOperator: Boolean = false,
  isInfix: Boolean = false,
  isInline: Boolean = false,
  typeParameters: List[KotlinTypeParam] = Nil,
  isDeprecated: Boolean = false, // populated by MetadataReader from kotlin/Deprecated annotation
  deprecationMessage: Option[String] = None, // verbatim @Deprecated.message; "Deprecated in Kotlin" when absent
):
  def targetClass: String = facadeClass.getOrElse(containingClass)

case class KotlinParam(
  name: String,
  paramType: KotlinType,
  hasDefault: Boolean = false,
  isVararg: Boolean = false,
  varargElementType: Option[KotlinType] = None, // e.g. Char for char... vararg
)

case class KotlinType(
  className: String, // e.g. "kotlin/String"
  arguments: List[KotlinTypeArg] = Nil,
  isNullable: Boolean = false,
  isExtensionFunctionType: Boolean = false, // T.() -> R  =>  T ?=> R
):
  /** For extension function types like T.() -> R, the receiver type is the first argument */
  def receiverType: Option[KotlinType] =
    if isExtensionFunctionType && arguments.nonEmpty then arguments.head.argType
    else None

  /** For function types, the return type is the last argument */
  def functionReturnType: Option[KotlinType] =
    if isFunctionType && arguments.nonEmpty then arguments.last.argType
    else None

  /** Parameter types (excluding receiver for extension functions, excluding return type) */
  def functionParamTypes: List[KotlinType] =
    if !isFunctionType then Nil
    else
      val start = if isExtensionFunctionType then 1 else 0
      val end = arguments.size - 1 // exclude return type
      arguments.slice(start, end).flatMap(_.argType)

  def isFunctionType: Boolean =
    className.startsWith("kotlin/Function")

case class KotlinTopLevelFunction(
  name: String,
  returnType: KotlinType,
  parameters: List[KotlinParam],
  containingClass: String,
  facadeClass: Option[String],
  isInline: Boolean = false,
  typeParameters: List[KotlinTypeParam] = Nil,
):
  def targetClass: String = facadeClass.getOrElse(containingClass)

case class KotlinExtensionProperty(
  name: String,
  receiverType: KotlinType,
  returnType: KotlinType,
  isVar: Boolean, // val vs var
  containingClass: String,
  facadeClass: Option[String],
):
  def targetClass: String = containingClass

case class KotlinTypeArg(
  argType: Option[KotlinType], // None for star projection
  variance: TypeVariance = TypeVariance.Invariant,
)

enum TypeVariance:
  case Invariant, In, Out

case class InlineClassInfo(
  className: String, // JVM name: "kotlin/time/Duration"
  underlyingPropertyName: String, // "rawValue"
  underlyingType: KotlinType, // KotlinType("kotlin/Long")
  typeParams: List[String] = Nil, // empty for non-generic inline classes
)
