package kettle.consumer.delegation
import kettle.sample.{Backing, Repo, Store}

object RepoTyped {
  def use(r: Repo): String = r.find(1) + ":" + r.count.toString
  def run: String = use(new Store(new Backing()))
}
