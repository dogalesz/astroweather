package com.astroweather.ui.objects.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.astroweather.ui.theme.*
import androidx.compose.ui.res.stringResource
import com.astroweather.R

@Composable
fun RecentSearches(
    recents: List<String>,
    onSelect: (String) -> Unit
) {
    if (recents.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = stringResource(R.string.objects_recent),
            style = SectionLabel
        )
        Spacer(modifier = Modifier.height(8.dp))

        recents.reversed().forEach { name ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { role = Role.Button }
                    .clickable { onSelect(name) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    style = MonoData.copy(fontSize = 13.sp, color = TextSecondary)
                )
            }
        }
    }
}
