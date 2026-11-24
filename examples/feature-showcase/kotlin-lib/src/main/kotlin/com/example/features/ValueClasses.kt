package com.example.features

// `@JvmInline value class` over a primitive AND over String keeps its own Scala type at direct non-null
// positions. `UInt`/`ULong`/`UByte`/`UShort` do too; Scala cannot construct them, so the `...Of` helpers
// build one from text.

@JvmInline value class Meters(val v: Double)

fun stretch(m: Meters): Meters = Meters(m.v * 2.0)

fun raw(m: Meters): Double = m.v

@JvmInline value class Name(val s: String)

fun greetName(n: Name): Name = Name("hi " + n.s)

fun nameOf(n: Name): String = n.s

fun addU(a: UInt, b: UInt): UInt = a + b

fun wideU(a: ULong, b: ULong): ULong = a + b

fun byteU(a: UByte): UByte = a

fun shortU(a: UShort): UShort = a

fun uintOf(text: String): UInt = text.toUInt()

fun ulongOf(text: String): ULong = text.toULong()

fun ubyteOf(text: String): UByte = text.toUByte()

fun ushortOf(text: String): UShort = text.toUShort()
