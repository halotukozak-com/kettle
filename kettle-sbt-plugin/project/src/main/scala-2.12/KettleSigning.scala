import sbt._
import sbt.Keys._

object KettleSigning {
  val settings: Seq[Setting[_]] = Seq(
    packagedArtifacts := {
      val artifacts = packagedArtifacts.value
      if (KettleRelease.releaseVersion.isEmpty) artifacts
      else
        artifacts ++ artifacts.map { case (artifact, file) =>
          artifact.withExtension(artifact.extension + ".asc") -> KettleRelease.sign(file)
        }
    },
  )
}
