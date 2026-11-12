package spike

object ScalaInline:
  inline def isA[T](x: Any): Boolean = x.isInstanceOf[T]
