package io.github.alexmaryin.docxktm

import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * Per-test temporary directory helper. Tests must not rely on shared `temp/`
 * artifacts in the repository or on test execution order.
 */
internal class TestWorkspace : AutoCloseable {
    val dir: Path = Files.createTempDirectory("docxktm-test-")

    fun path(name: String): String = dir.resolve(name).toString()

    fun file(name: String): File = dir.resolve(name).toFile()

    fun copyResource(resourceName: String, targetName: String = resourceName): String {
        val target = file(targetName)
        val stream = requireNotNull(javaClass.classLoader.getResourceAsStream(resourceName)) {
            "Missing test resource '$resourceName'"
        }
        stream.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        return target.absolutePath
    }

    override fun close() {
        dir.toFile().deleteRecursively()
    }
}
