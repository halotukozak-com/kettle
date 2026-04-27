---
date: "2026-04-27 18:10"
promoted: false
---

Replace 12 try/finally x.close() sites with scala.util.Using.resource — InputStream + JarFile resource management in MetadataReader.scala:53,56; InlineDecompiler.scala:92,94; BytecodeVerifier.scala:59,61; DataClassGenerator.scala:42,45; GeneratorMain.scala:267; SealedClassGenerator.scala:44,63,87. Using.resource handles suppressed exceptions via Java try-with-resources semantics; current finally block swallows close() exception if body already threw. v2.4 cleanup bundle (with classNameMap rule + Integer.valueOf removal). User flagged 2026-04-27 post-v2.3 audit.
