package com.astroweather.ui.tonight.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.data.model.PlannedObject
import com.astroweather.data.model.Priority
import com.astroweather.ui.theme.*
import androidx.compose.ui.res.stringResource
import com.astroweather.R

@Composable
fun ObjectPlanRow(
    obj: PlannedObject,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val priorityColor = when (obj.priority) {
        Priority.HIGH -> AccentGreen
        Priority.MEDIUM -> AccentAmber
        Priority.LOW -> TextMuted
    }
    val priorityLabel = stringResource(
        when (obj.priority) {
            Priority.HIGH -> R.string.plan_priority_high
            Priority.MEDIUM -> R.string.plan_priority_medium
            Priority.LOW -> R.string.plan_priority_low
        }
    )
    // An on-device plan leaves the reason blank so it can be worded here rather
    // than arriving as English from the scorer.
    val reason = if (obj.needsLocalisedReason) {
        stringResource(
            R.string.plan_object_reason,
            obj.scorePercent,
            obj.peakAltitudeDeg.toInt(),
            obj.moonSeparationDeg
        )
    } else {
        obj.reason
    }
    val rowDescription = stringResource(
        R.string.plan_object_a11y,
        obj.name,
        priorityLabel,
        obj.bestTime,
        obj.peakAltitudeDeg.toInt(),
        reason
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = rowDescription
            }
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Row 1: priority dot + name + best time
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(priorityColor)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = obj.name,
                        style = BodySmall.copy(
                            fontSize = 15.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            color = TextPrimary
                        )
                    )
                }
                Text(
                    text = obj.bestTime,
                    style = MonoData.copy(fontSize = 12.sp, color = TextMuted)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Row 2: type · reason
            Row(modifier = Modifier.padding(start = 18.dp)) {
                Text(
                    text = stringResource(
                        R.string.plan_object_summary,
                        obj.type.replace("_", " "),
                        reason
                    ),
                    style = SectionLabel.copy(fontSize = 11.sp, color = TextMuted, letterSpacing = 0.5.sp),
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Altitude bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp)
                    .height(4.dp)
                    .background(BarBackground)
            ) {
                val fraction = (obj.peakAltitudeDeg / 90.0).toFloat().coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(priorityColor)
                )
            }
        }

        // Bottom border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(DividerSubtle)
        )
    }
}
