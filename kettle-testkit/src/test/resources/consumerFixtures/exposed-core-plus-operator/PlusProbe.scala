package kettle.consumer.exposed
import org.jetbrains.exposed.v1.core.*
object Users extends Table("users"):
  val id = integer("id")
  val name = varchar("name", 50)
object PlusProbe:
  def run: String =
    val sum = Users.id + 1
    val co = sum.asInstanceOf[CustomOperator[?]]
    sum.getClass.getSimpleName + "|" + co.expr1.eq(Users.id)
