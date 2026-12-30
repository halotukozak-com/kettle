package kettle.consumer.ktor

import halotukozak.kettle.runtime.*
import io.ktor.client.statement.HttpStatement

import scala.concurrent.Future

// Compile-time reachability only: ktor-client-core ships no engine to run a request with.
object HttpStatementBodyProbe:
  def read(statement: HttpStatement): Future[String] =
    Future.fromSuspend[String](statement.body[String]())

  def run: String =
    val reader: HttpStatement => Future[String] = read
    "compiled"
