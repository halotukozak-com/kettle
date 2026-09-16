package kettle.vararg

/** SC1-shaped: a top-level vararg of a CONCRETE reference element type. Compiles to
 *  `EchoKt.echo([Ljava/lang/String;)I` with ACC_VARARGS. */
fun echo(vararg parts: String): Int = parts.size

/** SC2-shaped: a top-level vararg of a PARAMETRIZED element type. Compiles to
 *  `EchoKt.echoPairs([Lkotlin/Pair;)I` with ACC_VARARGS — generic arguments erased. */
fun echoPairs(vararg pairs: Pair<String, Int>): Int = pairs.size

/** Negative control: the SAME array type at the SAME position, but NOT vararg. Must stay callable
 *  with an explicit array argument and must NOT gain `T*` call syntax. */
fun countArray(parts: Array<String>): Int = parts.size

/** Negative control: no array anywhere. Must keep working byte-identically across this whole phase. */
fun plain(name: String): Int = name.length

/** A NON-LAST vararg (Kotlin permits it; Scala 3 does not). Plan 40-04 must REFUSE this shape with a
 *  located diagnostic rather than mis-emit it. */
fun leadingVararg(vararg parts: String, tail: Int): Int = parts.size + tail

/** The real http4k `routes(...)` collision shape: two same-named vararg overloads whose Seq-shaped
 *  facade descriptors collapse onto one. Compiles to `EchoKt.merge([Ljava/lang/String;)I` and
 *  `EchoKt.merge([Lkotlin/Pair;)I`. */
fun merge(vararg parts: String): Int = parts.size

fun merge(vararg pairs: Pair<String, Int>): Int = pairs.size * 10
