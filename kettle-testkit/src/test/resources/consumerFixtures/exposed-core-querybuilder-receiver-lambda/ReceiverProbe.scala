package kettle.consumer.exposed
import org.jetbrains.exposed.v1.core.*
object ReceiverProbe:
  def run: String =
    val qb = new QueryBuilder(false)
    qb.invoke(b => { b.append("users.id"); kotlin.Unit.INSTANCE })
    qb.toString
