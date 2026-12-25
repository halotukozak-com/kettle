// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A table is declared with typed columns, and its name and columns are
// read back.
import org.ktorm.schema.*

class Users extends Table[Nothing]("t_user", null, null, null, null):
  val id = int("id")
  val name = varchar("name")

@main def use(): Unit =
  val users = new Users()
  assert(users.getTableName() == "t_user")
  assert(users.getColumns().size() == 2)
  assert(users.id.getName() == "id")
  assert(users.name.getName() == "name")
  println("ktorm-core: ok")
