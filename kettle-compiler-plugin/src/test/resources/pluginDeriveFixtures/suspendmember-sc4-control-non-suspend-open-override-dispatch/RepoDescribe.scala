package kettle.consumer.suspend

import kettle.sample.*

object RepoDescribe {
  def run: String = (new CachedRepo(): Repo).describe()
}
