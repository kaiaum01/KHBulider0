package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ProjectHistory(
    val past: List<RoomProject> = emptyList(),
    val future: List<RoomProject> = emptyList(),
) {
    fun record(current: RoomProject) = ProjectHistory((past + current).takeLast(30))

    // Both lists keep the nearest edit last. Jumping back remains reversible.
    fun move(current: RoomProject, steps: Int): Pair<RoomProject, ProjectHistory>? {
        if (steps == 0 || steps !in -past.size..future.size) return null
        val source = if (steps < 0) past else future
        val targetIndex = source.size - kotlin.math.abs(steps)
        val target = source[targetIndex]
        if (target.id != current.id) return null
        val crossed = source.drop(targetIndex + 1).asReversed()
        val next = if (steps < 0) {
            ProjectHistory(source.take(targetIndex), future + current + crossed)
        } else {
            ProjectHistory(past + current + crossed, source.take(targetIndex))
        }
        // Studio edits must never roll back the separate administrative forms.
        return target.copy(
            clientName = current.clientName,
            notes = current.notes,
            checklist = current.checklist,
            budget = current.budget,
        ) to next
    }
}
