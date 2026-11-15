package kettle.consumer.resultrecv
import kettle.sample.receiver.*

object ResultReceivers {
  def run: String = {
    val a = ok(20).flatMapR(x => ok(x + 1)).toString
    val b = ok(5).describe()
    val c = ((n => n * 3): kotlin.jvm.functions.Function1[Int, Int]).asResult(4).toString
    val p = Peeker()
    val e = { import p.*; ok(2).peek() }
    List(a, b, c, e).mkString("|")
  }
}
