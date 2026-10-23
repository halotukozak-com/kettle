package kettle.consumer.exposed
import org.jetbrains.exposed.v1.core.*
object Users extends Table("users"):
  val id = integer("id")
  val name = varchar("name", 50)
object TableProbe:
  def run: String =
    val colType = Users.name.columnType.asInstanceOf[VarCharColumnType]
    Users.tableName + "|" + Users.id.name + "|" + colType.colLength
