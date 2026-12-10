package kettle.consumer.ktorm

import org.ktorm.schema.Table
import org.ktorm.schema.int
import org.ktorm.schema.varchar

object Users extends Table[Nothing]("users"):
  val id = this.int("id")
  val name = this.varchar("name")

object TableProbe:
  def run: String =
    s"${Users.tableName}|${Users.columns.size}"
