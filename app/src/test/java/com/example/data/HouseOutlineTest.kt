package com.example.data

import com.example.data.model.*
import com.example.engine3d.GeometryBuilder
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class HouseOutlineTest {
    private val corners = listOf(
        PlanPoint(1f, 2f), PlanPoint(7f, 2f), PlanPoint(7f, 4f),
        PlanPoint(4f, 4f), PlanPoint(4f, 7f), PlanPoint(1f, 7f),
    )

    @Test fun lShapeClosesAndSurvivesReopening() {
        val p = corners.houseProject("new", "Casa em L")
        assertEquals(6, p.activeLevel().walls.size)
        assertEquals(21f, p.areaSqM, 0.001f)
        assertEquals(-3f, p.activeLevel().walls.last().x2, 0f)
        assertEquals(-2.5f, p.activeLevel().walls.last().z2, 0f)
        assertEquals(p, Json.decodeFromString<RoomProject>(Json.encodeToString(RoomProject.serializer(), p)))
    }

    @Test fun rejectsCrossingOrRepeatedVertices() {
        assertNotNull(listOf(corners[0], corners[2], corners[1], corners[5]).outlineError())
        assertNotNull((corners + corners[0]).outlineError())
        assertNotNull(corners.take(2).outlineError())
    }

    @Test fun floorMeshMatchesAreaInBothDirections() {
        for (points in listOf(corners, corners.reversed(), corners.take(3))) {
            val mesh = GeometryBuilder.createFloor(points, 1f)
            var area = 0f
            for (i in 0 until mesh.vertexCount * 3 step 9) {
                if (mesh.normals[i + 1] != 1f) continue
                val v = mesh.positions
                area += abs((v[i+3] - v[i]) * (v[i+8] - v[i+2]) -
                    (v[i+6] - v[i]) * (v[i+5] - v[i+2])) / 2
            }
            assertEquals(points.outlineArea(), area, 0.001f)
        }
    }
}
