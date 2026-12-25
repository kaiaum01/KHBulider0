package com.example.ui.kh

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.KhBorder
import com.example.ui.theme.KhDanger
import com.example.ui.theme.KhDangerContainer
import com.example.ui.theme.KhEyebrowColor
import com.example.ui.theme.KhInfo
import com.example.ui.theme.KhInfoContainer
import com.example.ui.theme.KhMetalStop1
import com.example.ui.theme.KhMetalStop2
import com.example.ui.theme.KhMetalStop3
import com.example.ui.theme.KhMetalStop4
import com.example.ui.theme.KhMetalStop5
import com.example.ui.theme.KhSage
import com.example.ui.theme.KhSageContainer
import com.example.ui.theme.KhSuccess
import com.example.ui.theme.KhSuccessContainer
import com.example.ui.theme.KhSurface
import com.example.ui.theme.KhTextMuted
import com.example.ui.theme.KhTextPrimary
import com.example.ui.theme.KhTextSecondary
import com.example.ui.theme.KhWarning
import com.example.ui.theme.KhWarningContainer

@Composable
fun KhEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = KhEyebrowColor,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(1.dp)
                .background(color.copy(alpha = 0.7f)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun KhMetallicWordmark(
    text: String,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    modifier: Modifier = Modifier,
) {
    val brush = Brush.linearGradient(
        colors = listOf(KhMetalStop1, KhMetalStop2, KhMetalStop3, KhMetalStop4, KhMetalStop5),
    )
    Text(
        text = text,
        style = style.copy(brush = brush),
        modifier = modifier,
    )
}

@Composable
fun KhOfflineBanner(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    Surface(
        color = KhWarningContainer,
        border = BorderStroke(1.dp, KhWarning.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = "Sem conexão",
                tint = KhWarning,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Modo offline — alterações sincronizam automaticamente ao reconectar.",
                style = MaterialTheme.typography.bodySmall,
                color = KhTextPrimary,
            )
        }
    }
}

enum class KhBadgeTone { NEUTRAL, SAGE, SUCCESS, WARNING, DANGER, INFO }

@Composable
fun KhStatusPill(
    label: String,
    tone: KhBadgeTone = KhBadgeTone.NEUTRAL,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = when (tone) {
        KhBadgeTone.SAGE -> KhSageContainer to KhSage
        KhBadgeTone.SUCCESS -> KhSuccessContainer to KhSuccess
        KhBadgeTone.WARNING -> KhWarningContainer to KhWarning
        KhBadgeTone.DANGER -> KhDangerContainer to KhDanger
        KhBadgeTone.INFO -> KhInfoContainer to KhInfo
        KhBadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerHigh to KhTextSecondary
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

fun statusToneFor(raw: String): KhBadgeTone = when (raw) {
    "concluido", "aprovada", "aprovado", "assinado", "paga", "convertida" -> KhBadgeTone.SUCCESS
    "em_andamento", "enviada", "aguardando_assinatura" -> KhBadgeTone.INFO
    "pendente", "em_analise", "aguardando_cliente", "aguardando_prefeitura", "recebida", "media" -> KhBadgeTone.WARNING
    "recusada", "cancelado", "alta", "critica", "vencida" -> KhBadgeTone.DANGER
    else -> KhBadgeTone.NEUTRAL
}

@Composable
fun KhMetricCard(
    label: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accent: Color = KhSage,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = KhSurface,
            border = BorderStroke(1.dp, KhBorder),
            modifier = modifier,
        ) {
            KhMetricCardContent(label, value, subtitle, icon, accent)
        }
    } else {
        Surface(
            shape = shape,
            color = KhSurface,
            border = BorderStroke(1.dp, KhBorder),
            modifier = modifier,
        ) {
            KhMetricCardContent(label, value, subtitle, icon, accent)
        }
    }
}

@Composable
private fun KhMetricCardContent(
    label: String,
    value: String,
    subtitle: String?,
    icon: ImageVector?,
    accent: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                color = KhTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = KhTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun KhSectionHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            KhEyebrow(eyebrow)
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = KhTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun KhEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = KhSurface,
        border = BorderStroke(1.dp, KhBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = KhSage,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = KhTextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = KhTextSecondary,
            )
            if (action != null) {
                Spacer(Modifier.height(4.dp))
                action()
            }
        }
    }
}
