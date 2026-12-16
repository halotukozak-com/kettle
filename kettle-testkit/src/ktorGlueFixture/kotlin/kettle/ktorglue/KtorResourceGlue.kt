package kettle.ktorglue

import io.ktor.resources.Resource
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.resources.Resources
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.CompositeDecoder.Companion.DECODE_DONE
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.encoding.encodeStructure

/** A typed ktor resource with a hand-written serializer, so no serialization compiler plugin is needed. */
class UsersResource(val team: String) {
    companion object {
        fun serializer(): KSerializer<UsersResource> = UsersResourceSerializer
    }
}

@OptIn(ExperimentalSerializationApi::class)
private object UsersResourceSerializer : KSerializer<UsersResource> {
    override val descriptor: SerialDescriptor =
        buildClassSerialDescriptor("kettle.ktorglue.UsersResource") {
            annotations = listOf(Resource("/teams/{team}/users"))
            element<String>("team")
        }

    override fun serialize(encoder: Encoder, value: UsersResource) =
        encoder.encodeStructure(descriptor) { encodeStringElement(descriptor, 0, value.team) }

    override fun deserialize(decoder: Decoder): UsersResource = decoder.decodeStructure(descriptor) {
        var team = ""
        while (decodeElementIndex(descriptor) != DECODE_DONE) {
            team = decodeStringElement(descriptor, 0)
        }
        UsersResource(team)
    }
}

fun installResources(application: Application) {
    application.install(Resources)
}
