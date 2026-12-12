package kettle.consumer.exposed

import org.jetbrains.exposed.v1.core.*

object Accounts extends Table("accounts"):
  val id = integer("id")
  val owner = varchar("owner", 40).nullable()

object OpProbe:
  def run: String =
    Accounts.owner.isNull().getClass.getSimpleName
