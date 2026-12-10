package kettle.consumer.defaultclashctors

import kettle.sample.Config

object Consumer {
  def run: String =
    List(new Config().describe(), new Config("tsv").describe(), new Config("tsv", true).describe()).mkString("|")
}
