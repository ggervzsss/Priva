package app.priva.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

// Static gradients only. No layer capture or sampling from the vault behind the chrome.
@Composable private fun Modifier.glassTint(header: Boolean = false): Modifier {
    val tint = colors.surface
    val shade = if (header) .012f else .045f
    val shine = if (dark) .14f else .64f
    return background(Brush.linearGradient(listOf(
        Color.White.copy(shine), tint.copy(.12f), tint.copy(.4f), Color.White.copy(shine * .35f)
    ))).background(Brush.verticalGradient(listOf(
        Color.White.copy(shine * .7f), Color.Transparent, colors.onSurface.copy(shade), tint.copy(.22f)
    )))
}

@Composable fun Glass(content: @Composable RowScope.() -> Unit) {
    val solid = ui.appearance.solid
    val base = if (solid) Modifier.background(colors.surface) else
        Modifier.background(Brush.horizontalGradient(listOf(colors.primaryContainer,colors.background,colors.surfaceContainerHigh)))
            .glassTint(header = true)
    Column(base) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp,vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,content = content)
        if (!solid) {
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(if (dark) .19f else .9f)))
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(colors.outline.copy(.16f)))
        }
    }
}

@Composable internal fun Modifier.vaultCanvas(): Modifier {
    if (ui.appearance.solid) return background(colors.background)
    val bottom = colors.outline.copy(if (dark) .14f else .20f)
    return background(colors.background).background(Brush.verticalGradient(
        0f to colors.surface.copy(.5f), .49f to Color.Transparent, 1f to bottom))
}

@Composable internal fun Modifier.raised(shape: Shape, depth: Int): Modifier {
    val shade = if (dark) Color.Black.copy(.34f) else Ink.copy(if (depth > 5) .19f else .11f)
    return dropShadow(shape,Shadow(radius = (depth * 2).dp,color = shade,offset = DpOffset(0.dp,depth.dp)))
}

@Composable internal fun Modifier.dockGlass(): Modifier {
    val shape = RoundedCornerShape(34.dp)
    if (ui.appearance.solid) return clip(shape).background(colors.surfaceContainerHigh)
        .border(1.dp,colors.outlineVariant,shape)
    val edge = if (dark) .49f else 1f
    return raised(shape,9).clip(shape).glassTint()
        .border(1.dp,Brush.verticalGradient(listOf(Color.White.copy(edge),Color.White.copy(edge*.48f),
            Color.White.copy(edge*.92f))),shape)
        .padding(1.dp).border(1.dp,Brush.verticalGradient(listOf(Color.White.copy(edge*.69f),
            Color.Transparent,colors.outline.copy(.14f))),RoundedCornerShape(33.dp))
}

// The material is composited over theme colors only. Values live on opaque inner surfaces.
@Composable internal fun Modifier.modalGlass(): Modifier {
    if (ui.appearance.solid) return background(colors.surfaceContainer)
    return background(Brush.linearGradient(listOf(colors.primaryContainer,colors.background,
        colors.surfaceContainerHigh))).glassTint(header = true)
}

@Composable internal fun Modifier.frosted(shape: Shape): Modifier {
    if (ui.appearance.solid) return clip(shape).background(colors.surfaceContainerHigh)
    val reflection = if (dark) .26f else .95f
    return clip(shape).modalGlass().border(1.dp, Brush.verticalGradient(listOf(
        Color.White.copy(reflection),colors.outline.copy(.12f),Color.White.copy(reflection*.7f)
    )),shape)
}
