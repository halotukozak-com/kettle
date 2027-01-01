package halotukozak.kettle.runtime.reflect

import java.lang.reflect.{GenericArrayType, ParameterizedType, Type}

/** What a derived reified function reads back from the object its `inline` face created at the call site. */
object CapturedTypes:
  /** The erasure of the type argument of `captured`'s generic superclass, which is `T::class.java` in Kotlin. */
  def rawClass(captured: AnyRef): Class[?] =
    def erase(tpe: Type): Class[?] = tpe match
      case cls: Class[?] => cls
      case parameterized: ParameterizedType => erase(parameterized.getRawType)
      case array: GenericArrayType => erase(array.getGenericComponentType).arrayType
      case other => throw IllegalStateException(s"kettle: no class for the captured type ${other.toString}")
    captured.getClass.getGenericSuperclass match
      case superclass: ParameterizedType => erase(superclass.getActualTypeArguments.head)
      case other => throw IllegalStateException(s"kettle: ${other.toString} captures no type")
