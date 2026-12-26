package kettle.consumer.hiddenfactory

import kettle.sample.{CompletableJob, Job}

object Consumer {
  def run: String =
    val root: CompletableJob = Job()
    val child: CompletableJob = Job(root)
    s"${root != null}|${child != null}"
}
