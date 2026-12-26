package com.example.data.model

import kotlinx.serialization.Serializable
import kotlin.math.atan2
import kotlin.math.hypot

@Serializable
data class CatalogItem(
    val id: String,
    val slug: String,
    val namePt: String,
    val nameEn: String,
    val categoryPt: String,
    val categoryEn: String,
    val widthCm: Float,
    val depthCm: Float,
    val heightCm: Float,
    val dropOnTopElevationCm: Float? = null,
    val movable: Boolean = true,
    val creator: String = "Blend Swap",
    val creationDate: String = "",
    val license: String = "CC-0",
    val pack: String = "blendswap-cc-0",
    val tags: List<String> = emptyList(),
    val modelPath: String,
    val modelDir: String,
    val iconPath: String,
    val vertexCount: Int = 0,
    val triangleCount: Int = 0,
    val textureCount: Int = 0,
) {
    val widthM: Float get() = (widthCm / 100f).coerceAtLeast(0.05f)
    val depthM: Float get() = (depthCm / 100f).coerceAtLeast(0.05f)
    val heightM: Float get() = (heightCm / 100f).coerceAtLeast(0.05f)
    val dimensionsLabel: String
        get() = "${formatDim(widthCm)} × ${formatDim(depthCm)} × ${formatDim(heightCm)} cm"

    private fun formatDim(v: Float): String {
        return if (v >= 10f) "${v.toInt()}" else String.format(java.util.Locale.US, "%.1f", v)
    }
}

@Serializable
data class PlacedItem(
    val instanceId: String,
    val modelId: String,
    val x: Float = 0f,
    val z: Float = 0f,
    val yOffset: Float = 0f,
    val rotationDeg: Float = 0f,
    val scale: Float = 1f,
)

@Serializable
data class WallSegment(
    val id: String,
    val x1: Float,
    val z1: Float,
    val x2: Float,
    val z2: Float,
    val thickness: Float = 0.14f,
    val height: Float = 2.7f,
) {
    val length: Float get() = hypot(x2 - x1, z2 - z1)
    val centerX: Float get() = (x1 + x2) * 0.5f
    val centerZ: Float get() = (z1 + z2) * 0.5f
    val angleRad: Float get() = atan2(z2 - z1, x2 - x1)
}

@Serializable
enum class OpeningType(
    val labelPt: String,
    val defaultWidthM: Float,
    val defaultHeightM: Float,
    val defaultElevationM: Float,
    val isDoor: Boolean,
) {
    DOOR("Porta", 0.90f, 2.10f, 0.0f, true),
    DOUBLE_DOOR("Porta Dupla", 1.50f, 2.10f, 0.0f, true),
    SLIDING_DOOR("Porta Correr", 1.60f, 2.15f, 0.0f, true),
    WINDOW("Janela", 1.20f, 1.20f, 0.95f, false),
    WIDE_WINDOW("Janela Ampla", 2.00f, 1.25f, 0.90f, false),
}

@Serializable
data class WallOpening(
    val id: String,
    val wallId: String,
    val type: OpeningType,
    val t: Float = 0.5f,
    val widthM: Float = type.defaultWidthM,
    val heightM: Float = type.defaultHeightM,
    val elevationM: Float = type.defaultElevationM,
)

@Serializable
data class DimensionLine(
    val id: String,
    val x1: Float,
    val z1: Float,
    val x2: Float,
    val z2: Float,
    val offsetM: Float = 0f,
    val unit: DimensionUnit = DimensionUnit.M,
    val wallId: String? = null,
) {
    val lengthM: Float get() = hypot(x2 - x1, z2 - z1)
    val text: String get() = unit.format(lengthM)
    val nx: Float get() = (z1 - z2) / lengthM.coerceAtLeast(0.00001f)
    val nz: Float get() = (x2 - x1) / lengthM.coerceAtLeast(0.00001f)

    fun perpendicular(x: Float, z: Float) = (x - x1) * nx + (z - z1) * nz

    fun distanceTo(x: Float, z: Float): Float {
        val along = (x - x1) * nz - (z - z1) * nx
        return hypot(along - along.coerceIn(0f, lengthM), perpendicular(x, z) - offsetM)
    }

    fun fitTo(project: RoomProject): DimensionLine {
        var offset = offsetM
        fun limit(a: Float, b: Float, normal: Float, extent: Float) {
            if (kotlin.math.abs(normal) < 0.00001f) return
            val first = (-extent / 2 - minOf(a, b)) / normal
            val last = (extent / 2 - maxOf(a, b)) / normal
            offset = offset.coerceIn(minOf(0f, first, last), maxOf(0f, first, last))
        }
        limit(x1, x2, nx, project.widthM)
        limit(z1, z2, nz, project.depthM)
        return copy(offsetM = offset)
    }
}

@Serializable
enum class DimensionUnit(val symbol: String, private val multiplier: Int, private val decimals: Int) {
    M("m", 1, 2), CM("cm", 100, 1), MM("mm", 1000, 0);

    fun format(value: Float): String {
        val formatted = String.format(java.util.Locale("pt", "BR"), "%.${decimals}f", value * multiplier)
        return (if (this == CM) formatted.removeSuffix(",0") else formatted) + " " + symbol
    }
}

@Serializable
data class PlanLabel(
    val id: String,
    val text: String,
    val x: Float,
    val z: Float,
    val sourceWalls: List<String> = emptyList(),
)

@Serializable
data class FloorLevel(
    val id: String,
    val name: String,
    val elevationM: Float = 0f,
    val heightM: Float = 2.7f,
    val walls: List<WallSegment> = emptyList(),
    val openings: List<WallOpening> = emptyList(),
    val items: List<PlacedItem> = emptyList(),
    val dimensions: List<DimensionLine> = emptyList(),
    val labels: List<PlanLabel> = emptyList(),
)

@Serializable
enum class FloorStyle(
    val labelPt: String,
    val baseHex: Long,
    val gridHex: Long,
    val texturePath: String? = null,
    val tileSizeM: Float = 1.2f,
) {
    OAK("Carvalho", 0xFFD9BE99, 0xFFB8966C, "textures/floor_oak_parquet.jpg", 1.2f),
    WALNUT("Nogueira", 0xFF8C6242, 0xFF69462C, "textures/floor_walnut_parquet.jpg", 1.2f),
    HERRINGBONE("Espinha", 0xFFC59B6D, 0xFF98734A, "textures/floor_herringbone.jpg", 1.1f),
    MARBLE("Mármore", 0xFFEDEBE6, 0xFFCFCAC1, "textures/floor_marble_tiles.jpg", 0.9f),
    CONCRETE("Cerâmica", 0xFFC5C7C4, 0xFF9EA29D, "textures/floor_ceramic_grey.jpg", 1.0f),
    SLATE("Escuro", 0xFF49535E, 0xFF333B44, "textures/floor_ceramic_dark.jpg", 1.0f),
    TERRAZZO("Granilite", 0xFFD8D3CA, 0xFFAFA79B, "textures/floor_terrazzo.jpg", 0.95f),
    GRASS("Jardim", 0xFF7CA063, 0xFF5D7E47, "textures/floor_grass.jpg", 1.2f),
}

@Serializable
enum class WallStyle(
    val labelPt: String,
    val baseHex: Long,
    val trimHex: Long,
    val texturePath: String? = null,
    val tileSizeM: Float = 1.4f,
) {
    ALABASTER("Alabastro", 0xFFF2ECE1, 0xFFD5CCBD, "textures/wall_roughcast.jpg", 1.2f),
    SAND("Areia", 0xFFE3D2B9, 0xFFC1AA89, null, 1.4f),
    SAGE("Sálvia", 0xFFC9DACF, 0xFF99B2A3, null, 1.4f),
    SLATE_BLUE("Azul", 0xFFBAC8D1, 0xFF8CA0AE, null, 1.4f),
    TERRACOTTA_SOFT("Terracota", 0xFFDDB6A2, 0xFFB8866E, null, 1.4f),
    WHITE_WOOD("Madeira Br.", 0xFFEAE8E3, 0xFFCBC6BC, "textures/wall_white_wood.jpg", 1.6f),
    WOOD_PANEL("Painel", 0xFFB99068, 0xFF8A6848, "textures/wall_wood_panel.jpg", 1.6f),
    TRAVERTINE("Travertino", 0xFFDFD5C5, 0xFFB5A894, "textures/wall_travertine.jpg", 1.2f),
    MARBLE_TILE("Mármore", 0xFFECEAE6, 0xFFCCC7BE, "textures/wall_marble_tiles.jpg", 1.1f),
    STONE("Pedra", 0xFFA7A096, 0xFF7D766D, "textures/wall_stones.jpg", 1.3f),
    WHITE_TILE("Azulejo", 0xFFF1F3F2, 0xFFCFD6D4, "textures/wall_white_tile.jpg", 0.7f),
    BROWN_TILE("Cerâm. Br.", 0xFFAA8C74, 0xFF7E6450, "textures/wall_brown_tile.jpg", 0.9f),
}

@Serializable
enum class LightingPreset(
    val labelPt: String,
) {
    STUDIO("Estúdio"),
    WARM("Quente"),
    DAYLIGHT("Dia"),
    BLUEPRINT("Planta"),
}

@Serializable
data class ChecklistItem(
    val id: String,
    val text: String,
    val done: Boolean = false,
)

@Serializable
data class BudgetSettings(
    val floorPricePerSqM: Float = 120f,
    val wallPaintPricePerSqM: Float = 38f,
    val doorUnitPrice: Float = 850f,
    val windowUnitPrice: Float = 680f,
    val floorWastePercent: Int = 10,
    val paintCoats: Int = 2,
    val paintCoverageSqMPerLiter: Float = 10f,
    val customItemPrices: Map<String, Float> = emptyMap(),
)

@Serializable
data class RoomProject(
    val id: String,
    val name: String,
    val clientName: String = "",
    val widthM: Float = 5.0f,
    val depthM: Float = 4.6f,
    val heightM: Float = 2.7f,
    val floorStyle: FloorStyle = FloorStyle.OAK,
    val wallStyle: WallStyle = WallStyle.ALABASTER,
    val items: List<PlacedItem> = emptyList(),
    val levels: List<FloorLevel> = emptyList(),
    val activeLevelId: String? = null,
    val compassAngleDeg: Float = 0f,
    val notes: String = "",
    val checklist: List<ChecklistItem> = emptyList(),
    val budget: BudgetSettings = BudgetSettings(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val outline: List<PlanPoint> = emptyList(),
) {
    val areaSqM: Float get() = if (outline.size >= 3) outline.outlineArea() else widthM * depthM

    fun resolvedLevels(): List<FloorLevel> {
        if (levels.isNotEmpty()) return levels
        return listOf(
            FloorLevel(
                id = "${id}_lvl0",
                name = "Térreo",
                elevationM = 0f,
                heightM = heightM,
                walls = defaultPerimeterWalls(id, widthM, depthM, heightM),
                items = items,
            )
        )
    }

    fun activeLevel(): FloorLevel {
        val all = resolvedLevels()
        return all.firstOrNull { it.id == activeLevelId } ?: all.first()
    }
}

fun defaultPerimeterWalls(prefix: String, widthM: Float, depthM: Float, heightM: Float): List<WallSegment> {
    val hw = widthM * 0.5f
    val hd = depthM * 0.5f
    return listOf(
        WallSegment("${prefix}_w_n", -hw, -hd, hw, -hd, height = heightM),
        WallSegment("${prefix}_w_e", hw, -hd, hw, hd, height = heightM),
        WallSegment("${prefix}_w_s", hw, hd, -hw, hd, height = heightM),
        WallSegment("${prefix}_w_w", -hw, hd, -hw, -hd, height = heightM),
    )
}

@Serializable
data class SavedAppState(
    val favorites: Set<String> = emptySet(),
    val projects: List<RoomProject> = emptyList(),
    val activeProjectId: String? = null,
    val histories: Map<String, ProjectHistory> = emptyMap(),
)
