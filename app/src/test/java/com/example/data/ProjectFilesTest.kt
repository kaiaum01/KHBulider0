package com.example.data

import com.example.data.model.ProjectHistory
import com.example.data.model.RoomProject
import com.example.data.model.SavedAppState
import java.io.IOException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProjectFilesTest {
    @get:Rule val folder = TemporaryFolder()
    private val project = RoomProject("a", "Casa")
    private val initial = SavedAppState(projects = listOf(project), activeProjectId = "a")
    private val main get() = folder.root.resolve("khbuilder_state.json")

    @Test fun persistsHistoryAcrossRestartAndSupportsReversibleJump() {
        val files = ProjectFiles(folder.root)
        files.load { initial }
        val history = ProjectHistory().record(project).record(project.copy(name = "B"))
        val latest = project.copy(name = "C", notes = "Orçamento aprovado", clientName = "Ana")
        val (older, undone) = history.move(latest, -2)!!
        assertEquals("Casa", older.name)
        assertEquals("Ana", older.clientName)
        assertEquals(latest.notes, older.notes)
        files.save(initial.copy(projects = listOf(older), histories = mapOf("a" to undone)))
        val (state, recovered) = ProjectFiles(folder.root).load { error("unexpected seed") }
        assertFalse(recovered)
        val (restored, future) = state.histories.getValue("a").move(state.projects.single(), 2)!!
        assertEquals(latest, restored)
        assertTrue(future.future.isEmpty())
        assertEquals("B", future.move(restored, -1)!!.first.name)
    }

    @Test fun limitsHistoryAndDiscardsRedoOnlyAfterNewEdit() {
        var h = ProjectHistory()
        repeat(40) { h = h.record(project.copy(name = it.toString())) }
        assertEquals(30, h.past.size)
        assertNull(h.move(project, -31))
        assertNull(h.move(project.copy(id = "b"), -1))
        val (previous, history) = h.move(project, -1)!!
        assertEquals("39", previous.name)
        assertTrue(history.record(previous).future.isEmpty())
    }

    @Test fun readsLegacyStateWithoutHistory() {
        main.writeText("""{"projects":[{"id":"a","name":"Casa"}]}""")
        val state = ProjectFiles(folder.root).load { error("unexpected seed") }.first
        assertTrue(state.histories.isEmpty())
        assertEquals("Casa", state.projects.single().name)
    }

    @Test fun recoversPreviousSaveAndKeepsBrokenFile() {
        val files = ProjectFiles(folder.root)
        files.load { initial }
        files.save(initial.copy(favorites = setOf("chair")))
        main.writeText("{broken")
        val reopened = ProjectFiles(folder.root)
        assertEquals(initial to true, reopened.load { error("unexpected seed") })
        reopened.save(initial)
        assertEquals("{broken", folder.root.resolve(main.name + ".invalid").readText())
        assertEquals(initial to false, ProjectFiles(folder.root).load { error("unexpected seed") })
    }

    @Test fun recoversLegacyTempFileWhenMainIsMissing() {
        folder.root.resolve(main.name + ".tmp").writeText("""{"projects":[{"id":"a","name":"Casa"}]}""")
        val files = ProjectFiles(folder.root)
        val (state, recovered) = files.load { error("unexpected seed") }
        assertTrue(recovered)
        assertEquals("Casa", state.projects.single().name)
        files.save(state)
        assertEquals(state to false, ProjectFiles(folder.root).load { error("unexpected seed") })
    }

    @Test fun refusesOverwriteWithoutValidCopy() {
        main.writeText("{")
        val files = ProjectFiles(folder.root)
        assertThrows(IOException::class.java) { files.load { initial } }
        assertThrows(IllegalStateException::class.java) { files.save(initial) }
        assertEquals("{", main.readText())
    }

    @Test fun failedWriteKeepsLastGoodProject() {
        val files = ProjectFiles(folder.root)
        files.load { initial }
        folder.newFolder(main.name + ".new")
        assertThrows(IOException::class.java) { files.save(SavedAppState()) }
        assertEquals(initial to false, ProjectFiles(folder.root).load { error("unexpected seed") })
    }
}
