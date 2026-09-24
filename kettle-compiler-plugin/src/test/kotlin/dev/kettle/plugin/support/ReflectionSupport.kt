package dev.kettle.plugin.support

inline fun <reified T> classOf(): Class<T> = T::class.java

inline fun <reified T : Any> primitiveClassOf(): Class<T> = T::class.javaPrimitiveType!!
