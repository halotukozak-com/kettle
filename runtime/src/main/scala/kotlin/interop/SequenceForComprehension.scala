package kotlin.interop

// For-comprehension support for kotlin.sequences.Sequence[T]:
// enables `for x <- seq yield f(x)`, `for x <- seq if p(x) yield x`, nested flatMap, and foreach.
extension [T](self: kotlin.sequences.Sequence[T])

  def map[U](f: T => U): kotlin.sequences.Sequence[U] =
    () =>
      new java.util.Iterator[U]:
        private val it = self.iterator()

        def hasNext: Boolean = it.hasNext

        def next(): U = f(it.next())

  def flatMap[U](f: T => kotlin.sequences.Sequence[U]): kotlin.sequences.Sequence[U] =
    () =>
      new java.util.Iterator[U]:
        private val outer = self.iterator()
        private var inner: java.util.Iterator[U] = java.util.Collections.emptyIterator()

        def hasNext: Boolean =
          while !inner.hasNext && outer.hasNext do inner = f(outer.next()).iterator()
          inner.hasNext

        def next(): U =
          if !hasNext then throw new NoSuchElementException()
          inner.next()

  def filter(p: T => Boolean): kotlin.sequences.Sequence[T] = withFilter(p)

  def withFilter(p: T => Boolean): kotlin.sequences.Sequence[T] =
    () =>
      new java.util.Iterator[T]:
        private val it = self.iterator()
        private var nextElem: T = scala.compiletime.uninitialized
        private var hasNextElem: Boolean = false

        private def advance(): Unit =
          while it.hasNext && !hasNextElem do
            val e = it.next()
            if p(e) then
              nextElem = e
              hasNextElem = true

        def hasNext: Boolean =
          advance()
          hasNextElem

        def next(): T =
          advance()
          if !hasNextElem then throw new NoSuchElementException()
          hasNextElem = false
          nextElem

  def foreach(f: T => Unit): Unit =
    val it = self.iterator()
    while it.hasNext do f(it.next())
