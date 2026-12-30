package com.endiq.turtlelauncher.feature.log

import com.endiq.turtlelauncher.utils.path.PathManager
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/** Writes launcher-observed exit/crash details into the same file as the game's live console. */
object GameSessionLog {
    private val lock = Any()

    @JvmStatic
    fun appendSection(title: String, content: String) {
        if (title.isBlank() && content.isBlank()) return
        runCatching {
            val file = File(PathManager.DIR_GAME_HOME, "latestlog.txt")
            synchronized(lock) {
                file.parentFile?.takeIf { !it.exists() }?.mkdirs()
                FileOutputStream(file, true).bufferedWriter(StandardCharsets.UTF_8).use { writer ->
                    if (file.length() > 0L) writer.newLine()
                    writer.appendLine("════════ TurtleLauncher: ${title.ifBlank { "Game session details" }} ════════")
                    if (content.isNotBlank()) writer.appendLine(content.trimEnd())
                }
            }
        }.onFailure { Logging.w("GameSessionLog", "Could not append exit details to latestlog.txt", it) }
    }

    @JvmStatic
    fun appendExitSummary(exitCode: Int, diagnosis: String?) {
        val outcome = if (exitCode == 0) "Minecraft exited normally (exit code 0)."
        else "Minecraft exited with failure code $exitCode."
        appendSection("Minecraft exit hook", listOfNotNull(outcome, diagnosis?.takeIf { it.isNotBlank() }).joinToString("\n\n"))
    }
}
