package kettle.sample

inline fun <T : Comparable<T>, reified R : Any> T.tag(p: Int): String = "$this:$p:${(this as Any) is R}"

inline fun <reified R : Any, T : Comparable<T>> T.tagFirst(p: Int): String = "$this:$p:${(this as Any) is R}"

inline fun <T : Comparable<R>, reified R : Any> T.cmpTo(other: R): String = "$this:${(other as Any) is R}"
