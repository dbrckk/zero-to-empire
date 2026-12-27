package com.zerotoempire.game

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** A play-through guide in the existing dock, not a blocking tutorial screen. */
@Composable
internal fun FirstEmpireDock(vm: GameViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    val stand = state.businesses.first { it.id == 0 }
    val shop = state.businesses.first { it.id == 1 }
    val maya = Managers.catalog.first { it.businessId == 0 }
    val firstMilestone = GameEconomy.nextMilestoneLevel(0) ?: 10
    val hasMaya = maya.businessId in state.hiredManagerIds
    if (hasMaya) {
        LaunchedEffect(vm) { vm.completeOnboarding() }
        return
    }

    val action: () -> Unit
    val title: String
    val hint: String
    when {
        stand.level == 0 && state.cash >= stand.nextCost -> {
            title = stringResource(R.string.first_steps_open_stand)
            hint = stringResource(R.string.first_steps_price, EmpireNumberFormat.compact(stand.nextCost))
            action = { vm.buyBulk(stand.id, BuyMode.X1) }
        }
        stand.level in 1 until firstMilestone && state.cash >= stand.nextCost -> {
            title = stringResource(R.string.first_steps_upgrade_stand)
            hint = stringResource(R.string.first_steps_level, stand.level, firstMilestone)
            action = { vm.buyBulk(stand.id, BuyMode.X1) }
        }
        stand.level >= 1 && state.cash >= maya.cost -> {
            title = stringResource(R.string.first_steps_recruit_maya)
            hint = stringResource(R.string.first_steps_hire_price, EmpireNumberFormat.compact(maya.cost))
            action = { vm.hireManager(maya.businessId) }
        }
        stand.level >= firstMilestone && shop.level == 0 && state.cash >= shop.nextCost &&
            ContentUnlocks.isBusinessVisible(shop.id, state.eraLifetimeCash) -> {
            title = stringResource(R.string.first_steps_open_shop)
            hint = stringResource(R.string.first_steps_price, EmpireNumberFormat.compact(shop.nextCost))
            action = { vm.buyBulk(shop.id, BuyMode.X1) }
        }
        else -> {
            title = stringResource(R.string.first_steps_earn)
            hint = if (stand.level < firstMilestone) {
                stringResource(R.string.first_steps_level, stand.level, firstMilestone)
            } else {
                stringResource(R.string.first_steps_maya_remaining, EmpireNumberFormat.compact((maya.cost - state.cash).coerceAtLeast(0.0)))
            }
            action = vm::tap
        }
    }

    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        EmpirePanel(
            modifier = Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = action),
            shape = RoundedCornerShape(14.dp),
            accent = EmpireColors.Gold,
            strong = true
        ) {
            Column(Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                Text(title, color = EmpireColors.GoldBright, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text(hint, color = EmpireColors.TextSecondary, fontSize = 11.sp)
            }
        }
        TextButton(onClick = vm::completeOnboarding, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.first_steps_hide), color = EmpireColors.TextSecondary, fontSize = 12.sp)
        }
    }
}
