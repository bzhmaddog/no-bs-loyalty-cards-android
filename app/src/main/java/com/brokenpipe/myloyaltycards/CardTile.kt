package com.brokenpipe.myloyaltycards

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Like a plastic card. */
const val TILE_RATIO = 1.6f

/** Backgrounds for shops without a logo. White text is readable on all of them. */
private val COLORS = listOf(
    0xFFB3261E, 0xFF9C27B0, 0xFF5E35B1, 0xFF3949AB, 0xFF1565C0,
    0xFF00697A, 0xFF00695C, 0xFF2E7D32, 0xFFA84300, 0xFF6D4C41,
).map { Color(it) }

fun tileBackground(card: Card, shop: Shop?): Color = when {
    card.picture != null -> Color.White
    shop != null -> Color(shop.background)
    else -> COLORS[normalize(card.name).hashCode().mod(COLORS.size)]
}

fun captionColor(background: Color): Color = if (background.luminance() > 0.4f) Color.Black else Color.White

/** Card-shaped pictures fill the tile. Others are shown whole, on a matching background. */
fun fillsTile(picture: Bitmap): Boolean = picture.width.toFloat() / picture.height in 1.3f..2f

fun pictureBackground(picture: Bitmap): Color =
    Color(picture[0, 0]).let { if (it.alpha == 1f) it else Color.White }

@Composable
fun CardTile(card: Card, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shop = remember(card.name) { findShop(card.name) }
    val background = tileBackground(card, shop)
    Tile(card.name, background, onClick, modifier) {
        when {
            card.picture != null -> Picture(card.picture)
            shop != null -> {
                Logo(shop)
                if (!shop.isExactly(card.name)) {
                    Text(
                        text = card.name,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        color = captionColor(background),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            else -> BasicText(
                text = card.name,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.titleLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                ),
                // A single word shrinks to fit rather than breaking in the middle.
                maxLines = if (' ' in card.name.trim()) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 26.sp, stepSize = 1.sp),
            )
        }
    }
}

@Composable
fun AddTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Tile(
        description = stringResource(R.string.scan_title),
        background = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = onClick,
        modifier = modifier,
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
    }
}

@Composable
private fun Tile(
    description: String,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(TILE_RATIO)
            .semantics { contentDescription = description },
        shape = RoundedCornerShape(12.dp),
        color = background,
        // Keeps black tiles visible in dark theme, and white ones in light theme.
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        // The tile is already described as a whole.
        Box(Modifier.fillMaxSize().clearAndSetSemantics { }, Alignment.Center, content = content)
    }
}

private class LogoLayer(val color: Color, val path: Path)

/** A logo from logos.xml, where each item is a "#RRGGBB path". */
class ShopLogo(items: Array<String>) {
    private val layers = items.map {
        LogoLayer(
            color = Color(0xFF000000 or it.substring(1, 7).toLong(16)),
            path = PathParser().parsePathString(it.substring(8)).toPath(),
        )
    }
    private val bounds = layers.map { it.path.getBounds() }.reduce(::union)

    fun draw(scope: DrawScope) = with(scope) {
        val scale = minOf(size.width * 0.6f / bounds.width, size.height * 0.5f / bounds.height)
        withTransform({
            translate(center.x - bounds.center.x * scale, center.y - bounds.center.y * scale)
            scale(scale, scale, Offset.Zero)
        }) {
            layers.forEach { drawPath(it.path, it.color) }
        }
    }
}

@Composable
private fun Logo(shop: Shop) {
    val items = stringArrayResource(shop.logo)
    val logo = remember(shop) { ShopLogo(items) }
    Canvas(Modifier.fillMaxSize()) { logo.draw(this) }
}

private fun union(a: Rect, b: Rect) =
    Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))

@Composable
private fun Picture(file: File) {
    val bitmap by produceState<Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path) }
    }
    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .background(pictureBackground(it)),
            contentScale = if (fillsTile(it)) ContentScale.Crop else ContentScale.Fit,
        )
    }
}
