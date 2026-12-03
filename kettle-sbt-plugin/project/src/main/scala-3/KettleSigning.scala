import sbt.*
import sbt.Keys.*

object KettleSigning {
  val settings: Seq[Setting[?]] = Seq(
    packagedArtifacts := Def.uncached {
      val artifacts = packagedArtifacts.value
      val converter = fileConverter.value
      if (KettleRelease.releaseVersion.isEmpty) artifacts
      else
        artifacts ++ artifacts.map { (artifact, ref) =>
          val signature = KettleRelease.sign(converter.toPath(ref).toFile)
          artifact.withExtension(artifact.extension + ".asc") -> converter.toVirtualFile(signature.toPath)
        }
    },
  )
}
