package halotukozak.kettle.emitter.support

import halotukozak.kettle.emitter.TastyEmitter
import halotukozak.kettle.emitter.stdlib.StdlibSymbols
import halotukozak.kettle.testkit.ScalaOracle

/** The WHOLE oracle classpath: on 3.3.8 the stdlib spans scala3-library_3 + scala-library 2.13, and on
 *  3.8.4 scala3-library_3 is an empty shim backed by org.scala-lang:scala-library. */
internal fun openStdlib(): StdlibSymbols = StdlibSymbols.open(ScalaOracle.classpathEntries)

internal fun openEmitter(): TastyEmitter = TastyEmitter(openStdlib())
