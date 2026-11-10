package kettle.consumer.delegation
import kettle.sample.{Backing, Store}

object DelegatedMethod {
  def run: String = new Store(new Backing()).find(7)
}
