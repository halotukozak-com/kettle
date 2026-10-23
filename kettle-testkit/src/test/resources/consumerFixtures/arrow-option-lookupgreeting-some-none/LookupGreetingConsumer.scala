package kettle.consumer.arrow
import com.example.arrowglue.lookupGreeting
import arrow.core.{Option, Some, None}

object LookupGreetingConsumer {
  def describe(o: Option[String]): String = o match {
    case Some(v) => "Some(" + v + ")"
    case None => "None"
  }
  def run(): String = describe(lookupGreeting("kettle")) + "|" + describe(lookupGreeting("nope"))
}
