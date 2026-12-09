package kettle.consumer.objval

import kettle.sample.*

def signalName(s: Registry.Signal): String = s match
  case Registry.Go => "go"
