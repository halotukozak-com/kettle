package kettle.consumer

import kettle.sample.A

object Use {
  def run: String =
    new A.B.C(2).cc().toString + "|" + A.B.C.D.d.toString + "|" + A.B.C.E.values.map(_.toString).mkString(",")
}
