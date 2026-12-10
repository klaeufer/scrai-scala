package edu.luc.cs.scrai

import dotty.tools.dotc.core.Contexts.*
import dotty.tools.repl.*
import org.jline.reader.*
import scala.jdk.CollectionConverters.*

abstract class AiRepl(config: Config, generator: Generator, classpath: String)
    extends ReplDriver(Array("-classpath", classpath, "-color:never")):

  /** Completion labels from the compiler. Version-specific: see the scala-3.3 / scala-3.9 source
    * directories for the implementations.
    */
  protected def completionLabels(cursor: Int, line: String, state: State): Seq[String]

  override def runUntilQuit(using start: State = initialState)(): State =
    val session = new SessionContext(config.contextChars)
    val terminal = new AiTerminal(config, generator, session)
    println(s"Scala AI REPL — ${config.model}")
    println(
      s"${config.hotkey}: generate from // comments; ${config.restoreHotkey}: restore prompt; :quit: exit"
    )
    println(
      s"Generation sends your prompt and up to ${config.contextChars} session characters to ${config.baseUrl}."
    )
    if !Config.apiKeyConfigured(config) then
      println(
        s"[scrai] Set ${config.apiKeyEnv} before launching scrai; normal Scala evaluation still works."
      )
    var state = start
    var done = false
    try
      runBody {
        while !done do
          given Context = state.context
          val completer: Completer = (_, line, candidates) =>
            val labels = completionLabels(line.nn.cursor(), line.nn.line().nn, state)
            val _ = candidates.nn.addAll(
              labels.distinct
                .map: label =>
                  new Candidate(
                    label,
                    label.stripPrefix("`").stripSuffix("`"),
                    null,
                    null,
                    null,
                    null,
                    false
                  )
                .asJava
            )
          try
            val input = terminal.readLine(completer)
            val command = input.trim.nn
            if command == ":ai-clear" then
              session.clear()
              println("AI context cleared (Scala definitions are unchanged).")
            else
              val parsed = ParseResult(input)(using state)
              if parsed.eq(Quit) then done = true
              else
                state = interpret(parsed)(using state)
                if command.startsWith(":reset") then session.clear()
                else if !command.startsWith(":") && Prompt.extract(input).isEmpty then
                  session.add(input)
          catch
            case _: EndOfFileException     => done = true
            case _: UserInterruptException => ()
        state
      }
    finally terminal.close()

object Main:
  def main(args: Array[String]): Unit =
    val config = Config.load()
    // The plugin launcher passes the user's project classpath explicitly so
    // evaluation sees exactly what a stock `sbt console` would see; without it
    // (project-local console) the child JVM's classpath is the REPL classpath.
    val classpath =
      Option(System.getProperty("scrai.repl.classpath"))
        .map[String](_.nn)
        .getOrElse[String](System.getProperty("java.class.path").nn)
    val repl = new VersionedAiRepl(config, new GroqGenerator(config), classpath)
    val _ = repl.runUntilQuit()
