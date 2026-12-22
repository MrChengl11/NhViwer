package com.mangaviewer.app.ui.components.browse

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mangaviewer.app.data.model.TagUi
import com.mangaviewer.app.data.repo.TagIndexRepository
import com.mangaviewer.app.ui.components.expressive.tabularNumbers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val AUTOCOMPLETE_DEBOUNCE_MS = 180L

internal data class SearchAutocompleteState(
    val target: AutocompleteTarget? = null,
    val loading: Boolean = false,
    val suggestions: List<TagUi> = emptyList(),
)

@Composable
private fun rememberSearchAutocompleteState(
    query: String,
    enabled: Boolean,
    tagIndex: TagIndexRepository,
): SearchAutocompleteState {
    val target = remember(query) { autocompleteTarget(query) }
    val latestTarget by rememberUpdatedState(target)
    var state by remember(tagIndex) { mutableStateOf(SearchAutocompleteState()) }

    LaunchedEffect(target, enabled, tagIndex) {
        val snapshot = target
        if (!enabled || snapshot == null) {
            state = SearchAutocompleteState()
            return@LaunchedEffect
        }
        state = SearchAutocompleteState(target = snapshot)
        delay(AUTOCOMPLETE_DEBOUNCE_MS)
        if (latestTarget != snapshot) return@LaunchedEffect

        state = SearchAutocompleteState(target = snapshot, loading = true)
        val suggestions = try {
            tagIndex.suggest(snapshot.type, snapshot.prefix)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            emptyList()
        }
        if (latestTarget == snapshot) {
            state = SearchAutocompleteState(target = snapshot, suggestions = suggestions)
        }
    }

    return if (state.target == target) state else SearchAutocompleteState(target = target)
}

/**
 * 搜索框下方的 tag 自动补全面板。Home 搜索浮层与独立搜索页共用。
 * 只展示 loading 或真实候选；无结果、空前缀、失焦/提交后自然隐藏。
 */
@Composable
internal fun SearchAutocompletePanel(
    query: String,
    enabled: Boolean,
    tagIndex: TagIndexRepository,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val state = rememberSearchAutocompleteState(query, enabled, tagIndex)
    val currentQuery by rememberUpdatedState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    val visible = state.target != null && (state.loading || state.suggestions.isNotEmpty())

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(160)) + fadeIn(tween(120)),
        exit = shrinkVertically(tween(140)) + fadeOut(tween(100)),
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(tween(140))
                .padding(top = 6.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp,
        ) {
            if (state.loading) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                ) {
                    items(state.suggestions, key = { it.id }) { tag ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clickable(role = Role.Button) {
                                    val target = state.target
                                    if (target != null) {
                                        currentOnQueryChange(
                                            applyTagSuggestion(currentQuery, target, tag.name),
                                        )
                                        runCatching { focusRequester.requestFocus() }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = compactTagCount(tag.count),
                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
