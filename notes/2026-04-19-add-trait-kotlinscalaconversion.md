---
date: "2026-04-19 13:31"
promoted: false
---

add trait KotlinScalaConversion[Scala, Kotlin] with extension (k: Kotlin) def toScala: Scala and extension (s: Scala) def toKotlin: Kotlin — unified bidirectional conversion typeclass. Likely companion derives Conversion[S,K] + Conversion[K,S] from a single instance so both `val x: Scala = k` and `k.toScala` call sites work from one declaration. Migrate Pair/Triple/Function/Sequence/Range from current 4-way scatter.
