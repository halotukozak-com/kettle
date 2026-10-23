package kettle.consumer.jackson
object FacadeProbe:
  def run: String =
    val mapper = com.fasterxml.jackson.module.kotlin.jacksonObjectMapper()
    val w = mapper.readValue("{\"name\":\"widget-a\"}", classOf[kettle.reflectivetarget.Widget])
    w.getPriority.toString + "|" + w.getName + "|" +
      mapper.writeValueAsString(new kettle.reflectivetarget.Widget("w", 9)) + "|" +
      mapper.getRegisteredModuleIds.toString
