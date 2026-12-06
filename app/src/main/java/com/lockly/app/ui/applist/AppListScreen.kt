package com.lockly.app.ui.applist

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lockly.app.R
import com.lockly.app.data.model.InstalledApp
import com.lockly.app.ui.components.AppIcon
import com.lockly.app.ui.components.LocklyCard
import com.lockly.app.ui.components.LocklyToggle
import com.lockly.app.ui.components.ScreenHeader
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.LocklyOutline
import com.lockly.app.ui.theme.LocklySurfaceElevated
import com.lockly.app.ui.theme.TextPrimary
import com.lockly.app.ui.theme.TextSecondary
import com.lockly.app.ui.theme.TextTertiary
import androidx.compose.ui.res.stringResource

private enum class AppFilter {
    ALL,
    PROTECTED,
}

@Composable
fun AppListScreen(
    onOpenSettings: () -> Unit,
    viewModel: AppListViewModel = viewModel(factory = AppListViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(AppFilter.ALL) }

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    val visibleApps = remember(state.filteredApps, state.lockedPackages, filter) {
        when (filter) {
            AppFilter.ALL -> state.filteredApps
            AppFilter.PROTECTED -> state.filteredApps.filter {
                it.packageName in state.lockedPackages
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp)
            .padding(top = 10.dp),
    ) {
        ScreenHeader(
            title = stringResource(R.string.apps_title),
            subtitle = stringResource(R.string.apps_subtitle),
            trailing = {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(LocklySurfaceElevated),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_open_settings),
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            },
        )

        Spacer(Modifier.height(18.dp))

        SearchField(
            query = state.query,
            onQueryChange = viewModel::setQuery,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterPill(
                text = stringResource(R.string.apps_filter_all),
                selected = filter == AppFilter.ALL,
                onClick = { filter = AppFilter.ALL },
            )
            FilterPill(
                text = stringResource(R.string.apps_filter_protected),
                selected = filter == AppFilter.PROTECTED,
                onClick = { filter = AppFilter.PROTECTED },
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(
                    R.string.apps_protected_count,
                    state.protectedCount,
                    state.installedCount,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary,
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(10.dp))

        when {
            state.isLoading -> LoadingState()
            state.installedCount == 0 -> EmptyState(
                title = stringResource(R.string.apps_empty_title),
                body = stringResource(R.string.apps_empty_body),
            )

            visibleApps.isEmpty() -> EmptyState(
                title = stringResource(R.string.apps_empty_search_title),
                body = stringResource(R.string.apps_empty_search_body),
            )

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = visibleApps,
                    key = { it.packageName },
                ) { app ->
                    AppRow(
                        app = app,
                        locked = app.packageName in state.lockedPackages,
                        onToggle = { viewModel.toggleLocked(app.packageName) },
                        modifier = Modifier.animateItem(),
                    )
                }
                item(key = "apps_footer") {
                    Text(
                        text = stringResource(R.string.apps_footer_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .border(1.dp, LocklyOutline, RoundedCornerShape(18.dp))
            .padding(start = 15.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(19.dp),
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 11.dp, vertical = 13.dp),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
            cursorBrush = SolidColor(AccentLavender),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.apps_search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextTertiary,
                        )
                    }
                    innerTextField()
                }
            },
        )
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.apps_search_clear),
                    tint = TextSecondary,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        targetValue = if (selected) {
            AccentLavender.copy(alpha = 0.12f)
        } else {
            Color.White.copy(alpha = 0.03f)
        },
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.9f),
        label = "filterPillBackground",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) AccentLavender else TextSecondary,
        label = "filterPillContent",
    )
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = contentColor,
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .border(
                1.dp,
                if (selected) AccentLavender.copy(alpha = 0.22f) else LocklyOutline,
                CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun AppRow(
    app: InstalledApp,
    locked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (locked) {
            AccentLavender.copy(alpha = 0.065f)
        } else {
            Color.White.copy(alpha = 0.018f)
        },
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.9f),
        label = "appRowBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = if (locked) {
            AccentLavender.copy(alpha = 0.18f)
        } else {
            Color.Transparent
        },
        label = "appRowBorder",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(21.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(21.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app = app, size = 46.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 13.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (locked) {
                    Row(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(CircleShape)
                            .background(AccentLavender.copy(alpha = 0.10f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = AccentLavender,
                            modifier = Modifier.size(9.dp),
                        )
                        Text(
                            text = stringResource(R.string.apps_selected_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentLavender,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        LocklyToggle(
            checked = locked,
            onCheckedChange = { onToggle() },
        )
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = AccentLavender,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(30.dp),
            )
            Text(
                text = stringResource(R.string.apps_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
    }
}

@Composable
private fun EmptyState(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 46.dp, start = 10.dp, end = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(LocklySurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.padding(top = 18.dp),
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
