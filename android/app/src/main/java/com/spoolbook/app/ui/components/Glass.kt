package com.spoolbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spoolbook.app.R
import com.spoolbook.app.ui.theme.LocalSpoolbookDarkTheme

/**
 * The soft blue and mint depth behind the interface. Only shell elements and
 * floating controls use the translucent glass material; content stays opaque.
 */
@Composable
fun AmbientCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = LocalSpoolbookDarkTheme.current
    val topGlow = if (dark) Color(0xFF1D3A66) else Color(0xFFCFDFFF)
    val bottomGlow = if (dark) Color(0xFF124239) else Color(0xFFD4F1E9)
    Box(
        modifier =
            modifier
                .background(MaterialTheme.colorScheme.background)
                .drawBehind {
                    drawRect(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(topGlow.copy(alpha = if (dark) 0.48f else 0.68f), Color.Transparent),
                                center = Offset(size.width * 1.04f, size.height * 0.02f),
                                radius = size.width * 0.92f,
                            ),
                    )
                    drawRect(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(bottomGlow.copy(alpha = if (dark) 0.38f else 0.55f), Color.Transparent),
                                center = Offset(size.width * 0.86f, size.height),
                                radius = size.width * 0.88f,
                            ),
                    )
                },
        content = content,
    )
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = LocalSpoolbookDarkTheme.current
    val fillTop = if (dark) Color(0xFF2A374A).copy(alpha = 0.985f) else Color.White.copy(alpha = 0.985f)
    val fillBottom = if (dark) Color(0xFF142030).copy(alpha = 0.965f) else Color.White.copy(alpha = 0.965f)
    val rim =
        Brush.verticalGradient(
            listOf(
                if (dark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.98f),
                if (dark) Color.White.copy(alpha = 0.05f) else Color(0xFF17202A).copy(alpha = 0.08f),
            ),
        )
    Box(
        modifier =
            modifier
                .shadow(
                    elevation = 16.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color(0xFF17202A).copy(alpha = 0.28f),
                    spotColor = Color(0xFF17202A).copy(alpha = 0.3f),
                ).clip(shape)
                .background(Brush.verticalGradient(listOf(fillTop, fillBottom)))
                .border(1.dp, rim, shape),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

@Composable
fun GlassIconActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalSpoolbookDarkTheme.current
    val shape = CircleShape
    if (primary) {
        val topStop = if (dark) Color(0xFFA8C0FF) else Color(0xFF3B6BE8)
        Box(
            modifier =
                modifier
                    .size(48.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = colors.primary.copy(alpha = 0.32f),
                        spotColor = colors.primary.copy(alpha = 0.32f),
                    ).clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(topStop, colors.primary),
                        ),
                    ).border(1.dp, Color.White.copy(alpha = 0.24f), shape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(21.dp),
            )
        }
    } else {
        GlassSurface(
            modifier =
                modifier
                    .size(48.dp)
                    .clip(shape)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = label },
            shape = shape,
        ) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.onSurface,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
fun CompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier.height(48.dp), contentAlignment = Alignment.Center) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth().height(40.dp),
            shape = RoundedCornerShape(20.dp),
        ) {}
        androidx.compose.foundation.layout.Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(start = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            androidx.compose.foundation.layout
                .Spacer(Modifier.size(8.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f).semantics { contentDescription = placeholder },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.clear_search),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CompactFilterButton(
    activeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val description =
        if (activeCount > 0) {
            pluralStringResource(R.plurals.filters_active, activeCount, activeCount)
        } else {
            stringResource(R.string.filters)
        }
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
        ) {
            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.FilterList,
                    contentDescription = null,
                    tint = if (activeCount > 0) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (activeCount > 0) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 3.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    activeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimary,
                    lineHeight = 14.sp,
                )
            }
        }
    }
}

@Composable
fun GlassSheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .width(34.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)),
        )
    }
}
