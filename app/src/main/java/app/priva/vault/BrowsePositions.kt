package app.priva.vault

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember

// Scoped to the unlocked navigation tree. Keep only offsets, never a lazy
// layout (which can retain rows), search strings or custom service names.
internal class BrowsePositions {
    private class Position(val index: Int, val offset: Int)
    private val positions = mutableMapOf<String,Position>()

    @Composable fun stateFor(key: String): LazyListState {
        val state = remember(this,key) {
            val previous = positions[key]
            LazyListState(previous?.index ?: 0,previous?.offset ?: 0)
        }
        DisposableEffect(state) {
            onDispose {
                positions[key] = Position(state.firstVisibleItemIndex,state.firstVisibleItemScrollOffset)
            }
        }
        return state
    }
}
