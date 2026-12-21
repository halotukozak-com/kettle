# Spike: kotlin.time.Duration as a Scala AnyVal (not for merge)

- Lib.kt: Kotlin functions taking/returning Duration directly and in List<Duration>.
- Duration.scala, Lib.scala: hand-written stand-in for the emitted TASTy (`class Duration(val rawValue: Long) extends AnyVal`).
- Fwd.java: ASM rewrite. `duration` makes Kotlin's private `Duration(J)` constructor public and adds `rawValue()J`;
  `module` rewrites the Scala companion/module methods into forwarders to the Kotlin mangled statics.
- Use.scala: Scala caller; prints `plus=10000 twice=10000 total=15000 doubled=20000 ...` on Scala 3.9.0 and 3.3.9.
