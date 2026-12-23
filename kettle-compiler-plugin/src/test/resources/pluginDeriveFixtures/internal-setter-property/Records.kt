package kettle.sample

import kotlin.properties.Delegates

class Database(val url: String)

open class Record(val id: Int) {
    var database: Database by Delegates.notNull()
        internal set

    var owner: String = "nobody"
        protected set

    fun attach(db: Database) {
        database = db
    }
}
