package com.android.systemui.axdynamicbar.ui.compose

import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.axdynamicbar.shared.*
import com.android.systemui.res.R
import android.text.format.DateFormat
import java.util.Date
import com.android.systemui.alpha.theme.AlphaColors

@Composable
internal fun AlarmExpanded(event: IslandEvent.Alarm, interactor: IslandActions) {
    val alarm = stringResource(R.string.ax_dynamic_bar_alarm)
    val ringing = stringResource(R.string.ax_dynamic_bar_ringing)
    val name = remember(event.label, alarm) { givenName(event.label, listOf(alarm)) }
    val hasTime = event.triggerTimeMs > 0L
    HeroCard(
        label = name.takeIf { hasTime },
        accent = OrangeAccent,
        value =
            when {
                hasTime ->
                    DateFormat.getTimeFormat(LocalContext.current).format(Date(event.triggerTimeMs))
                else -> name ?: if (event.isRinging) ringing else alarm
            },
        leading = { HeroIcon(Icons.Filled.Alarm, OrangeAccent, ringing = event.isRinging) },
        actions = {
            RoundAction(Icons.Filled.Close, stringResource(R.string.ax_dynamic_bar_dismiss)) {
                interactor.dismissEvent(event)
            }
        },
    )
}

@Composable
internal fun RowScope.CompactAlarmRow(
    event: IslandEvent.Alarm,
    interactor: IslandActions,
) {
    Box(
        modifier =
            Modifier.size(SizeCompactIcon).clip(ShapeCompact).background(OrangeAccent),
        contentAlignment = Alignment.Center,
    ) {
        if (event.isRinging) PulsingDot(color = OrangeAccent, size = SizeIconSm)
        else Icon(Icons.Filled.Alarm, null, tint = AlphaColors.onAccentColor, modifier = Modifier.size(18.dp))
    }
    Spacer(Modifier.width(SpaceLg))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SpaceXxs)) {
        Text(
            event.label.ifEmpty { stringResource(R.string.ax_dynamic_bar_alarm) },
            color = OnCardText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (event.isRinging) Text(stringResource(R.string.ax_dynamic_bar_ringing), color = OrangeAccent, style = MaterialTheme.typography.labelSmall)
    }
    if (event.isRinging) {
        Spacer(Modifier.width(SpaceMd))
        Surface(
            onClick = { interactor.dismissEvent(event) },
            shape = ShapeChip,
            color = OrangeAccent,
        ) {
            Text(
                stringResource(R.string.ax_dynamic_bar_dismiss),
                color = AlphaColors.onAccentColor,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = SpaceLg, vertical = SpaceSm),
            )
        }
    }
}
