package com.example.data

import android.content.Context
import com.example.data.model.DimensionLine
import com.example.data.model.FloorLevel
import com.example.data.model.FloorStyle
import com.example.data.model.OpeningType
import com.example.data.model.PlacedItem
import com.example.data.model.PlanLabel
import com.example.data.model.RoomProject
import com.example.data.model.SavedAppState
import com.example.data.model.WallOpening
import com.example.data.model.WallStyle
import com.example.data.model.defaultPerimeterWalls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class ProjectRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }
    private val file = File(context.filesDir, "khbuilder_state.json")
    private val tempFile = File(context.filesDir, "khbuilder_state.json.tmp")
    private val mutex = Mutex()

    suspend fun loadState(): SavedAppState = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!file.exists()) {
                val seed = createSeedState()
                writeInternal(seed)
                return@withContext seed
            }
            runCatching {
                val loaded = json.decodeFromString<SavedAppState>(file.readText())
                // Smoothly upgrade legacy projects that didn't have levels yet
                loaded.copy(projects = loaded.projects.map { proj ->
                    if (proj.levels.isEmpty()) {
                        val lvl = proj.activeLevel()
                        proj.copy(levels = listOf(lvl), activeLevelId = lvl.id)
                    } else proj
                })
            }.getOrElse {
                val seed = createSeedState()
                writeInternal(seed)
                seed
            }
        }
    }

    suspend fun saveState(state: SavedAppState) = mutex.withLock {
        withContext(Dispatchers.IO) {
            writeInternal(state)
        }
    }

    private fun writeInternal(state: SavedAppState) {
        val text = json.encodeToString(SavedAppState.serializer(), state)
        tempFile.writeText(text)
        if (!tempFile.renameTo(file)) {
            file.writeText(text)
            tempFile.delete()
        }
    }

    private fun createSeedState(): SavedAppState {
        val now = System.currentTimeMillis()
        val livingRoomId = "proj_sala_estar"
        val bedroomId = "proj_quarto"
        val officeId = "proj_escritorio"

        val livingItems = listOf(
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_couch", 0.0f, -1.35f, rotationDeg = 0f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_modernArmchair", -1.55f, -0.15f, rotationDeg = 65f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_televisionCabinet", 0.0f, 1.65f, rotationDeg = 180f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_littlePlant", 1.85f, -1.55f, rotationDeg = 20f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_bookcase", 1.95f, 0.55f, rotationDeg = -90f),
        )
        val livingWalls = defaultPerimeterWalls(livingRoomId, 5.2f, 4.6f, 2.7f)
        val livingOpenings = listOf(
            WallOpening(
                id = "${livingRoomId}_op1",
                wallId = "${livingRoomId}_w_n",
                type = OpeningType.WIDE_WINDOW,
                t = 0.5f,
            ),
            WallOpening(
                id = "${livingRoomId}_op2",
                wallId = "${livingRoomId}_w_w",
                type = OpeningType.DOOR,
                t = 0.72f,
            ),
        )
        val livingLevel = FloorLevel(
            id = "${livingRoomId}_lvl0",
            name = "Térreo",
            elevationM = 0f,
            heightM = 2.7f,
            walls = livingWalls,
            openings = livingOpenings,
            items = livingItems,
            dimensions = listOf(
                DimensionLine("${livingRoomId}_d1", -2.6f, 0.0f, 2.6f, 0.0f),
            ),
            labels = listOf(
                PlanLabel("${livingRoomId}_l1", "Estar / TV", -0.1f, 0.35f),
            ),
        )

        val livingRoom = RoomProject(
            id = livingRoomId,
            name = "Sala de Estar",
            widthM = 5.2f,
            depthM = 4.6f,
            heightM = 2.7f,
            floorStyle = FloorStyle.OAK,
            wallStyle = WallStyle.ALABASTER,
            items = livingItems,
            levels = listOf(livingLevel),
            activeLevelId = livingLevel.id,
            compassAngleDeg = 25f,
            updatedAtMillis = now,
        )

        val bedroomItems = listOf(
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_bedWithTexture", 0.0f, -0.85f, rotationDeg = 0f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_bedsideTable2", -1.15f, -1.55f, rotationDeg = 0f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_wardrobeWithSlidingDoors", 1.55f, 0.5f, rotationDeg = -90f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_desklamp", -1.15f, -1.55f, yOffset = 0.48f, rotationDeg = 25f),
        )
        val bedWalls = defaultPerimeterWalls(bedroomId, 4.2f, 4.2f, 2.7f)
        val bedLevel = FloorLevel(
            id = "${bedroomId}_lvl0",
            name = "Térreo",
            elevationM = 0f,
            heightM = 2.7f,
            walls = bedWalls,
            openings = listOf(
                WallOpening("${bedroomId}_op1", "${bedroomId}_w_n", OpeningType.WINDOW, t = 0.5f),
                WallOpening("${bedroomId}_op2", "${bedroomId}_w_s", OpeningType.DOOR, t = 0.72f),
            ),
            items = bedroomItems,
            labels = listOf(PlanLabel("${bedroomId}_l1", "Suíte Master", -0.2f, 0.8f)),
        )

        val bedroom = RoomProject(
            id = bedroomId,
            name = "Quarto Minimalista",
            widthM = 4.2f,
            depthM = 4.2f,
            heightM = 2.7f,
            floorStyle = FloorStyle.MARBLE,
            wallStyle = WallStyle.WHITE_WOOD,
            items = bedroomItems,
            levels = listOf(bedLevel),
            activeLevelId = bedLevel.id,
            compassAngleDeg = 110f,
            updatedAtMillis = now - 3600_000L,
        )

        val officeItems = listOf(
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_desk", 0.0f, -1.2f, rotationDeg = 0f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_armchair", 0.0f, -0.35f, rotationDeg = 180f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_verticalShelves", -1.45f, -1.25f, rotationDeg = 0f),
            PlacedItem(UUID.randomUUID().toString(), "blendswap-cc-0_whiteBoard", 1.45f, 0.4f, rotationDeg = -90f),
        )
        val officeWalls = defaultPerimeterWalls(officeId, 3.8f, 3.8f, 2.7f)
        val officeLevel = FloorLevel(
            id = "${officeId}_lvl0",
            name = "Térreo",
            elevationM = 0f,
            heightM = 2.7f,
            walls = officeWalls,
            openings = listOf(
                WallOpening("${officeId}_op1", "${officeId}_w_w", OpeningType.WINDOW, t = 0.5f),
                WallOpening("${officeId}_op2", "${officeId}_w_s", OpeningType.SLIDING_DOOR, t = 0.5f),
            ),
            items = officeItems,
            labels = listOf(PlanLabel("${officeId}_l1", "Home Office", 0f, 0.7f)),
        )

        val office = RoomProject(
            id = officeId,
            name = "Escritório Studio",
            widthM = 3.8f,
            depthM = 3.8f,
            heightM = 2.7f,
            floorStyle = FloorStyle.HERRINGBONE,
            wallStyle = WallStyle.TRAVERTINE,
            items = officeItems,
            levels = listOf(officeLevel),
            activeLevelId = officeLevel.id,
            compassAngleDeg = 320f,
            updatedAtMillis = now - 7200_000L,
        )

        return SavedAppState(
            favorites = setOf(
                "blendswap-cc-0_couch",
                "blendswap-cc-0_modernArmchair",
                "blendswap-cc-0_pianoAQueue",
                "blendswap-cc-0_bedWithTexture",
                "blendswap-cc-by_bath_jay_hardy",
                "blendswap-cc-0_electricGuitar",
            ),
            projects = listOf(livingRoom, bedroom, office),
            activeProjectId = livingRoomId,
        )
    }
}
