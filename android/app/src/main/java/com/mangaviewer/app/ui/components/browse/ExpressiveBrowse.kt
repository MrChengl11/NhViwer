package com.mangaviewer.app.ui.components.browse

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mangaviewer.app.data.model.GalleryUi
import com.mangaviewer.app.data.model.TagUi
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.UiStrings
import com.mangaviewer.app.i18n.worksCount
import com.mangaviewer.app.ui.GalleryPreviewCache
import com.mangaviewer.app.ui.components.GalleryCard
import com.mangaviewer.app.ui.components.expressive.pressScale
import com.mangaviewer.app.ui.components.expressive.rememberReduceMotion
import com.mangaviewer.app.ui.components.expressive.tabularNumbers
import kotlinx.coroutines.delay

private val BrowseSpring = spring<Dp>(dampingRatio = 0.8f, stiffness = 380f)
private val BrowseFastEffects = tween<Color>(durationMillis = 120)

@Immutable
data class SegmentedOption<T>(val value: T, val label: String)

@Immutable
data class TagTone(
    val container: Color,
    val content: Color,
    val accent: Color,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val collapsed by remember(scrollBehavior) {
        derivedStateOf { scrollBehavior.state.collapsedFraction > 0.55f }
    }
    val barColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surface.copy(alpha = if (collapsed) 0.92f else 0f),
        animationSpec = BrowseFastEffects,
        label = "browseTopBarColor",
    )
    val titleStyle = if (collapsed) {
        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
    } else {
        MaterialTheme.typography.headlineSmall
    }
    Box(modifier.fillMaxWidth().background(barColor)) {
        LargeTopAppBar(
            title = {
                Text(
                    text = title,
                    style = titleStyle,
                    maxLines = if (collapsed) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurface,
            ),
        )
    }
}

@Composable
fun BrowseIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Icon(icon, contentDescription = contentDescription)
    }
}

@Composable
fun <T> SegmentedCapsuleSwitch(
    options: List<SegmentedOption<T>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val selectedIndex = options.indexOfFirst { it.value == selected }.coerceAtLeast(0)
    val reduceMotion = rememberReduceMotion()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        val itemWidth = (maxWidth - 8.dp) / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = itemWidth * selectedIndex,
            animationSpec = if (reduceMotion) tween(1) else BrowseSpring,
            label = "segmentIndicator",
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            )
            Row(
                modifier = Modifier.fillMaxSize().selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEach { option ->
                    val isSelected = option.value == selected
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = BrowseFastEffects,
                        label = "segmentTextColor",
                    )
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .selectable(
                                selected = isSelected,
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onSelected(option.value) },
                                role = Role.Tab,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option.label,
                            color = contentColor,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearContentDescription: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onSubmit: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    searchContentDescription: String? = null,
    onSearchClick: (() -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val textState = rememberTextFieldState(initialText = value)
    val scrollState = rememberScrollState()
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val sentTexts = remember { ArrayDeque<String>() }

    LaunchedEffect(value) {
        val current = textState.text.toString()
        when {
            current == value -> sentTexts.clear()
            shouldApplyExternalSearchText(current, value, sentTexts) -> {
                sentTexts.clear()
                textState.setTextAndPlaceCursorAtEnd(value)
            }
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.collect { text ->
            if (text != latestValue) {
                sentTexts.addLast(text)
                while (sentTexts.size > 32) sentTexts.removeFirst()
                latestOnValueChange(text)
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onSearchClick != null) {
                IconButton(onClick = onSearchClick) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = searchContentDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val fieldModifier = Modifier
                .weight(1f)
                .onFocusChanged { onFocusChanged(it.isFocused) }
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            BasicTextField(
                state = textState,
                modifier = fieldModifier,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { onSubmit?.invoke() },
                lineLimits = TextFieldLineLimits.SingleLine,
                scrollState = scrollState,
                decorator = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (textState.text.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (textState.text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        textState.clearText()
                        onClear()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = clearContentDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
        }
    }
}

@Composable
fun SearchQuickFilters(
    prefixes: List<String>,
    query: String,
    labelFor: (String) -> String,
    onInsert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = remember(query) { query.trim().split(Regex("\\s+")) }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(prefixes, key = { it }) { prefix ->
            val selected = tokens.any { it.startsWith(prefix) }
            QuickFilterCapsule(
                prefix = prefix,
                label = labelFor(prefix),
                selected = selected,
                onClick = { onInsert(prefix) },
            )
        }
    }
}

@Composable
private fun QuickFilterCapsule(
    prefix: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tone = tagToneFor(prefix.removeSuffix(":"))
    val interaction = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        targetValue = if (selected) tone.accent else tone.container,
        animationSpec = BrowseFastEffects,
        label = "filterContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else tone.content,
        animationSpec = BrowseFastEffects,
        label = "filterContent",
    )
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .pressScale(interaction, 0.97f)
            .padding(vertical = 5.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxHeight(),
            shape = CircleShape,
            color = container,
            border = if (selected) null else androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = tagIconFor(prefix.removeSuffix(":")),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun tagToneFor(type: String): TagTone {
    val scheme = MaterialTheme.colorScheme
    val neutralSurface = scheme.surfaceContainer
    return when (type) {
        "category" -> TagTone(
            container = scheme.primaryContainer,
            content = scheme.onPrimaryContainer,
            accent = scheme.primary,
        )
        "language" -> TagTone(
            container = scheme.tertiaryContainer,
            content = scheme.onTertiaryContainer,
            accent = scheme.tertiary,
        )
        "parody" -> TagTone(
            container = scheme.secondaryContainer,
            content = scheme.onSecondaryContainer,
            accent = scheme.secondary,
        )
        "character" -> TagTone(
            container = scheme.primary.copy(alpha = 0.10f).compositeOver(neutralSurface),
            content = scheme.onSurface,
            accent = scheme.primary,
        )
        "artist" -> TagTone(
            container = scheme.tertiary.copy(alpha = 0.10f).compositeOver(neutralSurface),
            content = scheme.onSurface,
            accent = scheme.tertiary,
        )
        "group" -> TagTone(
            container = scheme.secondary.copy(alpha = 0.10f).compositeOver(neutralSurface),
            content = scheme.onSurface,
            accent = scheme.secondary,
        )
        "tag" -> TagTone(
            container = scheme.surfaceContainerHighest,
            content = scheme.onSurfaceVariant,
            accent = scheme.onSurfaceVariant,
        )
        else -> TagTone(
            container = scheme.surfaceContainerHigh,
            content = scheme.onSurfaceVariant,
            accent = scheme.outline,
        )
    }
}

fun tagIconFor(type: String): ImageVector = when (type) {
    "category" -> Icons.Rounded.Category
    "language" -> Icons.Rounded.Translate
    "parody" -> Icons.Rounded.AutoStories
    "character" -> Icons.Rounded.Face
    "artist" -> Icons.Rounded.Brush
    "group" -> Icons.Rounded.Groups
    else -> Icons.Rounded.Label
}

@Composable
fun TagTile(
    tag: TagUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .pressScale(interaction, 0.97f),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tag.name.trim().take(1).uppercase().ifEmpty { "#" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tag.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val count = tag.count
                    if (count != null) {
                        Text(
                            text = s.worksCount(count),
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BrowseSkeletonGrid(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    itemCount: Int = 6,
) {
    val reduceMotion = rememberReduceMotion()
    if (reduceMotion) {
        SkeletonGridContent(
            modifier = modifier,
            contentPadding = contentPadding,
            itemCount = itemCount,
            brush = null,
        )
    } else {
        val transition = rememberInfiniteTransition(label = "gallerySkeleton")
        val shimmerX by transition.animateFloat(
            initialValue = -280f,
            targetValue = 920f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
            ),
            label = "skeletonX",
        )
        val low = MaterialTheme.colorScheme.surfaceContainerLow
        val high = MaterialTheme.colorScheme.surfaceContainerHighest
        val brush = Brush.linearGradient(
            colors = listOf(low, high, low),
            start = Offset(shimmerX, 0f),
            end = Offset(shimmerX + 280f, 240f),
        )
        SkeletonGridContent(
            modifier = modifier,
            contentPadding = contentPadding,
            itemCount = itemCount,
            brush = brush,
        )
    }
}

@Composable
private fun SkeletonGridContent(
    modifier: Modifier,
    contentPadding: PaddingValues,
    itemCount: Int,
    brush: Brush?,
) {
    val staticColor = MaterialTheme.colorScheme.surfaceContainerHigh
    LazyVerticalGrid(
        columns = GridCells.Adaptive(140.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        items(itemCount) {
            val coverShape = RoundedCornerShape(20.dp)
            val cardShape = RoundedCornerShape(24.dp)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(Modifier.padding(4.dp)) {
                    val coverModifier = if (brush != null) {
                        Modifier.background(brush, coverShape)
                    } else {
                        Modifier.background(staticColor, coverShape)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.72f)
                            .clip(coverShape)
                            .then(coverModifier),
                    )
                    val lineModifier = if (brush != null) {
                        Modifier.background(brush, CircleShape)
                    } else {
                        Modifier.background(staticColor, CircleShape)
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 9.dp, start = 4.dp)
                            .fillMaxWidth(0.88f)
                            .height(12.dp)
                            .clip(CircleShape)
                            .then(lineModifier),
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp, start = 4.dp, bottom = 6.dp)
                            .fillMaxWidth(0.56f)
                            .height(10.dp)
                            .clip(CircleShape)
                            .then(lineModifier),
                    )
                }
            }
        }
    }
}

@Composable
fun BrowseStateCard(
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    loading: Boolean = false,
) {
    Box(
        modifier = modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 420.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 3.dp,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                if (actionLabel != null && onAction != null) {
                    FilledTonalButton(
                        onClick = onAction,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}

enum class LoadMoreState {
    IDLE,
    LOADING,
    ERROR,
    END,
}

@Composable
fun BrowseLoadMoreFooter(
    state: LoadMoreState,
    idleText: String,
    endText: String,
    retryText: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            LoadMoreState.LOADING -> Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = idleText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LoadMoreState.ERROR -> FilledTonalButton(
                onClick = onRetry,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(retryText)
            }
            LoadMoreState.END, LoadMoreState.IDLE -> Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = if (state == LoadMoreState.END) endText else idleText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun GalleryResultsGrid(
    items: List<GalleryUi>,
    favoriteIds: Set<Long>,
    onItemClick: (GalleryUi) -> Unit,
    modifier: Modifier = Modifier,
    entranceKey: Any? = items.firstOrNull()?.id,
    gridState: LazyGridState? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    footer: (@Composable LazyGridItemScope.() -> Unit)? = null,
) {
    val reduceMotion = rememberReduceMotion()
    val entranceState = rememberGridEntranceState(entranceKey)
    val resolvedGridState = gridState ?: rememberLazyGridState()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(140.dp),
        state = resolvedGridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            GalleryCard(
                item = item,
                onClick = {
                    GalleryPreviewCache.put(item)
                    onItemClick(item)
                },
                favorite = item.id in favoriteIds,
                modifier = Modifier.staggeredEntrance(
                    state = entranceState,
                    itemId = item.id,
                    index = index,
                    reduceMotion = reduceMotion,
                ),
            )
        }
        if (footer != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                footer()
            }
        }
    }
}

fun quickFilterLabel(s: UiStrings, prefix: String): String = when (prefix) {
    "language:" -> s.tagTypes.language
    "tag:" -> s.tagTypes.tag
    "artist:" -> s.tagTypes.artist
    "parody:" -> s.tagTypes.parody
    "character:" -> s.tagTypes.character
    "group:" -> s.tagTypes.group
    else -> prefix.removeSuffix(":")
}

@Stable
class GridEntranceState(initialSeen: Set<Long> = emptySet()) {
    private val seen = initialSeen.toMutableSet()

    internal fun shouldAnimate(id: Long): Boolean = seen.add(id)

    companion object {
        /** 持久化已播放过入场动效的条目 id：返回页面/切回 Tab 时不重播整屏 stagger。 */
        val Saver = listSaver<GridEntranceState, Long>(
            save = { it.seen.toList() },
            restore = { GridEntranceState(it.toSet()) },
        )
    }
}

@Composable
fun rememberGridEntranceState(batchKey: Any?): GridEntranceState =
    rememberSaveable(batchKey, saver = GridEntranceState.Saver) { GridEntranceState() }

@Composable
fun Modifier.staggeredEntrance(
    state: GridEntranceState,
    itemId: Long,
    index: Int,
    reduceMotion: Boolean,
): Modifier {
    val shouldAnimate = remember(state, itemId) {
        !reduceMotion && state.shouldAnimate(itemId)
    }
    val progress = remember(state, itemId) {
        Animatable(if (shouldAnimate) 0f else 1f)
    }
    androidx.compose.runtime.LaunchedEffect(state, itemId) {
        if (shouldAnimate) {
            delay(if (index < 6) index * 20L else 0L)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
            )
        }
    }
    return graphicsLayer {
        val value = progress.value
        alpha = value
        translationY = (1f - value) * 12.dp.toPx()
        val scale = 0.985f + 0.015f * value
        scaleX = scale
        scaleY = scale
    }
}
