package kettle.consumer.internalsetter

import kettle.sample.*

object Consumer:
  def run: String =
    val record = new Record(7)
    record.attach(new Database("jdbc:h2"))
    s"${record.id}|${record.database.url}|${record.owner}"
