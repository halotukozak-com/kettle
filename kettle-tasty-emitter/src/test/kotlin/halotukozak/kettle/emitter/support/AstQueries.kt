package halotukozak.kettle.emitter.support

import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.Scala3TreePickler
import halotukozak.kettle.emitter.pickle.TastyFileWriter
import halotukozak.kettle.model.scala3.Scala3SourceUnit

/** Pickle [unit], then recover the name table through a real TASTY round trip. */
fun pickled(unit: Scala3SourceUnit): Pair<ByteArray, List<String>> {
    val names = NameTableWriter()
    val asts = Scala3TreePickler(names).pickle(unit)
    val layout = TastyDump.parse(TastyFileWriter.assemble(names, asts))
    return asts to layout.names
}
