package kettle.consumer.uuid

import com.benasher44.uuid.{NamebasedKt, UuidKt}

object UuidProbe:
  def run: String =
    val namespace = UuidKt.uuidFrom("6ba7b810-9dad-11d1-80b4-00c04fd430c8")
    val id = NamebasedKt.uuid5Of(namespace, "kettle")
    s"${UuidKt.getVersion(id)}|${UuidKt.uuidFrom(id.toString) == id}"
