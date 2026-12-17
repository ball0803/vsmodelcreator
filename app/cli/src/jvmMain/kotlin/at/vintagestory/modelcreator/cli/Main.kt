package at.vintagestory.modelcreator.cli

import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * Runs the headless diagnostic CLI against the JVM filesystem and exits with its status.
 *
 * No GL context, AWT, or Swing class is touched; the JVM layer only reads and writes files and
 * forwards every line to the standard streams.
 *
 * @param Array<String> args The command-line arguments passed to the process.
 */
fun main(args: Array<String>) {
	val exitCode =
		runCli(
			args = args.toList(),
			readFile = { fileName -> readFileBytes(fileName) },
			writeFile = { fileName, content -> writeFileBytes(fileName, content) },
			out = { line -> println(line) },
			err = { line -> System.err.println(line) },
		)

	exitProcess(exitCode)
}

/**
 * Reads a file's bytes from the JVM filesystem.
 *
 * @param String fileName The path to read.
 * @return ByteArray? The file bytes, or null when the path is missing or unreadable.
 */
private fun readFileBytes(fileName: String): ByteArray? = runCatching { Files.readAllBytes(Path.of(fileName)) }.getOrNull()

/**
 * Writes bytes to a file, creating its parent directories when needed.
 *
 * @param String fileName The destination path.
 * @param ByteArray content The bytes to write.
 */
private fun writeFileBytes(fileName: String, content: ByteArray) {
	val path = Path.of(fileName)
	val parent = path.parent

	if (parent != null) {
		Files.createDirectories(parent)
	}

	Files.write(path, content)
}