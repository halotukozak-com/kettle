package kettle.sample

inline fun <reified A, reified B> pairUp(a: A, b: B): String = "$a/$b"
