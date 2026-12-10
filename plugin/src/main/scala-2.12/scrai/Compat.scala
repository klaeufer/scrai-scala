package edu.luc.cs.scrai

import sbt._
import sbt.Keys._

/** sbt 1 classpath access: `Classpath` is `Seq[Attributed[File]]`. */
private[scrai] object Compat {
  type ConsoleSetting = Setting[_]

  val taskDefinition = new sbtcompat.PluginCompat.DefOps(Def)

  /** Class directories and dependency jars of the user's project. */
  val projectPaths = Def.task {
    fullClasspath.value.files
  }

  /** External dependencies only: do not compile or include the project's classes. */
  val quickProjectPaths = Def.task {
    externalDependencyClasspath.value.files
  }
}
