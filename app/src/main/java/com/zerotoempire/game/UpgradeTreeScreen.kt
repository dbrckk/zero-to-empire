package com.zerotoempire.game

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PremiumUpgradeTreeScreen(vm: GameViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 18.dp, 16.dp, 148.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { PremiumUpgradeTree(vm, state, Modifier.fillMaxWidth()) }
        item {
            EmpireGoldButton(
                text = stringResource(R.string.upgrades_boost),
                onClick = vm::activateProfitBoost,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
