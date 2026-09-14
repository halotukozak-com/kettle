package com.example.features

// Extended Fidelity table: VALCLASS-01 (`@JvmInline value class` over a primitive AND over String --
// erase-everywhere, the value-class name never reaches emitted TASTY) and VALCLASS-02 (`UInt`/`ULong`/
// `UByte`/`UShort` ride the same erase + mangled-name-forwarder mechanism unchanged -- the RAW round-trip
// value only, not unsigned-correct arithmetic semantics).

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
