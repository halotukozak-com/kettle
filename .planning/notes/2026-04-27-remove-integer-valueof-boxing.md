---
date: "2026-04-27 18:05"
promoted: false
---

Remove unnecessary Integer.valueOf / Long.valueOf boxing ceremony in plugin metadata visitors (MetadataReader.scala:120,126; DataClassGenerator.scala:168,174; SealedClassGenerator.scala:233,284,290 — 7 sites) and verbose asInstanceOf[java.lang.Long].longValue() patterns in runtime/.../ulr/ULongRangeSyntax.scala (~18 sites). Scala 3 auto-boxes Int→java.lang.Integer at expected-type position and auto-unboxes java.lang.Long→Long on cast. v2.4 cleanup. User flagged 2026-04-27 during v2.3 audit.
