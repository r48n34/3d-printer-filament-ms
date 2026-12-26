package com.spoolbook.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.spoolbook.app.R
import com.spoolbook.app.domain.isValidHexColor
import com.spoolbook.app.domain.parseHexColor
import java.util.Locale
import android.graphics.Color as AndroidColor

val FILAMENT_COLOR_SWATCHES =
    listOf(
        "#111827",
        "#F8FAFC",
        "#94A3B8",
        "#475569",
        "#DC2626",
        "#EA580C",
        "#EAB308",
        "#16A34A",
        "#0D9488",
        "#2563EB",
        "#1D4ED8",
        "#7C3AED",
        "#DB2777",
        "#92400E",
    )

@Composable
fun ColorPickerField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "#2F7D5B",
    error: String? = null,
    enabled: Boolean = true,
) {
    var showPicker by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        isError = error != null,
        supportingText = error?.let { message -> { Text(message) } },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        leadingIcon = {
            SpoolColorSwatch(
                color = value.takeIf(::isValidHexColor),
                size = 24.dp,
                modifier =
                    Modifier.clickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClick = { showPicker = true },
                    ),
            )
        },
        trailingIcon = {
            IconButton(onClick = { showPicker = true }, enabled = enabled) {
                Icon(
                    Icons.Outlined.Palette,
                    contentDescription = stringResource(R.string.pick_color),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )

    if (showPicker) {
        ColorPickerDialog(
            initialHex = value,
            onConfirm = { picked ->
                onValueChange(picked)
                showPicker = false
            },
            onClear = {
                onValueChange("")
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    initialHex: String,
    onConfirm: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val initialHsv =
        remember(initialHex) {
            val argb = parseHexColor(initialHex)?.toInt() ?: AndroidColor.parseColor("#2563EB")
            FloatArray(3).also { AndroidColor.colorToHSV(argb, it) }
        }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember { mutableStateOf(hsvToHex(initialHsv[0], initialHsv[1], initialHsv[2])) }

    val selectedColor = remember(hue, saturation, brightness) { Color.hsv(hue, saturation, brightness) }

    fun updateFromHsv(
        h: Float,
        s: Float,
        v: Float,
    ) {
        hue = h.coerceIn(0f, 360f)
        saturation = s.coerceIn(0f, 1f)
        brightness = v.coerceIn(0f, 1f)
        hexInput = hsvToHex(hue, saturation, brightness)
    }

    fun applyHex(hex: String) {
        val parsed = parseHexColor(hex)?.toInt() ?: return
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(parsed, hsv)
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
        hexInput = hex.trim().uppercase(Locale.US)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.choose_color),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.close))
                    }
                }

                // 2D Saturation / Brightness canvas
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(168.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .pointerInput(hue) {
                                detectTapGestures { offset ->
                                    val s = (offset.x / size.width).coerceIn(0f, 1f)
                                    val v = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                                    updateFromHsv(hue, s, v)
                                }
                            }.pointerInput(hue) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val s = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val v = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                                    updateFromHsv(hue, s, v)
                                }
                            },
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val pureHue = Color.hsv(hue, 1f, 1f)
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHue)))
                        drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val cx = saturation * size.width
                        val cy = (1f - brightness) * size.height
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.55f),
                            radius = 11.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 3.dp.toPx()),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 9.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                }

                // Rainbow Hue bar
                val hueStops =
                    remember {
                        listOf(
                            Color.Red,
                            Color.Yellow,
                            Color.Green,
                            Color.Cyan,
                            Color.Blue,
                            Color.Magenta,
                            Color.Red,
                        )
                    }
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .pointerInput(saturation, brightness) {
                                detectTapGestures { offset ->
                                    val h = (offset.x / size.width).coerceIn(0f, 1f) * 360f
                                    updateFromHsv(h, saturation, brightness)
                                }
                            }.pointerInput(saturation, brightness) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val h = (change.position.x / size.width).coerceIn(0f, 1f) * 360f
                                    updateFromHsv(h, saturation, brightness)
                                }
                            },
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(hueStops),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                        )
                        val x = (hue / 360f).coerceIn(0f, 1f) * size.width
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.45f),
                            radius = 12.dp.toPx(),
                            center = Offset(x, size.height / 2f),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 10.dp.toPx(),
                            center = Offset(x, size.height / 2f),
                        )
                        drawCircle(
                            color = Color.hsv(hue, 1f, 1f),
                            radius = 7.dp.toPx(),
                            center = Offset(x, size.height / 2f),
                        )
                    }
                }

                // Curated filament swatches
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FILAMENT_COLOR_SWATCHES.forEach { swatchHex ->
                        val swatchColor = Color(requireNotNull(parseHexColor(swatchHex)))
                        val selected = hexInput.equals(swatchHex, ignoreCase = true)
                        Box(
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color =
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                            },
                                        shape = CircleShape,
                                    ).clickable(role = Role.Button) { applyHex(swatchHex) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                val luminance =
                                    0.299f * swatchColor.red + 0.587f * swatchColor.green + 0.114f * swatchColor.blue
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = stringResource(R.string.option_selected),
                                    tint = if (luminance > 0.6f) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Live preview + Hex text field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(selectedColor)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            hexInput = raw
                            if (isValidHexColor(raw)) {
                                applyHex(raw)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.hex_color)) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.clear))
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = { onConfirm(hsvToHex(hue, saturation, brightness)) }) {
                        Text(stringResource(R.string.done))
                    }
                }
            }
        }
    }
}

private fun hsvToHex(
    h: Float,
    s: Float,
    v: Float,
): String {
    val rgb = Color.hsv(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)).toArgb() and 0xFFFFFF
    return String.format(Locale.US, "#%06X", rgb)
}
