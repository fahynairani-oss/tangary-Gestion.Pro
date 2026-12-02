package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*

enum class TangaryLogoVariant {
    PRINCIPAL,
    HORIZONTAL,
    MONOCHROME,
    DARK_BG,
    LIGHT_BG
}

/**
 * Emblème géométrique vectoriel du caméléon Tangary avec déclinaisons de marque.
 */
@Composable
fun TangaryChameleonEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    variant: TangaryLogoVariant = TangaryLogoVariant.PRINCIPAL
) {
    val bgColor = when (variant) {
        TangaryLogoVariant.PRINCIPAL, TangaryLogoVariant.DARK_BG -> MidnightBlue800
        TangaryLogoVariant.LIGHT_BG -> PureWhite
        TangaryLogoVariant.MONOCHROME -> Color.Transparent
        TangaryLogoVariant.HORIZONTAL -> MidnightBlue800
    }
    val bodyColor = when (variant) {
        TangaryLogoVariant.MONOCHROME -> MaterialTheme.colorScheme.onSurface
        else -> Emerald500
    }
    val accentColor = when (variant) {
        TangaryLogoVariant.MONOCHROME -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        else -> Gold500
    }
    val eyeBg = when (variant) {
        TangaryLogoVariant.LIGHT_BG -> MidnightBlue800
        TangaryLogoVariant.MONOCHROME -> MaterialTheme.colorScheme.surface
        else -> MidnightBlue900
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.26f))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.14f)) {
            val w = this.size.width
            val h = this.size.height

            // Anneau géométrique stratégique
            drawRoundRect(
                color = accentColor.copy(alpha = 0.35f),
                topLeft = Offset(0f, 0f),
                size = Size(w, h),
                cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
                style = Stroke(width = w * 0.045f)
            )

            // Crête & dos du caméléon stylisé
            val bodyPath = Path().apply {
                moveTo(w * 0.22f, h * 0.68f)
                cubicTo(
                    w * 0.14f, h * 0.40f,
                    w * 0.42f, h * 0.18f,
                    w * 0.68f, h * 0.26f
                )
                lineTo(w * 0.84f, h * 0.38f)
                lineTo(w * 0.72f, h * 0.49f)
                cubicTo(
                    w * 0.56f, h * 0.47f,
                    w * 0.46f, h * 0.56f,
                    w * 0.48f, h * 0.72f
                )
                close()
            }
            drawPath(path = bodyPath, color = bodyColor)

            // Spirale de queue (symbole d'adaptation & de maîtrise cyclique)
            drawArc(
                color = accentColor,
                startAngle = 90f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(w * 0.16f, h * 0.54f),
                size = Size(w * 0.34f, h * 0.34f),
                style = Stroke(width = w * 0.075f, cap = StrokeCap.Round)
            )

            // Noeuds de données sur la crête
            drawCircle(
                color = accentColor,
                radius = w * 0.045f,
                center = Offset(w * 0.38f, h * 0.31f)
            )
            drawCircle(
                color = accentColor,
                radius = w * 0.045f,
                center = Offset(w * 0.52f, h * 0.25f)
            )

            // Oeil vigilant (vision stratégique 360°)
            drawCircle(
                color = eyeBg,
                radius = w * 0.095f,
                center = Offset(w * 0.68f, h * 0.36f)
            )
            drawCircle(
                color = accentColor,
                radius = w * 0.048f,
                center = Offset(w * 0.69f, h * 0.36f)
            )
        }
    }
}

@Composable
fun TangaryHorizontalLogo(
    modifier: Modifier = Modifier,
    darkBackground: Boolean = true,
    showMotto: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_tangary_emblem),
            contentDescription = "Logo officiel Tangary",
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop
        )
        Column {
            Text(
                text = androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = if (darkBackground) PureWhite else MidnightBlue800,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    append("TANGARY ")
                    pop()
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = Gold400,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    append("GESTION.PRO")
                    pop()
                },
                style = MaterialTheme.typography.titleMedium.copy(
                    letterSpacing = 0.6.sp
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (showMotto) {
                Text(
                    text = "Observer. Organiser. Gérer. Évoluer.",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (darkBackground) Emerald100 else SoftGray500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TangaryHeroBanner(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MidnightBlue800,
        tonalElevation = 4.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_tangary_banner),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.35f
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MidnightBlue900.copy(alpha = 0.94f),
                                MidnightBlue800.copy(alpha = 0.78f),
                                Emerald700.copy(alpha = 0.48f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    TangaryHorizontalLogo(darkBackground = true, showMotto = false)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Emerald100
                    )
                }
                if (trailingContent != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    trailingContent()
                }
            }
        }
    }
}
