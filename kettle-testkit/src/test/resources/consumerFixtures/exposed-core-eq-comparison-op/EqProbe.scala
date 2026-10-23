package kettle.consumer.exposed
import org.jetbrains.exposed.v1.core.*
object Users extends Table("users"):
  val id = integer("id")
  val name = varchar("name", 50)
object EqProbe:
  def run: String =
    val op = Users.id eq 5
    val cmp = op.asInstanceOf[ComparisonOp]
    val param = cmp.expr2.asInstanceOf[QueryParameter[?]]
    op.getClass.getSimpleName + "|" + cmp.expr1.eq(Users.id) + "|" + param.value
