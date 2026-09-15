package dev.yunuskorkmaz.evtile.mobile.entities

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import dev.yunuskorkmaz.evtile.mobile.R
import dev.yunuskorkmaz.evtile.mobile.editor.EntitiesState
import dev.yunuskorkmaz.evtile.mobile.ui.haErrorText
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.ha.EntityState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EntityPickerScreen(
    slot: EntitySlot,
    entities: EntitiesState,
    onPick: (EntityState) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val all = (entities as? EntitiesState.Loaded)?.entities.orEmpty()
    val groups = remember(all, query, slot) { EntitySearch.groups(all, query, slot) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            when (slot) {
                                EntitySlot.HEADER -> R.string.picker_title_header
                                EntitySlot.BUTTON -> R.string.picker_title_button
                                EntitySlot.FOOTER -> R.string.picker_title_footer
                            },
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.picker_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).imePadding()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.picker_search)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenPadding, vertical = Dimens.inlineSpacing),
            )

            when (entities) {
                EntitiesState.Loading -> CenteredBox { CircularProgressIndicator() }
                EntitiesState.NoConnection -> CenteredBox { Text(stringResource(R.string.editor_no_connection)) }
                is EntitiesState.Failed -> CenteredBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.editor_entities_failed, haErrorText(entities.error)))
                        TextButton(onClick = onRetry) { Text(stringResource(R.string.editor_retry)) }
                    }
                }
                is EntitiesState.Loaded -> if (groups.isEmpty()) {
                    CenteredBox { Text(stringResource(R.string.picker_empty)) }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        for (group in groups) {
                            stickyHeader(key = "group:${group.domain}") {
                                Text(
                                    text = group.domain,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(horizontal = Dimens.screenPadding, vertical = Dimens.inlineSpacing),
                                )
                            }
                            items(group.entities, key = { it.entityId }) { entity ->
                                EntityRow(entity) { onPick(entity) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntityRow(entity: EntityState, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.listRowMinHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.screenPadding),
    ) {
        Column(Modifier.weight(1f)) {
            Text(EntitySearch.displayName(entity), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                entity.entityId,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val unit = entity.unitOfMeasurement?.let { " $it" }.orEmpty()
        Text(
            entity.state + unit,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Dimens.inlineSpacing),
        )
    }
}

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(Dimens.screenPadding), contentAlignment = Alignment.Center) { content() }
}
