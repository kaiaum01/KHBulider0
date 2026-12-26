package com.example.data.model

import java.util.UUID

enum class PropertyTemplate(
    val titlePt: String,
    val subtitlePt: String,
    val widthM: Float,
    val depthM: Float,
    val heightM: Float,
) {
    EMPTY_ROOM(
        titlePt = "Ambiente Livre",
        subtitlePt = "4 paredes externas prontas para desenhar",
        widthM = 5.0f,
        depthM = 4.6f,
        heightM = 2.7f,
    ),
    STUDIO_LOFT(
        titlePt = "Studio / Loft",
        subtitlePt = "7,0 × 5,5 m · living integrado + banho",
        widthM = 7.0f,
        depthM = 5.5f,
        heightM = 2.8f,
    ),
    HOUSE_2BR(
        titlePt = "Casa 2 Quartos",
        subtitlePt = "10,0 × 7,5 m · sala, cozinha, 2Q e WC",
        widthM = 10.0f,
        depthM = 7.5f,
        heightM = 2.8f,
    ),
    RESIDENCE_3BR(
        titlePt = "Residência 3 Suítes",
        subtitlePt = "12,5 × 9,0 m · living amplo + 3 dorm.",
        widthM = 12.5f,
        depthM = 9.0f,
        heightM = 2.9f,
    ),
    COMMERCIAL_OFFICE(
        titlePt = "Sala Comercial",
        subtitlePt = "9,0 × 6,5 m · recepção, reunião e WC",
        widthM = 9.0f,
        depthM = 6.5f,
        heightM = 3.0f,
    ),
}

fun buildTemplateLevel(
    prefix: String,
    template: PropertyTemplate,
    levelName: String = "Térreo",
): FloorLevel {
    val hw = template.widthM * 0.5f
    val hd = template.depthM * 0.5f
    val h = template.heightM

    fun wid(tag: String) = "${prefix}_w_${tag}"
    fun oid(tag: String) = "${prefix}_op_${tag}"
    fun lid(tag: String) = "${prefix}_lbl_${tag}"

    val perimeter = listOf(
        WallSegment(wid("n"), -hw, -hd, hw, -hd, thickness = 0.16f, height = h),
        WallSegment(wid("e"), hw, -hd, hw, hd, thickness = 0.16f, height = h),
        WallSegment(wid("s"), hw, hd, -hw, hd, thickness = 0.16f, height = h),
        WallSegment(wid("w"), -hw, hd, -hw, -hd, thickness = 0.16f, height = h),
    )

    val walls = mutableListOf<WallSegment>().apply { addAll(perimeter) }
    val openings = mutableListOf<WallOpening>()
    val labels = mutableListOf<PlanLabel>()

    when (template) {
        PropertyTemplate.EMPTY_ROOM -> {
            openings += WallOpening(oid("d_main"), wid("s"), OpeningType.DOOR, t = 0.5f)
            openings += WallOpening(oid("win_n"), wid("n"), OpeningType.WINDOW, t = 0.5f)
        }

        PropertyTemplate.STUDIO_LOFT -> {
            // Bathroom in top-right corner
            val bathX = hw - 2.2f
            val bathZ = -hd + 2.4f
            walls += WallSegment(wid("b_v"), bathX, -hd, bathX, bathZ, thickness = 0.12f, height = h)
            walls += WallSegment(wid("b_h"), bathX, bathZ, hw, bathZ, thickness = 0.12f, height = h)

            openings += WallOpening(oid("d_entry"), wid("s"), OpeningType.DOOR, t = 0.65f)
            openings += WallOpening(oid("d_bath"), wid("b_v"), OpeningType.DOOR, t = 0.72f)
            openings += WallOpening(oid("w_living"), wid("w"), OpeningType.WIDE_WINDOW, t = 0.5f)
            openings += WallOpening(oid("w_bath"), wid("n"), OpeningType.WINDOW, t = 0.85f)

            labels += PlanLabel(lid("living"), "Living / Dorm.", -1.1f, 0.2f)
            labels += PlanLabel(lid("bath"), "Banheiro", bathX + 1.1f, -hd + 1.2f)
            labels += PlanLabel(lid("kitchen"), "Cozinha", 1.8f, 1.3f)
        }

        PropertyTemplate.HOUSE_2BR -> {
            // Left column: 2 bedrooms; Right side: living/kitchen + bath
            val splitX = -hw + 4.0f
            val midLeftZ = 0f
            walls += WallSegment(wid("div_v"), splitX, -hd, splitX, hd, thickness = 0.14f, height = h)
            walls += WallSegment(wid("br_div"), -hw, midLeftZ, splitX, midLeftZ, thickness = 0.12f, height = h)
            // Bathroom top-right
            val bathX = hw - 2.6f
            val bathZ = -hd + 2.4f
            walls += WallSegment(wid("wc_v"), bathX, -hd, bathX, bathZ, thickness = 0.12f, height = h)
            walls += WallSegment(wid("wc_h"), bathX, bathZ, hw, bathZ, thickness = 0.12f, height = h)

            openings += WallOpening(oid("d_entry"), wid("s"), OpeningType.DOOR, t = 0.35f)
            openings += WallOpening(oid("d_br1"), wid("div_v"), OpeningType.DOOR, t = 0.25f)
            openings += WallOpening(oid("d_br2"), wid("div_v"), OpeningType.DOOR, t = 0.75f)
            openings += WallOpening(oid("d_wc"), wid("wc_h"), OpeningType.DOOR, t = 0.45f)
            openings += WallOpening(oid("w_br1"), wid("w"), OpeningType.WINDOW, t = 0.75f)
            openings += WallOpening(oid("w_br2"), wid("w"), OpeningType.WINDOW, t = 0.25f)
            openings += WallOpening(oid("w_liv"), wid("e"), OpeningType.WIDE_WINDOW, t = 0.65f)
            openings += WallOpening(oid("w_kit"), wid("n"), OpeningType.WINDOW, t = 0.55f)

            labels += PlanLabel(lid("br1"), "Quarto 1", -hw + 2.0f, -hd + 1.9f)
            labels += PlanLabel(lid("br2"), "Quarto 2", -hw + 2.0f, hd - 1.9f)
            labels += PlanLabel(lid("wc"), "Banho", bathX + 1.3f, -hd + 1.2f)
            labels += PlanLabel(lid("liv"), "Sala / Cozinha", splitX + 2.6f, 1.3f)
        }

        PropertyTemplate.RESIDENCE_3BR -> {
            // Intimate wing on left (3 rooms), social wing on right
            val wingX = -hw + 4.4f
            walls += WallSegment(wid("wing"), wingX, -hd, wingX, hd, thickness = 0.14f, height = h)
            walls += WallSegment(wid("r1"), -hw, -hd + 3.0f, wingX, -hd + 3.0f, thickness = 0.12f, height = h)
            walls += WallSegment(wid("r2"), -hw, -hd + 6.0f, wingX, -hd + 6.0f, thickness = 0.12f, height = h)
            // Social / Kitchen divider + lavabo
            val kitZ = -hd + 3.4f
            walls += WallSegment(wid("kit"), wingX + 2.0f, kitZ, hw, kitZ, thickness = 0.12f, height = h)
            val wcX = hw - 2.4f
            walls += WallSegment(wid("wc"), wcX, -hd, wcX, kitZ, thickness = 0.12f, height = h)

            openings += WallOpening(oid("d_main"), wid("s"), OpeningType.DOUBLE_DOOR, t = 0.35f)
            openings += WallOpening(oid("d_r1"), wid("wing"), OpeningType.DOOR, t = 0.2f)
            openings += WallOpening(oid("d_r2"), wid("wing"), OpeningType.DOOR, t = 0.5f)
            openings += WallOpening(oid("d_r3"), wid("wing"), OpeningType.DOOR, t = 0.8f)
            openings += WallOpening(oid("d_wc"), wid("wc"), OpeningType.DOOR, t = 0.72f)
            openings += WallOpening(oid("w_r1"), wid("w"), OpeningType.WINDOW, t = 0.83f)
            openings += WallOpening(oid("w_r2"), wid("w"), OpeningType.WINDOW, t = 0.5f)
            openings += WallOpening(oid("w_r3"), wid("w"), OpeningType.WINDOW, t = 0.17f)
            openings += WallOpening(oid("w_liv"), wid("e"), OpeningType.WIDE_WINDOW, t = 0.65f)
            openings += WallOpening(oid("w_kit"), wid("n"), OpeningType.WINDOW, t = 0.62f)

            labels += PlanLabel(lid("s1"), "Suíte Master", -hw + 2.2f, -hd + 1.5f)
            labels += PlanLabel(lid("s2"), "Dormitório 2", -hw + 2.2f, -hd + 4.5f)
            labels += PlanLabel(lid("s3"), "Dormitório 3", -hw + 2.2f, -hd + 7.5f)
            labels += PlanLabel(lid("kit"), "Cozinha Gourmet", wingX + 2.6f, -hd + 1.7f)
            labels += PlanLabel(lid("wc"), "Banho", wcX + 1.2f, -hd + 1.7f)
            labels += PlanLabel(lid("liv"), "Living Integrado", wingX + 4.0f, 1.8f)
        }

        PropertyTemplate.COMMERCIAL_OFFICE -> {
            // Reception front, Meeting room top-left, Office top-right, WC bottom-right
            val meetZ = 0.3f
            walls += WallSegment(wid("mid_h"), -hw, meetZ, 1.2f, meetZ, thickness = 0.12f, height = h)
            walls += WallSegment(wid("mid_v"), -0.3f, -hd, -0.3f, meetZ, thickness = 0.12f, height = h)
            val wcX = hw - 2.2f
            val wcZ = hd - 2.2f
            walls += WallSegment(wid("wc_v"), wcX, wcZ, wcX, hd, thickness = 0.12f, height = h)
            walls += WallSegment(wid("wc_h"), wcX, wcZ, hw, wcZ, thickness = 0.12f, height = h)

            openings += WallOpening(oid("d_entry"), wid("s"), OpeningType.DOUBLE_DOOR, t = 0.65f)
            openings += WallOpening(oid("d_meet"), wid("mid_h"), OpeningType.DOOR, t = 0.42f)
            openings += WallOpening(oid("d_dir"), wid("mid_h"), OpeningType.DOOR, t = 0.85f)
            openings += WallOpening(oid("d_wc"), wid("wc_h"), OpeningType.DOOR, t = 0.45f)
            openings += WallOpening(oid("w_f"), wid("n"), OpeningType.WIDE_WINDOW, t = 0.5f)
            openings += WallOpening(oid("w_e"), wid("e"), OpeningType.WIDE_WINDOW, t = 0.3f)

            labels += PlanLabel(lid("rec"), "Recepção", -1.2f, 1.8f)
            labels += PlanLabel(lid("meet"), "Sala de Reunião", -hw + 2.1f, -hd + 1.8f)
            labels += PlanLabel(lid("dir"), "Diretoria", 2.0f, -hd + 1.8f)
            labels += PlanLabel(lid("wc"), "WC", wcX + 1.1f, wcZ + 1.1f)
        }
    }

    return FloorLevel(
        id = "${prefix}_lvl_${UUID.randomUUID().toString().take(4)}",
        name = levelName,
        elevationM = 0f,
        heightM = h,
        walls = walls,
        openings = openings,
        labels = labels,
    )
}
