package kettle.consumer

object RunJobs {
  def run: String = {
    val light = new kettle.sample.Job(1)
    val heavy = new kettle.sample.Job(5)
    kettle.sample.runHeavier(light, heavy) + "|" + heavy.ran + "|" + light.ran
  }
}
