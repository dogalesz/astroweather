package com.astroweather.ui.objects.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astroweather.ui.theme.*
import com.astroweather.viewmodel.SuggestionItem

@Composable
fun SuggestionRow(
    item: SuggestionItem,
    onTap: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onTap() }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (item.isSimbadFallback) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = TextMuted)) { append("search simbad for ") }
                    withStyle(SpanStyle(color = TextSecondary)) { append("\"${item.displayName}\"") }
                    withStyle(SpanStyle(color = TextMuted)) { append(" ↗") }
                },
                style = MonoData.copy(fontSize = 12.sp)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MonoData.copy(fontSize = 13.sp, color = TextPrimary)
                    )
                    if (item.commonName != null) {
                        Text(
                            text = item.commonName,
                            style = MonoData.copy(fontSize = 11.sp, color = TextVeryMuted)
                        )
                    }
                }
                Text(
                    text = item.type.uppercase(),
                    style = MonoData.copy(fontSize = 10.sp, color = TextVeryMuted)
                )
            }
        }
    }
}
