package kettle.consumer.suspend

import kettle.sample.*

object PlainGreet {
  def run: String = (new DefaultGreeting(): Greeting).plainGreet("bob")
}
