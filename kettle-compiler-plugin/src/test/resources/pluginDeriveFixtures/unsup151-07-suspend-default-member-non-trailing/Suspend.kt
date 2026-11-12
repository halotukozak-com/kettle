package kettle.sample

suspend fun mid(a: Int = 1, b: String, c: Int = 2): String = "$a:$b:$c"

class Mailer(val tag: String) {
    suspend fun send(to: String, subject: String = "none"): String = "$tag->$to:$subject"

    suspend fun mid(a: Int = 1, b: String, c: Int = 2): String = "$tag/$a:$b:$c"
}
