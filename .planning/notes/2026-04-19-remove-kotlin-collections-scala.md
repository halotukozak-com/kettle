---
date: "2026-04-19 13:30"
promoted: false
---

remove Kotlin collections ↔ Scala collections givens from runtime/conversions.scala (lines 44-66 + .toScala extensions 130-136) — they duplicate scala.jdk.CollectionConverters.asScala/asJava; ~86 usages across 14 example/test files need import scala.jdk.CollectionConverters.* added
