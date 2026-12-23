package com.zerotoempire.game

import androidx.compose.ui.res.stringResource
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ViralShareChip(state: GameState, meta: PlayerMeta) {
    val milestone = ViralMilestones.latestUnlocked(state.eraLifetimeCash) ?: return
    val context = LocalContext.current
    val headline = shareMilestoneHeadline(milestone)
    val body = shareMilestoneBody(milestone)
    val chooserTitle = stringResource(R.string.share_chooser_title)
    val era = EmpireEras.current(state.eraLifetimeCash)
    val dynastyRank = DynastyProgression.status(state, meta).rank.level
    val signature = stringResource(
        R.string.share_empire_signature,
        eraName(era),
        dynastyRank,
        EmpireNumberFormat.money(state.eraLifetimeCash),
    )
    EmpirePanel(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) {
                val text = buildString {
                    append(headline)
                    append("\n")
                    append(body)
                    append("\n")
                    append(signature)
                    append("\n\nZERO → EMPIRE")
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(intent, chooserTitle))
            },
        shape = RoundedCornerShape(50),
        accent = EmpireColors.Cyan,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetaSprite(MetaSpriteKind.SHARE, size = 24.dp)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.share_milestone), color = EmpireColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black)
        }
    }
}
