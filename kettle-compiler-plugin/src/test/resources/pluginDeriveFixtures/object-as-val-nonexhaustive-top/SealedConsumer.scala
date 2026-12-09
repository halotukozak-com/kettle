package kettle.consumer.objval

import kettle.sample.*

def tone(t: Tone): Int = t match
  case High => 1
