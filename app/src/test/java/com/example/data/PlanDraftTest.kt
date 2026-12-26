package com.example.data

import com.example.data.model.*
import org.junit.Assert.*
import org.junit.Test

class PlanDraftTest {
    private val level = FloorLevel("ground", "Térreo", walls = defaultPerimeterWalls("p", 6f, 5f, 2.7f))
    private val project = RoomProject("p", "Casa", widthM = 6f, depthM = 5f, levels = listOf(level))
    private val room = PlanRequest(DrawingMode.ROOM, length = 3.17f, depth = 2.43f, dimensions = true, roomName = "Sala")

    @Test fun exactRoomHasTwoDimensionsAndArea() {
        val draft = room.draft(project)
        assertEquals(4, draft.walls.size)
        assertEquals(listOf("3,17 m", "2,43 m"), draft.dimensions.map { it.text })
        assertEquals("Sala · 7,70 m²", draft.label?.text)
        assertEquals(draft.walls.first().id, draft.dimensions.first().wallId)
        assertEquals(8, draft.applyTo(level).walls.size)
    }

    @Test fun sharedWallsAreNotDuplicated() {
        val result = room.copy(x = -2f, z = -1.5f, length = 2f, depth = 2f).draft(project)
        assertEquals(2, result.reused)
        assertEquals(2, result.walls.size)
        assertEquals("p_w_n", result.dimensions.first().wallId)
    }

    @Test fun invalidAndDuplicateDrawingsAreRejected() {
        for (request in listOf(room.copy(length = Float.NaN), room.copy(x = 4f),
            room.copy(thickness = 0f), room.copy(length = 6f, depth = 5f))) {
            assertThrows(IllegalArgumentException::class.java) { request.draft(project) }
        }
    }

    @Test fun parallelUsesPerpendicularDistanceAndRetainsLength() {
        val source = WallSegment("diagonal", -1f, -1f, 2f, 1f)
        val p = project.copy(levels = listOf(level.copy(walls = listOf(source))))
        val wall = PlanRequest(DrawingMode.PARALLEL, length = -0.77f, referenceId = source.id)
            .draft(p).walls.single()
        assertEquals(source.length, wall.length, 0.00001f)
        val axis = DimensionLine("a", source.x1, source.z1, source.x2, source.z2)
        assertEquals(-0.77f, axis.perpendicular(wall.x1, wall.z1), 0.00001f)
    }

    @Test fun movingDimensionKeepsAnchorsAndHitTestsAlongItsFullSpan() {
        val dim = DimensionLine("d", 1f, 1f, -2f, -1f, offsetM = 0.45f)
        assertEquals(0f, dim.distanceTo(1f + dim.nx * 0.45f, 1f + dim.nz * 0.45f), 0.00001f)
        assertEquals(0.45f, dim.distanceTo(1f, 1f), 0.00001f)
        val moved = dim.copy(offsetM = 100f).fitTo(project)
        assertEquals(dim.lengthM, moved.lengthM, 0f)
        assertTrue(moved.offsetM in 0f..5f)
        assertTrue(dim.distanceTo(6f, 6f) > 5f)
    }

    @Test fun unitsAndLegacyDefaults() {
        val dim = DimensionLine("d", 0f, 0f, 0f, 1.275f)
        assertEquals("127,5 cm", dim.copy(unit = DimensionUnit.CM).text)
        assertEquals("1275 mm", dim.copy(unit = DimensionUnit.MM).text)
        assertEquals("1,20 m", dim.copy(z2 = 1.2f).text)
        assertEquals(0f, dim.offsetM, 0f)
    }

    @Test fun openingsMustFitAndNotOverlap() {
        val door = WallOpening("door", "p_w_n", OpeningType.DOOR)
        val occupied = level.copy(openings = listOf(door))
        assertNull(occupied.openingError(door))
        assertNotNull(occupied.openingError(door.copy(id = "other")))
        assertNotNull(level.openingError(door.copy(t = 0f)))
        assertNotNull(level.openingError(door.copy(heightM = 3f)))
        assertNull(occupied.openingError(door.copy(id = "other", t = 0.8f)))
    }
}
