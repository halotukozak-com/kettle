package kettle.consumer.kxci
import kotlinx.collections.immutable.mutate
object MutateProbe:
  def run: String =
    val base2 = kotlinx.collections.immutable.persistentListOf("a", "b")
    val mutated = base2.mutate((it: java.util.List[String]) => {
      it.add("c")
      it.remove(0)
      kotlin.Unit.INSTANCE
    })
    base2.toString() + "|" + mutated.toString()
