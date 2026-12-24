package com.example.data

import com.example.data.model.CatalogItem
import com.example.data.model.OpeningType
import com.example.data.model.RoomProject
import kotlin.math.ceil

data class FurnitureCountLine(
    val modelId: String,
    val namePt: String,
    val categoryPt: String,
    val dimensionsLabel: String,
    val quantity: Int,
    val unitPrice: Float,
) {
    val subtotal: Float get() = quantity * unitPrice
}

data class OpeningCountLine(
    val type: OpeningType,
    val quantity: Int,
    val areaSqM: Float,
    val unitPrice: Float,
) {
    val subtotal: Float get() = quantity * unitPrice
}

data class ProjectTakeoff(
    val levelCount: Int,
    val floorAreaSqM: Float,
    val floorAreaWithWasteSqM: Float,
    val wallLinearM: Float,
    val baseboardLinearM: Float,
    val grossWallAreaSqM: Float,
    val openingsAreaSqM: Float,
    val netWallAreaSqM: Float,
    val paintLitersNeeded: Float,
    val paintCans36L: Int,
    val doorCount: Int,
    val windowCount: Int,
    val openingLines: List<OpeningCountLine>,
    val furnitureLines: List<FurnitureCountLine>,
    val floorCost: Float,
    val wallPaintCost: Float,
    val openingsCost: Float,
    val furnitureCost: Float,
    val grandTotal: Float,
)

object TakeoffCalculator {

    fun calculate(project: RoomProject, catalogMap: Map<String, CatalogItem>): ProjectTakeoff {
        val levels = project.resolvedLevels()
        val budget = project.budget

        val floorArea = project.areaSqM * levels.size
        val floorWithWaste = floorArea * (1f + budget.floorWastePercent / 100f)

        var wallLinear = 0f
        var grossWallArea = 0f
        var openingsArea = 0f
        var doorLinearSubtract = 0f
        var doorCount = 0
        var windowCount = 0

        val openingGroups = HashMap<OpeningType, MutableList<Float>>()
        val itemCounts = HashMap<String, Int>()

        for (lvl in levels) {
            for (wall in lvl.walls) {
                val len = wall.length
                wallLinear += len
                grossWallArea += len * wall.height
            }
            for (op in lvl.openings) {
                val area = op.widthM * op.heightM
                openingsArea += area
                if (op.type.isDoor) {
                    doorCount++
                    doorLinearSubtract += op.widthM
                } else {
                    windowCount++
                }
                openingGroups.getOrPut(op.type) { mutableListOf() }.add(area)
            }
            for (placed in lvl.items) {
                itemCounts[placed.modelId] = (itemCounts[placed.modelId] ?: 0) + 1
            }
        }

        // Paintable area (internal face estimate: 1× net wall surface; subtract doors & windows)
        val netWallArea = (grossWallArea - openingsArea).coerceAtLeast(0f)
        val baseboardLinear = (wallLinear - doorLinearSubtract).coerceAtLeast(0f)
        val coverage = budget.paintCoverageSqMPerLiter.coerceAtLeast(1f)
        val paintLiters = (netWallArea * budget.paintCoats) / coverage
        val paintCans = if (paintLiters > 0f) ceil(paintLiters / 3.6f).toInt() else 0

        val openingLines = openingGroups.entries
            .sortedBy { it.key.ordinal }
            .map { (type, areas) ->
                val unitPrice = if (type.isDoor) budget.doorUnitPrice else budget.windowUnitPrice
                OpeningCountLine(
                    type = type,
                    quantity = areas.size,
                    areaSqM = areas.sum(),
                    unitPrice = unitPrice,
                )
            }

        val furnitureLines = itemCounts.entries
            .mapNotNull { (modelId, qty) ->
                val cat = catalogMap[modelId] ?: return@mapNotNull null
                FurnitureCountLine(
                    modelId = modelId,
                    namePt = cat.namePt,
                    categoryPt = cat.categoryPt,
                    dimensionsLabel = cat.dimensionsLabel,
                    quantity = qty,
                    unitPrice = budget.customItemPrices[modelId] ?: 0f,
                )
            }
            .sortedWith(compareBy({ it.categoryPt }, { it.namePt }))

        val floorCost = floorWithWaste * budget.floorPricePerSqM
        val wallPaintCost = netWallArea * budget.wallPaintPricePerSqM
        val openingsCost = openingLines.sumOf { it.subtotal.toDouble() }.toFloat()
        val furnitureCost = furnitureLines.sumOf { it.subtotal.toDouble() }.toFloat()
        val grandTotal = floorCost + wallPaintCost + openingsCost + furnitureCost

        return ProjectTakeoff(
            levelCount = levels.size,
            floorAreaSqM = floorArea,
            floorAreaWithWasteSqM = floorWithWaste,
            wallLinearM = wallLinear,
            baseboardLinearM = baseboardLinear,
            grossWallAreaSqM = grossWallArea,
            openingsAreaSqM = openingsArea,
            netWallAreaSqM = netWallArea,
            paintLitersNeeded = paintLiters,
            paintCans36L = paintCans,
            doorCount = doorCount,
            windowCount = windowCount,
            openingLines = openingLines,
            furnitureLines = furnitureLines,
            floorCost = floorCost,
            wallPaintCost = wallPaintCost,
            openingsCost = openingsCost,
            furnitureCost = furnitureCost,
            grandTotal = grandTotal,
        )
    }
}
