// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A table is declared with typed columns, and its name and columns are
// read back.
import org.ktorm.schema.*

class Users extends Table[Nothing]("t_user", null, null, null, null):
  val id = this.int("id")
  val name = this.varchar("name")

@main def use(): Unit =
  val users = new Users()
  assert(users.tableName == "t_user")
  assert(users.columns.size() == 2)
  assert(users.id.name == "id")
  assert(users.name.name == "name")
  println("ktorm-core: ok")
