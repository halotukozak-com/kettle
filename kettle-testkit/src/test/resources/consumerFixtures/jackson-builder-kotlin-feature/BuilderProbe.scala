package kettle.consumer.jackson
object BuilderProbe:
  def run: String =
    val builder = new com.fasterxml.jackson.module.kotlin.KotlinModule.Builder()
      .enable(com.fasterxml.jackson.module.kotlin.KotlinFeature.NullIsSameAsDefault)
    val module = builder.build()
    val mapper = new com.fasterxml.jackson.databind.ObjectMapper().registerModule(module)
    val w = mapper.readValue("{\"name\":\"n\",\"priority\":null}", classOf[kettle.reflectivetarget.Widget])
    builder.isEnabled(com.fasterxml.jackson.module.kotlin.KotlinFeature.NullIsSameAsDefault).toString + "|" +
      w.getPriority + "|" +
      (w == new kettle.reflectivetarget.Widget("n", 0)) + "|" +
      module.getModuleName
