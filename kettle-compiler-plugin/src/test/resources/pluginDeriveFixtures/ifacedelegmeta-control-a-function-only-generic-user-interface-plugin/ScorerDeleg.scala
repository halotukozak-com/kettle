package kettle.consumer.deleg

import kettle.deleg.*

object ScorerDeleg {
  def run: String = "" + new StringScorer(new LenScorer()).score("abcd")
}
