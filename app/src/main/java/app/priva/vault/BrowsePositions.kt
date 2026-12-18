package app.priva.vault

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember

// Scoped to the unlocked navigation tree. Keep only offsets, never a lazy
// layout (which can retain rows), search strings or custom service names.
internal class BrowsePositions {
    private val positions = mutableMapOf<String,ListPosition>()

    @Composable fun stateFor(key: String) = positions.getOrPut(key) { ListPosition() }.state()
}

internal class ListPosition {
    private var index = 0
    private var offset = 0

    @Composable fun state(): LazyListState {
        val state = remember(this) { LazyListState(index,offset) }
        DisposableEffect(state) {
            onDispose {
                index = state.firstVisibleItemIndex
                offset = state.firstVisibleItemScrollOffset
            }
        }
        return state
    }
}
