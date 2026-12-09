package kettle.consumer.objval

import kettle.sample.*

def maybe(m: Maybe): Int = m match
  case Maybe.Full(v) => v
