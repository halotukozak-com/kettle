// A Scala consumer of the derived jars. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. The table is declared and created in an in-memory H2 database.
import kotlin.jvm.functions.Function1
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.*

object Users extends Table("users"):
  val id = integer("id")
  val name = varchar("name", 50)

@main def use(): Unit =
  assert(Users.tableName == "users")
  assert(Users.columns.size == 2)
  assert(Users.id.name == "id")

  val db = Database.connect("jdbc:h2:mem:use;DB_CLOSE_DELAY=-1", "org.h2.Driver")
  val created = transaction(db, new Function1[JdbcTransaction, String]:
    def invoke(tx: JdbcTransaction): String =
      SchemaUtils.create(Users)
      "created")
  assert(created == "created")
