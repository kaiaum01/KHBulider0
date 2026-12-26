package com.example.bim

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.TakeoffCalculator
import com.example.data.model.CatalogItem
import com.example.data.model.RoomProject
import com.example.data.model.WallOpening
import com.example.data.model.WallSegment
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

data class IfcExportSummary(
    val file: File,
    val schema: String = "IFC4",
    val entityCount: Int,
    val storeyCount: Int,
    val wallCount: Int,
    val slabCount: Int,
    val doorCount: Int,
    val windowCount: Int,
    val furnishingCount: Int,
    val fileSizeBytes: Long,
)

/**
 * Generates a standards-compliant IFC4 (ISO 16739-1) STEP Physical File from a KHBuilder RoomProject.
 * Uses right-handed Z-up architectural coordinates (KHBuilder X -> X, KHBuilder Z -> -Y, KHBuilder Y -> Z)
 * with exact buildingSMART 22-char Base64 GlobalIds, spatial hierarchy, void/fill wall openings,
 * extruded solids (IfcExtrudedAreaSolid), materials, and Qto_/Pset_ engineering quantities.
 */
object IfcExporter {

    private const val IFC_B64_CHARS =
        "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz_$"

    private fun fmt(v: Double): String {
        val clean = if (kotlin.math.abs(v) < 1e-9) 0.0 else v
        return String.format(Locale.US, "%.4f", clean)
    }

    private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)

    private fun esc(raw: String): String {
        val normalized = raw
            .replace("\r", " ")
            .replace("\n", " ")
            .replace("'", "''")
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            when {
                ch.code in 32..126 -> sb.append(ch)
                ch.code in 160..255 -> sb.append("\\S\\").append((ch.code - 128).toChar())
                else -> sb.append("\\X2\\").append(ch.code.toString(16).uppercase(Locale.US).padStart(4, '0')).append("\\X0\\")
            }
        }
        return sb.toString()
    }

    /**
     * Deterministic buildingSMART 22-character compressed Base64 GUID derived from a seed string.
     */
    fun generateIfcGuid(seed: String): String {
        val md5 = MessageDigest.getInstance("MD5").digest(seed.toByteArray(Charsets.UTF_8))
        // Keep exact 128 bits as 16 unsigned bytes
        val bytes = IntArray(16) { md5[it].toInt() and 0xFF }
        val chars = CharArray(22)
        // First 2 chars encode byte[0]
        var num = bytes[0]
        chars[0] = IFC_B64_CHARS[(num ushr 6) and 0x03]
        chars[1] = IFC_B64_CHARS[num and 0x3F]
        var ci = 2
        var bi = 1
        while (bi < 16) {
            val triplet = (bytes[bi] shl 16) or (bytes[bi + 1] shl 8) or bytes[bi + 2]
            chars[ci++] = IFC_B64_CHARS[(triplet ushr 18) and 0x3F]
            chars[ci++] = IFC_B64_CHARS[(triplet ushr 12) and 0x3F]
            chars[ci++] = IFC_B64_CHARS[(triplet ushr 6) and 0x3F]
            chars[ci++] = IFC_B64_CHARS[triplet and 0x3F]
            bi += 3
        }
        return String(chars)
    }

    fun safeSlug(name: String): String =
        name.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "projeto_kh" }

    private class StepBuilder {
        private var nextId = 1
        private val lines = StringBuilder(16384)

        val count: Int get() = nextId - 1

        fun add(entity: String): Int {
            val id = nextId++
            lines.append('#').append(id).append('=').append(entity).append(";\n")
            return id
        }

        fun buildDataSection(): String = lines.toString()
    }

    fun exportToIfcFile(
        context: Context,
        project: RoomProject,
        catalogMap: Map<String, CatalogItem>,
        authorName: String = "Kaio Henrique",
        organization: String = "KH Engenharia - CREA-PR PR-232385/D",
    ): Result<IfcExportSummary> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "kh_bim_${safeSlug(project.name)}.ifc")

        val sb = StepBuilder()
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        val epoch = System.currentTimeMillis() / 1000L

        val levels = project.resolvedLevels()
        val takeoff = TakeoffCalculator.calculate(project, catalogMap)

        // Owner history & metadata
        val person = sb.add("IFCPERSON('KH','${esc(authorName)}',$,$,$,$,$,$)")
        val org = sb.add("IFCORGANIZATION('KH-ENG','${esc(organization)}','Engenharia Civil e BIM',$,$)")
        val personAndOrg = sb.add("IFCPERSONANDORGANIZATION(#$person,#$org,$)")
        val app = sb.add("IFCAPPLICATION(#$org,'${esc(BuildConfig.VERSION_NAME)}','KH Engenharia BIM','KHBuilder-IFC4')")
        val ownerHistory = sb.add("IFCOWNERHISTORY(#$personAndOrg,#$app,$,.ADDED.,$epoch,#$personAndOrg,#$app,$epoch)")

        // Geometry constants (IFC Z-up)
        val origin = sb.add("IFCCARTESIANPOINT((0.,0.,0.))")
        val dirZ = sb.add("IFCDIRECTION((0.,0.,1.))")
        val dirX = sb.add("IFCDIRECTION((1.,0.,0.))")
        val dirY = sb.add("IFCDIRECTION((0.,1.,0.))")
        val northRad = Math.toRadians(project.compassAngleDeg.toDouble())
        val trueNorth = sb.add("IFCDIRECTION((${fmt(sin(northRad))},${fmt(cos(northRad))}))")

        val worldPlacement = sb.add("IFCAXIS2PLACEMENT3D(#$origin,#$dirZ,#$dirX)")
        val modelContext = sb.add("IFCGEOMETRICREPRESENTATIONCONTEXT($,'Model',3,1.E-05,#$worldPlacement,#$trueNorth)")
        val bodySubCtx = sb.add("IFCGEOMETRICREPRESENTATIONSUBCONTEXT('Body','Model',*,*,*,*,#$modelContext,$,.MODEL_VIEW.,$)")
        val footprintSubCtx = sb.add("IFCGEOMETRICREPRESENTATIONSUBCONTEXT('FootPrint','Model',*,*,*,*,#$modelContext,$,.PLAN_VIEW.,$)")

        // SI Units (m, m2, m3, rad, kg)
        val unitLen = sb.add("IFCSIUNIT(*,.LENGTHUNIT.,$,.METRE.)")
        val unitArea = sb.add("IFCSIUNIT(*,.AREAUNIT.,$,.SQUARE_METRE.)")
        val unitVol = sb.add("IFCSIUNIT(*,.VOLUMEUNIT.,$,.CUBIC_METRE.)")
        val unitAngle = sb.add("IFCSIUNIT(*,.PLANEANGLEUNIT.,$,.RADIAN.)")
        val unitMass = sb.add("IFCSIUNIT(*,.MASSUNIT.,.KILO.,.GRAM.)")
        val unitTime = sb.add("IFCSIUNIT(*,.TIMEUNIT.,$,.SECOND.)")
        val unitAssign = sb.add("IFCUNITASSIGNMENT((#$unitLen,#$unitArea,#$unitVol,#$unitAngle,#$unitMass,#$unitTime))")

        // Spatial root: IfcProject -> IfcSite -> IfcBuilding
        val projectId = sb.add(
            "IFCPROJECT('${generateIfcGuid("proj_${project.id}")}',#$ownerHistory,'${esc(project.name)}'," +
                "'${esc(project.notes.ifBlank { "Modelo BIM exportado pelo KH Engenharia" })}',$,$,$,(#$modelContext),#$unitAssign)",
        )
        val sitePlacement = sb.add("IFCLOCALPLACEMENT($,#$worldPlacement)")
        val siteId = sb.add(
            "IFCSITE('${generateIfcGuid("site_${project.id}")}',#$ownerHistory,'Terreno KH','Umuarama - PR',$,#$sitePlacement,$,$,.ELEMENT.,$,$,$,$,$)",
        )
        val bldgPlacement = sb.add("IFCLOCALPLACEMENT(#$sitePlacement,#$worldPlacement)")
        val bldgDesc = buildString {
            append("Cliente: ").append(project.clientName.ifBlank { "Nao informado" })
            append(" | ").append(String.format(Locale.US, "%.2f x %.2f m (%.2f m2)", project.widthM, project.depthM, project.areaSqM))
        }
        val bldgId = sb.add(
            "IFCBUILDING('${generateIfcGuid("bldg_${project.id}")}',#$ownerHistory,'${esc(project.name)}','${esc(bldgDesc)}',$,#$bldgPlacement,$,$,.ELEMENT.,$,$,$)",
        )

        sb.add("IFCRELAGGREGATES('${generateIfcGuid("rel_proj_site_${project.id}")}',#$ownerHistory,$,$,#$projectId,(#$siteId))")
        sb.add("IFCRELAGGREGATES('${generateIfcGuid("rel_site_bldg_${project.id}")}',#$ownerHistory,$,$,#$siteId,(#$bldgId))")

        // Materials
        val matFloor = sb.add("IFCMATERIAL('Piso - ${esc(project.floorStyle.labelPt)}',$,'Revestimento de Piso')")
        val matWall = sb.add("IFCMATERIAL('Parede - ${esc(project.wallStyle.labelPt)}',$,'Alvenaria e Pintura')")
        val matDoor = sb.add("IFCMATERIAL('Madeira / Esquadria Porta',$,'Esquadria')")
        val matGlass = sb.add("IFCMATERIAL('Vidro / Aluminio Janela',$,'Esquadria')")
        val matFurn = sb.add("IFCMATERIAL('Mobiliario KHBuilder',$,'Mobiliario')")

        // Helper for local 3D box extruded solid centered in XY from Z=0..dz
        fun addBoxProductShape(w: Double, d: Double, h: Double): Int {
            val pt2d = sb.add("IFCCARTESIANPOINT((0.,0.))")
            val dir2d = sb.add("IFCDIRECTION((1.,0.))")
            val profPlace = sb.add("IFCAXIS2PLACEMENT2D(#$pt2d,#$dir2d)")
            val profile = sb.add("IFCRECTANGLEPROFILEDEF(.AREA.,$,#$profPlace,${fmt(w)},${fmt(d)})")
            val solid = sb.add("IFCEXTRUDEDAREASOLID(#$profile,#$worldPlacement,#$dirZ,${fmt(h)})")
            val rep = sb.add("IFCSHAPEREPRESENTATION(#$bodySubCtx,'Body','SweptSolid',(#$solid))")
            return sb.add("IFCPRODUCTDEFINITIONSHAPE($,$,(#$rep))")
        }

        fun floorShape(height: Double): Int {
            val points = project.outline
            if (points.size < 3) return addBoxProductShape(project.widthM.toDouble(), project.depthM.toDouble(), height)
            val vertices = points.map { p ->
                sb.add("IFCCARTESIANPOINT((${fmt(p.x.toDouble())},${fmt(-p.z.toDouble())}))")
            }
            val refs = (vertices + vertices.first()).joinToString(",") { "#$it" }
            val path = sb.add("IFCPOLYLINE(($refs))")
            val profile = sb.add("IFCARBITRARYCLOSEDPROFILEDEF(.AREA.,$,#$path)")
            val solid = sb.add("IFCEXTRUDEDAREASOLID(#$profile,#$worldPlacement,#$dirZ,${fmt(height)})")
            val rep = sb.add("IFCSHAPEREPRESENTATION(#$bodySubCtx,'Body','SweptSolid',(#$solid))")
            return sb.add("IFCPRODUCTDEFINITIONSHAPE($,$,(#$rep))")
        }

        fun addPlacement(parentPlacement: Int, x: Double, y: Double, z: Double, angleRad: Double): Int {
            val pt = sb.add("IFCCARTESIANPOINT((${fmt(x)},${fmt(y)},${fmt(z)}))")
            val refDir = sb.add("IFCDIRECTION((${fmt(cos(angleRad))},${fmt(sin(angleRad))},0.))")
            val axis = sb.add("IFCAXIS2PLACEMENT3D(#$pt,#$dirZ,#$refDir)")
            return sb.add("IFCLOCALPLACEMENT(#$parentPlacement,#$axis)")
        }

        fun addPset(targetElement: Int, seed: String, psetName: String, props: List<Pair<String, String>>) {
            val propIds = props.mapIndexed { idx, (k, v) ->
                sb.add("IFCPROPERTYSINGLEVALUE('${esc(k)}',$,$v,$)")
            }
            val refs = propIds.joinToString(",") { "#$it" }
            val psetId = sb.add("IFCPROPERTYSET('${generateIfcGuid("pset_$seed")}',#$ownerHistory,'${esc(psetName)}',$,($refs))")
            sb.add("IFCRELDEFINESBYPROPERTIES('${generateIfcGuid("rel_pset_$seed")}',#$ownerHistory,$,$,(#$targetElement),#$psetId)")
        }

        fun addQuantitySet(targetElement: Int, seed: String, qtoName: String, quantities: List<String>) {
            val qIds = quantities.map { sb.add(it) }
            val refs = qIds.joinToString(",") { "#$it" }
            val qtoId = sb.add("IFCELEMENTQUANTITY('${generateIfcGuid("qto_$seed")}',#$ownerHistory,'${esc(qtoName)}',$,'KH Engenharia',($refs))")
            sb.add("IFCRELDEFINESBYPROPERTIES('${generateIfcGuid("rel_qto_$seed")}',#$ownerHistory,$,$,(#$targetElement),#$qtoId)")
        }

        // Building-level engineering properties
        addPset(
            targetElement = bldgId,
            seed = "bldg_kh_${project.id}",
            psetName = "Pset_KH_Engenharia_Resumo",
            props = listOf(
                "ResponsavelTecnico" to "IFCTEXT('${esc(authorName)}')",
                "Empresa" to "IFCTEXT('${esc(organization)}')",
                "Cliente" to "IFCTEXT('${esc(project.clientName.ifBlank { "Nao informado" })}')",
                "AreaPisoTotal_m2" to "IFCAREAMEASURE(${fmt(takeoff.floorAreaSqM.toDouble())})",
                "AreaPisoComPerda_m2" to "IFCAREAMEASURE(${fmt(takeoff.floorAreaWithWasteSqM.toDouble())})",
                "AreaParedesLiquida_m2" to "IFCAREAMEASURE(${fmt(takeoff.netWallAreaSqM.toDouble())})",
                "TintaNecessaria_L" to "IFCREAL(${fmt2(takeoff.paintLitersNeeded.toDouble())})",
                "Galoes3_6L" to "IFCINTEGER(${takeoff.paintCans36L})",
                "OrcamentoEstimado_BRL" to "IFCREAL(${fmt2(takeoff.grandTotal.toDouble())})",
                "NorteMagnetico_Deg" to "IFCREAL(${fmt2(project.compassAngleDeg.toDouble())})",
            ),
        )

        val storeyIds = mutableListOf<Int>()
        val wallEntityIds = mutableListOf<Int>()
        val slabEntityIds = mutableListOf<Int>()
        val doorEntityIds = mutableListOf<Int>()
        val windowEntityIds = mutableListOf<Int>()
        val furnEntityIds = mutableListOf<Int>()

        levels.forEachIndexed { lvlIdx, lvl ->
            val storeyElev = lvl.elevationM.toDouble()
            val storeyPlacement = addPlacement(bldgPlacement, 0.0, 0.0, storeyElev, 0.0)
            val storeyId = sb.add(
                "IFCBUILDINGSTOREY('${generateIfcGuid("lvl_${project.id}_${lvl.id}")}',#$ownerHistory,'${esc(lvl.name)}'," +
                    "'Pavimento ${lvlIdx + 1}',$,#$storeyPlacement,$,$,.ELEMENT.,${fmt(storeyElev)})",
            )
            storeyIds += storeyId

            val containedElements = mutableListOf<Int>()

            // Space (IfcSpace) representing the floor area zone
            val spacePlacement = addPlacement(storeyPlacement, 0.0, 0.0, 0.0, 0.0)
            val spaceShape = floorShape(lvl.heightM.toDouble())
            val spaceId = sb.add(
                "IFCSPACE('${generateIfcGuid("space_${project.id}_${lvl.id}")}',#$ownerHistory,'${esc(project.name)} - ${esc(lvl.name)}'," +
                    "'Ambiente interno',$,#$spacePlacement,#$spaceShape,$,.ELEMENT.,.INTERNAL.,${fmt(storeyElev)})",
            )
            sb.add("IFCRELAGGREGATES('${generateIfcGuid("rel_st_sp_${lvl.id}")}',#$ownerHistory,$,$,#$storeyId,(#$spaceId))")
            val perimeter = if (project.outline.size < 3) 2.0 * (project.widthM + project.depthM)
                else project.outline.indices.sumOf { i ->
                    project.outline[i].distance(project.outline[(i + 1) % project.outline.size]).toDouble()
                }
            addQuantitySet(
                targetElement = spaceId,
                seed = "sp_${lvl.id}",
                qtoName = "Qto_SpaceBaseQuantities",
                quantities = listOf(
                    "IFCQUANTITYLENGTH('Height',$,$,${fmt(lvl.heightM.toDouble())},$)",
                    "IFCQUANTITYLENGTH('GrossPerimeter',$,$,${fmt(perimeter)},$)",
                    "IFCQUANTITYAREA('GrossFloorArea',$,$,${fmt(project.areaSqM.toDouble())},$)",
                    "IFCQUANTITYAREA('NetFloorArea',$,$,${fmt(project.areaSqM.toDouble())},$)",
                ),
            )

            // Slab (IfcSlab) positioned from Z = -0.15 to Z = 0.0
            val slabThick = 0.15
            val slabPlacement = addPlacement(storeyPlacement, 0.0, 0.0, -slabThick, 0.0)
            val slabShape = floorShape(slabThick)
            val slabId = sb.add(
                "IFCSLAB('${generateIfcGuid("slab_${project.id}_${lvl.id}")}',#$ownerHistory,'Laje/Piso - ${esc(lvl.name)}'," +
                    "'Acabamento: ${esc(project.floorStyle.labelPt)}',$,#$slabPlacement,#$slabShape,$,.FLOOR.)",
            )
            containedElements += slabId
            slabEntityIds += slabId
            addQuantitySet(
                targetElement = slabId,
                seed = "slab_${lvl.id}",
                qtoName = "Qto_SlabBaseQuantities",
                quantities = listOf(
                    "IFCQUANTITYLENGTH('Depth',$,$,${fmt(slabThick)},$)",
                    "IFCQUANTITYAREA('GrossArea',$,$,${fmt(project.areaSqM.toDouble())},$)",
                    "IFCQUANTITYVOLUME('GrossVolume',$,$,${fmt(project.areaSqM.toDouble() * slabThick)},$)",
                ),
            )

            // Walls + Void Openings + Doors/Windows
            lvl.walls.forEachIndexed { wIdx, wall: WallSegment ->
                val len = wall.length.toDouble().coerceAtLeast(0.05)
                val thick = wall.thickness.toDouble().coerceAtLeast(0.05)
                val height = wall.height.toDouble().coerceAtLeast(0.2)
                // KHBuilder (x, z) -> IFC (x, -z)
                val cx = wall.centerX.toDouble()
                val cy = -wall.centerZ.toDouble()
                val dx = (wall.x2 - wall.x1).toDouble()
                val dy = -(wall.z2 - wall.z1).toDouble()
                val angleIfc = kotlin.math.atan2(dy, dx)

                val wallPlacement = addPlacement(storeyPlacement, cx, cy, 0.0, angleIfc)
                val wallShape = addBoxProductShape(len, thick, height)
                val wallId = sb.add(
                    "IFCWALL('${generateIfcGuid("wall_${project.id}_${wall.id}")}',#$ownerHistory,'Parede ${wIdx + 1}'," +
                        "'Acabamento: ${esc(project.wallStyle.labelPt)}',$,#$wallPlacement,#$wallShape,'W-${lvlIdx + 1}-${wIdx + 1}',.SOLIDWALL.)",
                )
                containedElements += wallId
                wallEntityIds += wallId

                val wallOpenings = lvl.openings.filter { it.wallId == wall.id }
                val openingsArea = wallOpenings.sumOf { (it.widthM * it.heightM).toDouble() }
                val grossArea = len * height
                val netArea = (grossArea - openingsArea).coerceAtLeast(0.0)

                addPset(
                    targetElement = wallId,
                    seed = "w_p_${wall.id}",
                    psetName = "Pset_WallCommon",
                    props = listOf(
                        "Reference" to "IFCLABEL('W-${lvlIdx + 1}-${wIdx + 1}')",
                        "LoadBearing" to "IFCBOOLEAN(.T.)",
                        "IsExternal" to "IFCBOOLEAN(.F.)",
                    ),
                )
                addQuantitySet(
                    targetElement = wallId,
                    seed = "w_q_${wall.id}",
                    qtoName = "Qto_WallBaseQuantities",
                    quantities = listOf(
                        "IFCQUANTITYLENGTH('Length',$,$,${fmt(len)},$)",
                        "IFCQUANTITYLENGTH('Width',$,$,${fmt(thick)},$)",
                        "IFCQUANTITYLENGTH('Height',$,$,${fmt(height)},$)",
                        "IFCQUANTITYAREA('GrossSideArea',$,$,${fmt(grossArea)},$)",
                        "IFCQUANTITYAREA('NetSideArea',$,$,${fmt(netArea)},$)",
                        "IFCQUANTITYVOLUME('GrossVolume',$,$,${fmt(netArea * thick)},$)",
                    ),
                )

                // Openings belonging to this wall
                wallOpenings.forEach { op: WallOpening ->
                    val localX = (op.t.toDouble() - 0.5) * len
                    val opElev = op.elevationM.toDouble().coerceAtLeast(0.0)
                    val opW = op.widthM.toDouble().coerceAtLeast(0.2)
                    val opH = op.heightM.toDouble().coerceAtLeast(0.2)

                    val opPlacement = addPlacement(wallPlacement, localX, 0.0, opElev, 0.0)
                    val opShape = addBoxProductShape(opW, thick + 0.04, opH)
                    val openingId = sb.add(
                        "IFCOPENINGELEMENT('${generateIfcGuid("op_${project.id}_${op.id}")}',#$ownerHistory," +
                            "'Vao ${esc(op.type.labelPt)}',$,$,#$opPlacement,#$opShape,$,.OPENING.)",
                    )
                    sb.add("IFCRELVOIDSELEMENT('${generateIfcGuid("void_${op.id}")}',#$ownerHistory,$,$,#$wallId,#$openingId)")

                    val fillPlacement = addPlacement(opPlacement, 0.0, 0.0, 0.0, 0.0)
                    val fillShape = addBoxProductShape(opW, if (op.type.isDoor) 0.05 else 0.04, opH)
                    val elemId = if (op.type.isDoor) {
                        val id = sb.add(
                            "IFCDOOR('${generateIfcGuid("door_${project.id}_${op.id}")}',#$ownerHistory," +
                                "'${esc(op.type.labelPt)}',$,$,#$fillPlacement,#$fillShape,'D-${op.id.takeLast(4)}'," +
                                "${fmt(opH)},${fmt(opW)},.DOOR.,.SINGLE_SWING_LEFT.,$)",
                        )
                        doorEntityIds += id
                        addQuantitySet(
                            id, "dr_${op.id}", "Qto_DoorBaseQuantities",
                            listOf(
                                "IFCQUANTITYLENGTH('Width',$,$,${fmt(opW)},$)",
                                "IFCQUANTITYLENGTH('Height',$,$,${fmt(opH)},$)",
                                "IFCQUANTITYAREA('Area',$,$,${fmt(opW * opH)},$)",
                            ),
                        )
                        id
                    } else {
                        val id = sb.add(
                            "IFCWINDOW('${generateIfcGuid("win_${project.id}_${op.id}")}',#$ownerHistory," +
                                "'${esc(op.type.labelPt)}',$,$,#$fillPlacement,#$fillShape,'J-${op.id.takeLast(4)}'," +
                                "${fmt(opH)},${fmt(opW)},.WINDOW.,.SINGLE_PANEL.,$)",
                        )
                        windowEntityIds += id
                        addQuantitySet(
                            id, "wn_${op.id}", "Qto_WindowBaseQuantities",
                            listOf(
                                "IFCQUANTITYLENGTH('Width',$,$,${fmt(opW)},$)",
                                "IFCQUANTITYLENGTH('Height',$,$,${fmt(opH)},$)",
                                "IFCQUANTITYAREA('Area',$,$,${fmt(opW * opH)},$)",
                            ),
                        )
                        id
                    }
                    sb.add("IFCRELFILLSELEMENT('${generateIfcGuid("fill_${op.id}")}',#$ownerHistory,$,$,#$openingId,#$elemId)")
                    containedElements += elemId
                }
            }

            // Furniture / Equipment (IfcFurnishingElement)
            lvl.items.forEachIndexed { idx, placed ->
                val cat = catalogMap[placed.modelId]
                val fw = ((cat?.widthM ?: 0.6f) * placed.scale).toDouble().coerceAtLeast(0.08)
                val fd = ((cat?.depthM ?: 0.6f) * placed.scale).toDouble().coerceAtLeast(0.08)
                val fh = ((cat?.heightM ?: 0.7f) * placed.scale).toDouble().coerceAtLeast(0.08)
                val fx = placed.x.toDouble()
                val fy = -placed.z.toDouble()
                val fz = placed.yOffset.toDouble().coerceAtLeast(0.0)
                val rotRad = Math.toRadians(placed.rotationDeg.toDouble())

                val furnPlacement = addPlacement(storeyPlacement, fx, fy, fz, rotRad)
                val furnShape = addBoxProductShape(fw, fd, fh)
                val label = cat?.namePt ?: placed.modelId
                val furnId = sb.add(
                    "IFCFURNISHINGELEMENT('${generateIfcGuid("furn_${project.id}_${placed.instanceId}")}',#$ownerHistory," +
                        "'${esc(label)}','${esc(cat?.categoryPt ?: "Mobiliario")}',$,#$furnPlacement,#$furnShape,'F-${lvlIdx + 1}-${idx + 1}')",
                )
                containedElements += furnId
                furnEntityIds += furnId

                val unitPrice = project.budget.customItemPrices[placed.modelId]?.toDouble() ?: 0.0
                addPset(
                    targetElement = furnId,
                    seed = "f_${placed.instanceId}",
                    psetName = "Pset_KH_Engenharia_Item",
                    props = listOf(
                        "CatalogId" to "IFCLABEL('${esc(placed.modelId)}')",
                        "Categoria" to "IFCTEXT('${esc(cat?.categoryPt ?: "Geral")}')",
                        "Dimensoes" to "IFCTEXT('${esc(cat?.dimensionsLabel ?: "")}')",
                        "PrecoUnitario_BRL" to "IFCREAL(${fmt2(unitPrice)})",
                    ),
                )
            }

            if (containedElements.isNotEmpty()) {
                val refs = containedElements.joinToString(",") { "#$it" }
                sb.add(
                    "IFCRELCONTAINEDINSPATIALSTRUCTURE('${generateIfcGuid("rel_cont_${project.id}_${lvl.id}")}',#$ownerHistory," +
                        "'Contencao ${esc(lvl.name)}',$,($refs),#$storeyId)",
                )
            }
        }

        if (storeyIds.isNotEmpty()) {
            val refs = storeyIds.joinToString(",") { "#$it" }
            sb.add("IFCRELAGGREGATES('${generateIfcGuid("rel_bldg_st_${project.id}")}',#$ownerHistory,$,$,#$bldgId,($refs))")
        }

        // Material associations
        fun associateMaterial(materialId: Int, targets: List<Int>, seed: String) {
            if (targets.isEmpty()) return
            val refs = targets.joinToString(",") { "#$it" }
            sb.add("IFCRELASSOCIATESMATERIAL('${generateIfcGuid("mat_$seed")}',#$ownerHistory,$,$,($refs),#$materialId)")
        }
        associateMaterial(matFloor, slabEntityIds, "floor_${project.id}")
        associateMaterial(matWall, wallEntityIds, "wall_${project.id}")
        associateMaterial(matDoor, doorEntityIds, "door_${project.id}")
        associateMaterial(matGlass, windowEntityIds, "win_${project.id}")
        associateMaterial(matFurn, furnEntityIds, "furn_${project.id}")

        val header = """ISO-10303-21;
HEADER;
FILE_DESCRIPTION(('ViewDefinition [CoordinationView]'),'2;1');
FILE_NAME('${esc(file.name)}','$nowIso',('${esc(authorName)}'),('${esc(organization)}'),'KH Engenharia IFC4 Engine','KH Engenharia v${esc(BuildConfig.VERSION_NAME)}','');
FILE_SCHEMA(('IFC4'));
ENDSEC;
DATA;
"""
        val footer = """ENDSEC;
END-ISO-10303-21;
"""
        file.writeText(header + sb.buildDataSection() + footer, Charsets.UTF_8)

        IfcExportSummary(
            file = file,
            schema = "IFC4",
            entityCount = sb.count,
            storeyCount = storeyIds.size,
            wallCount = wallEntityIds.size,
            slabCount = slabEntityIds.size,
            doorCount = doorEntityIds.size,
            windowCount = windowEntityIds.size,
            furnishingCount = furnEntityIds.size,
            fileSizeBytes = file.length(),
        )
    }

    fun shareIfcFile(context: Context, summary: IfcExportSummary, projectName: String): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", summary.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Modelo BIM IFC4 — $projectName (KH Engenharia)")
            putExtra(
                Intent.EXTRA_TEXT,
                "Arquivo BIM IFC4 (${summary.wallCount} paredes, ${summary.doorCount} portas, ${summary.windowCount} janelas, ${summary.slabCount} lajes, ${summary.furnishingCount} itens). Compatível com Revit, ArchiCAD, BIMvision, FreeCAD e BlenderBIM.",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Exportar Arquivo BIM (.IFC)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        Unit
    }
}
