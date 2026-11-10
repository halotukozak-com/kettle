package kettle.consumer.delegation
import kettle.sample.{Backing, Store}

object DelegatedVal {
  def run: Int = new Store(new Backing()).count
}
