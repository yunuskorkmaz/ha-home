package dev.yunuskorkmaz.evtile.mobile.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import dev.yunuskorkmaz.evtile.mobile.ui.theme.Dimens
import dev.yunuskorkmaz.evtile.shared.config.ButtonItem
import kotlin.math.roundToInt

// Düğme listesi: ☰ tutamacından sürükleyerek sıralanır, satıra dokununca
// düzenlenir, uzun basınca silme sorulur.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReorderableButtonList(
    buttons: List<ButtonItem>,
    rowContent: @Composable (Modifier, ButtonItem) -> Unit,
    onClick: (Int) -> Unit,
    onLongClick: (Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
) {
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableIntStateOf(0) }
    val currentButtons by rememberUpdatedState(buttons)
    val currentOnMove by rememberUpdatedState(onMove)

    Column {
        buttons.forEachIndexed { index, item ->
            val dragging = draggingIndex == index
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.listRowMinHeight)
                    .onSizeChanged { rowHeight = it.height }
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (dragging) dragOffset else 0f
                        shadowElevation = if (dragging) DRAG_ELEVATION else 0f
                    }
                    .combinedClickable(onClick = { onClick(index) }, onLongClick = { onLongClick(index) }),
            ) {
                Icon(
                    imageVector = Icons.Filled.Menu,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = Dimens.inlineSpacing)
                        .size(Dimens.dragHandleSize)
                        .pointerInput(index) {
                            detectDragGestures(
                                onDragStart = {
                                    draggingIndex = index
                                    dragOffset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                },
                                onDragEnd = {
                                    val from = draggingIndex
                                    if (from != null && rowHeight > 0) {
                                        val to = (from + (dragOffset / rowHeight).roundToInt())
                                            .coerceIn(0, currentButtons.lastIndex)
                                        currentOnMove(from, to)
                                    }
                                    draggingIndex = null
                                    dragOffset = 0f
                                },
                                onDragCancel = {
                                    draggingIndex = null
                                    dragOffset = 0f
                                },
                            )
                        },
                )
                rowContent(Modifier.weight(1f), item)
            }
        }
    }
}

private const val DRAG_ELEVATION = 8f
