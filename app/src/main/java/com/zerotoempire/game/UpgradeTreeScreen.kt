package com.zerotoempire.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun PremiumUpgradeTreeScreen(
    vm: GameViewModel,
    requestedUpgradeId: String? = null,
    onUpgradeRequestHandled: () -> Unit = {},
    onEarnGems: (String) -> Unit = {},
) {
    val visibleLab = remember(vm) { vm.state.distinctUntilChanged(UpgradeProgression::sameLabView) }
    val observed by visibleLab.collectAsStateWithLifecycle(initialValue = null)
    val state = observed ?: return
    val nodes = remember(state.upgradeRanks) { UpgradeProgression.nodes(state) }
    val targetIndex = nodes.indexOfFirst { it.id == requestedUpgradeId }.takeIf { it >= 0 }?.plus(1)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = targetIndex ?: 0)
    val scope = rememberCoroutineScope()
    LaunchedEffect(requestedUpgradeId, targetIndex) {
        if (targetIndex != null) {
            listState.scrollToItem(targetIndex)
            onUpgradeRequestHandled()
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        premiumUpgradeTree(vm, state, nodes, onEarnGems) { prerequisite ->
            val index = nodes.indexOfFirst { it.id == prerequisite }
            if (index >= 0) scope.launch { listState.scrollToItem(index + 1) }
        }
    }
}
