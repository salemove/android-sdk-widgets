package com.glia.exampleapp.ui.components

import androidx.annotation.ColorInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.glia.exampleapp.R
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.exposeTestTags
import com.glia.exampleapp.ui.theme.AppColors
import kotlin.math.roundToInt

private enum class PickerTab(val title: String, val testTag: String) {
    GRID("Grid", TestTags.AndroidOnly.COLOR_PICKER_GRID_TAB),
    SPECTRUM("Spectrum", TestTags.AndroidOnly.COLOR_PICKER_SPECTRUM_TAB),
    SLIDERS("Sliders", TestTags.AndroidOnly.COLOR_PICKER_SLIDERS_TAB)
}

/**
 * Looks like the color picker of iOS. Every change goes to [onColorChange] at once.
 *
 * @param onReset returns to the default color, which iOS cannot do.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerSheet(@ColorInt color: Int, onColorChange: (Int) -> Unit, onReset: () -> Unit, onDismiss: () -> Unit) {
    var tab: PickerTab by rememberSaveable { mutableStateOf(PickerTab.GRID) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.exposeTestTags(),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = AppColors.groupedBackground,
        dragHandle = null
    ) {
        TopBar(
            title = { Text("Colors", fontSize = 20.sp, fontWeight = FontWeight.SemiBold) },
            leading = { BarTextButton("Use Default", TestTags.AndroidOnly.COLOR_PICKER_RESET, onClick = onReset) },
            trailing = {
                BarCapsule {
                    BarIconButton(R.drawable.app_ic_close, "Close", TestTags.AndroidOnly.COLOR_PICKER_CLOSE, AppColors.label, onDismiss)
                }
            }
        )
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SegmentedControl(PickerTab.entries.map { Segment(it, it.title, it.testTag) }, tab, Modifier.fillMaxWidth()) { tab = it }

            // The grid and the spectrum change only the RGB part.
            val onRgbChange: (Int) -> Unit = { onColorChange(it.withAlpha(color.alpha)) }
            val pageModifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
            when (tab) {
                PickerTab.GRID -> ColorGrid(color, onRgbChange, pageModifier)
                PickerTab.SPECTRUM -> ColorSpectrum(color, onRgbChange, pageModifier)
                PickerTab.SLIDERS -> RgbSliders(color, onRgbChange, pageModifier)
            }
            OpacitySlider(color, onColorChange)
        }
    }
}

@Composable
private fun ColorGrid(color: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val rows = ColorGridRows
    Canvas(
        modifier
            .testTag(TestTags.AndroidOnly.COLOR_PICKER_GRID)
            .semantics { contentDescription = "Color grid" }
            .clip(RoundedCornerShape(8.dp))
            .onPick { x, y -> onSelect(rows.at(y).at(x)) }
    ) {
        val cell = Size(size.width / rows.first().size, size.height / rows.size)
        rows.forEachIndexed { row, colors ->
            colors.forEachIndexed { column, cellColor ->
                drawRect(Color(cellColor), Offset(column * cell.width, row * cell.height), cell)
            }
        }
        rows.forEachIndexed { row, colors ->
            val column = colors.indexOf(color.withAlpha(0xFF))
            if (column >= 0) {
                drawRect(Color.White, Offset(column * cell.width, row * cell.height), cell, style = Stroke(3.dp.toPx()))
            }
        }
    }
}

/** The hue goes from left to right, and the lightness from white at the top to black at the bottom. */
@Composable
private fun ColorSpectrum(color: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    // Kept here, because black, white and grey have no hue to calculate the position from.
    var marker: Offset by remember { mutableStateOf(spectrumPosition(color)) }
    Canvas(
        modifier
            .testTag(TestTags.AndroidOnly.COLOR_PICKER_SPECTRUM)
            .semantics { contentDescription = "Color spectrum" }
            .clip(RoundedCornerShape(8.dp))
            .onPick { x, y ->
                marker = Offset(x, y)
                onSelect(spectrumColor(x, y))
            }
    ) {
        drawRect(Brush.horizontalGradient(Hues))
        drawRect(Brush.verticalGradient(0f to Color.White, 0.5f to Color.White.copy(alpha = 0f)))
        drawRect(Brush.verticalGradient(0.5f to Color.Black.copy(alpha = 0f), 1f to Color.Black))
        drawMarker(Offset(marker.x * size.width, marker.y * size.height), Color(color.withAlpha(0xFF)))
    }
}

private fun DrawScope.drawMarker(center: Offset, color: Color) {
    drawCircle(color, 14.dp.toPx(), center)
    drawCircle(Color.White, 14.dp.toPx(), center, style = Stroke(3.dp.toPx()))
}

@Composable
private fun RgbSliders(color: Int, onChange: (Int) -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.SpaceBetween) {
        RgbSlider("Red", TestTags.AndroidOnly.COLOR_PICKER_RED, color, shift = 16, onChange)
        RgbSlider("Green", TestTags.AndroidOnly.COLOR_PICKER_GREEN, color, shift = 8, onChange)
        RgbSlider("Blue", TestTags.AndroidOnly.COLOR_PICKER_BLUE, color, shift = 0, onChange)
        HexField(color, onChange)
    }
}

/** @param shift the position of the channel in an ARGB color. */
@Composable
private fun RgbSlider(title: String, testTag: String, color: Int, shift: Int, onChange: (Int) -> Unit) {
    fun withChannel(value: Int): Int = color and (0xFF shl shift).inv() or (value shl shift)

    val channel = color shr shift and 0xFF
    ColorSlider(
        title = title,
        testTag = testTag,
        value = channel / 255f,
        valueText = channel.toString(),
        track = listOf(Color(withChannel(0).withAlpha(0xFF)), Color(withChannel(0xFF).withAlpha(0xFF)))
    ) { onChange(withChannel((it * 255).roundToInt())) }
}

@Composable
private fun HexField(color: Int, onChange: (Int) -> Unit) {
    val hex = "%06X".format(color and 0xFFFFFF)
    // Keeps an incomplete value until it is a color.
    var text: String by remember(hex) { mutableStateOf(hex) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Hex Color #", Modifier.weight(1f), color = AppColors.blue, fontSize = 17.sp)
        Box(
            Modifier
                .width(120.dp)
                .background(Color.White, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            PlainTextField(text, "RRGGBB", TestTags.AndroidOnly.COLOR_PICKER_HEX, onValueChange = { input ->
                val digits = hexDigits(input)
                // Cutting a longer value would shift the digits after the cursor.
                if (digits.length <= HEX_LENGTH) text = digits
                if (digits.length == HEX_LENGTH) onChange(digits.toInt(radix = 16))
            })
        }
    }
}

@Composable
private fun OpacitySlider(color: Int, onColorChange: (Int) -> Unit) {
    val opacity = color.alpha / 255f
    ColorSlider(
        title = "Opacity",
        testTag = TestTags.AndroidOnly.COLOR_PICKER_OPACITY,
        value = opacity,
        valueText = "${(opacity * 100).roundToInt()}%",
        track = listOf(Color(color.withAlpha(0)), Color(color.withAlpha(0xFF)))
    ) { onColorChange(color.withAlpha((it * 255).roundToInt())) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorSlider(title: String, testTag: String, value: Float, valueText: String, track: List<Color>, onChange: (Float) -> Unit) {
    Column {
        Text(title.uppercase(), color = AppColors.secondaryLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = value,
                onValueChange = onChange,
                modifier = Modifier
                    .testTag(testTag)
                    .semantics { contentDescription = title }
                    .weight(1f)
                    .padding(horizontal = 2.dp)
                    .height(40.dp),
                thumb = {
                    Box(
                        Modifier
                            .size(28.dp)
                            .border(3.dp, Color.White, CircleShape)
                            .border(1.dp, AppColors.separator, CircleShape)
                    )
                },
                track = {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .drawBehind { drawTrack(track) }
                    )
                }
            )
            Text(valueText, Modifier.width(52.dp), fontSize = 17.sp, textAlign = TextAlign.End)
        }
    }
}

/** The slider keeps half of the thumb free at both ends. The track fills that space too, so the thumb stays on it. */
private fun DrawScope.drawTrack(colors: List<Color>): Unit = inset(horizontal = -16.dp.toPx(), vertical = 0f) {
    val shape = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(size.height / 2))) }
    clipPath(shape) {
        drawCheckerboard()
        drawRect(Brush.horizontalGradient(colors))
    }
}

/** Shows through a color that is not opaque. */
fun DrawScope.drawCheckerboard() {
    val cell = 6.dp.toPx()
    drawRect(Color.White)
    for (row in 0..(size.height / cell).toInt()) {
        for (column in 0..(size.width / cell).toInt()) {
            if ((row + column) % 2 == 0) drawRect(AppColors.switchTrack, Offset(column * cell, row * cell), Size(cell, cell))
        }
    }
}

/** Calls [action] with the touched position, from 0 to 1 on both axes, also while the finger moves. */
@Composable
private fun Modifier.onPick(action: (x: Float, y: Float) -> Unit): Modifier {
    val currentAction by rememberUpdatedState(action)
    return pointerInput(Unit) {
        fun pick(position: Offset): Unit =
            currentAction((position.x / size.width).coerceIn(0f, 1f), (position.y / size.height).coerceIn(0f, 1f))

        awaitEachGesture {
            // Consumed at once, so the sheet does not scroll or close.
            val down = awaitFirstDown().also { it.consume() }
            pick(down.position)
            drag(down.id) {
                it.consume()
                pick(it.position)
            }
        }
    }
}

private fun <T> List<T>.at(fraction: Float): T = this[(fraction * size).toInt().coerceAtMost(lastIndex)]

private val Int.alpha: Int get() = this ushr 24

private fun Int.withAlpha(alpha: Int): Int = ColorUtils.setAlphaComponent(this, alpha)

private const val HEX_LENGTH: Int = 6

internal fun hexDigits(input: String): String = input.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }

@ColorInt
internal fun spectrumColor(x: Float, y: Float): Int = Color.hsl(hue = x * 360f, saturation = 1f, lightness = 1f - y).toArgb()

internal fun spectrumPosition(@ColorInt color: Int): Offset {
    val hsl = FloatArray(3).also { ColorUtils.colorToHSL(color, it) }
    return Offset(hsl[0] / 360f, 1f - hsl[2])
}

private val Hues: List<Color> = (0..360 step 60).map { Color.hsl(it.toFloat(), saturation = 1f, lightness = 0.5f) }

/** A row of greys, then the hues of the iOS grid from dark to light. */
private val ColorGridRows: List<List<Int>> = run {
    val hues = listOf(195, 220, 253, 284, 337, 4, 19, 35, 43, 57, 65, 91)
    val greys = List(hues.size) { Color.hsl(0f, 0f, 1f - it / hues.lastIndex.toFloat()).toArgb() }
    val lightness = listOf(0.15f, 0.22f, 0.3f, 0.38f, 0.46f, 0.55f, 0.66f, 0.78f, 0.89f)
    listOf(greys) + lightness.map { row -> hues.map { Color.hsl(it.toFloat(), 0.9f, row).toArgb() } }
}
