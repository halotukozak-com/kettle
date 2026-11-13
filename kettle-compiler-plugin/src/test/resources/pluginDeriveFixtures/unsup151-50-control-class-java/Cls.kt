package kettle.sample

inline fun <reified T> clsOf(): Class<T> = T::class.java
