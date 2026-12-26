package com.example.data

import com.example.data.model.SavedAppState
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.serialization.json.Json

internal class ProjectFiles(directory: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val main = File(directory, "khbuilder_state.json")
    private val backup = File(directory, "khbuilder_state.json.bak")
    private val temp = File(directory, "khbuilder_state.json.tmp")
    private val staged = File(directory, "khbuilder_state.json.new")
    private var canWrite = false
    private var recovered = false

    private fun read(file: File): SavedAppState? {
        if (!file.isFile) return null
        return try {
            val state = json.decodeFromString<SavedAppState>(file.readText())
            require(state.projects.distinctBy { it.id }.size == state.projects.size)
            state
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IOException) {
            null
        }
    }

    fun load(seed: () -> SavedAppState): Pair<SavedAppState, Boolean> {
        canWrite = false
        val primary = read(main)
        val fresh = listOf(main, staged, temp, backup).none { it.exists() }
        val state = primary ?: read(staged) ?: read(temp) ?: read(backup)
            ?: if (fresh) seed() else throw IOException("Nenhuma cópia válida dos projetos")
        recovered = primary == null && !fresh
        canWrite = true
        if (fresh) save(state)
        return state to recovered
    }

    private fun replace(target: File, bytes: ByteArray) {
        val staging = File(target.parentFile, target.name + ".new")
        staging.outputStream().use {
            it.write(bytes)
            it.fd.sync()
        }
        Files.move(staging.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    fun save(state: SavedAppState) {
        check(canWrite)
        val bytes = json.encodeToString(SavedAppState.serializer(), state).toByteArray()
        if (recovered && main.isFile) {
            replace(File(main.parentFile, main.name + ".invalid"), main.readBytes())
        }
        if (!recovered && main.isFile) replace(backup, main.readBytes())
        else if (!backup.exists() || read(backup) == null) replace(backup, bytes)
        replace(main, bytes)
        recovered = false
        temp.delete()
    }
}
