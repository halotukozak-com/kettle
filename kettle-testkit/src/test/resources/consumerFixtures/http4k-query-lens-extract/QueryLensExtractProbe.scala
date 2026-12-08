package kettle.consumer.http4k

import org.http4k.core.{Method, Request}
import org.http4k.lens.{LensFailure, Query}

object QueryLensExtractProbe {
  def go(): String = {
    val name = Query.required("name")
    val present = name.extract(Request(Method.GET, "/greet?name=kettle", "HTTP/1.1"))
    val missing =
      try name.extract(Request(Method.GET, "/greet", "HTTP/1.1")).toString
      catch { case e: LensFailure => "LensFailure" }
    s"$present|$missing"
  }
}
