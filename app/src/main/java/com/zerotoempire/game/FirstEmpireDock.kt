package com.zerotoempire.game

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.ceil

/** A play-through guide in the existing dock, not a blocking tutorial screen. */
@Composable
internal fun FirstEmpireDock(vm: GameViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    val stand = state.businesses.first { it.id == 0 }
    val maya = Managers.catalog.first { it.businessId == 0 }
    val firstMilestone = GameEconomy.nextMilestoneLevel(0) ?: 10
    val hasMaya = maya.businessId in state.hiredManagerIds
    if (hasMaya) {
        LaunchedEffect(vm) { vm.completeOnboarding() }
        return
    }

    val savingForMaya = stand.level >= firstMilestone || (stand.level > 0 && state.cash >= maya.cost)
    val goalCost = if (savingForMaya) maya.cost else stand.nextCost
    val canAfford = state.cash >= goalCost
    val shortfall = (goalCost - state.cash).coerceAtLeast(0.0)
    val progress = if (savingForMaya) {
        (state.cash / maya.cost).toFloat().coerceIn(0f, 1f)
    } else {
        stand.level.toFloat() / firstMilestone
    }
    // A rough estimate at the current foreground rate, not a timer or an offline promise.
    val passiveHint = if (savingForMaya && !canAfford && state.incomePerSecond > 0.0) {
        val minutes = shortfall / state.incomePerSecond / 60.0
        when {
            minutes <= 1.0 -> stringResource(R.string.first_steps_maya_passive_under_minute)
            minutes <= 99.0 -> stringResource(R.string.first_steps_maya_passive_minutes, ceil(minutes).toInt())
            else -> stringResource(R.string.first_steps_maya_passive_foreground)
        }
    } else null
    val action: () -> Unit
    val title: String
    val hint: String
    when {
        savingForMaya && canAfford -> {
            title = stringResource(R.string.first_steps_recruit_maya)
            hint = stringResource(R.string.first_steps_hire_price, EmpireNumberFormat.compact(maya.cost))
            action = { vm.hireManager(maya.businessId) }
        }
        savingForMaya -> {
            title = stringResource(R.string.first_steps_earn_per_tap, EmpireNumberFormat.compact(state.tapValue))
            hint = stringResource(R.string.first_steps_maya_remaining, EmpireNumberFormat.compact(shortfall))
            action = vm::tap
        }
        stand.level == 0 && canAfford -> {
            title = stringResource(R.string.first_steps_open_stand)
            hint = stringResource(R.string.first_steps_price, EmpireNumberFormat.compact(goalCost))
            action = { vm.buyBulk(stand.id, BuyMode.X1) }
        }
        stand.level > 0 && canAfford -> {
            title = stringResource(R.string.first_steps_upgrade_stand)
            hint = stringResource(R.string.first_steps_level_price, stand.level, firstMilestone, EmpireNumberFormat.compact(goalCost))
            action = { vm.buyBulk(stand.id, BuyMode.X1) }
        }
        else -> {
            title = stringResource(R.string.first_steps_earn_per_tap, EmpireNumberFormat.compact(state.tapValue))
            hint = if (stand.level > 0) {
                stringResource(R.string.first_steps_level_remaining, stand.level, firstMilestone, EmpireNumberFormat.compact(shortfall))
            } else {
                stringResource(R.string.first_steps_stand_remaining, EmpireNumberFormat.compact(shortfall))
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
                passiveHint?.let { Text(it, color = EmpireColors.Cyan, fontSize = 11.sp) }
                if (stand.level > 0) {
                    Box(
                        Modifier.padding(top = 4.dp).fillMaxWidth().height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(EmpireColors.TextSecondary.copy(alpha = .24f))
                    ) {
                        Box(Modifier.fillMaxWidth(progress).height(3.dp).background(EmpireColors.Gold))
                    }
                }
            }
        }
        TextButton(onClick = vm::completeOnboarding, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.first_steps_hide), color = EmpireColors.TextSecondary, fontSize = 12.sp)
        }
    }
}
