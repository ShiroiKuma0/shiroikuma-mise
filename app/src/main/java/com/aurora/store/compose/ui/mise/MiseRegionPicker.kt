/*
 * 白い熊 店 (shiroikuma-mise) fork: the store region — which country's Google Play answers. A pill
 * that shows it, and the dialog that picks it; used in the search bar and on the Languages screen.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.mise

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aurora.store.R
import com.aurora.store.compose.composable.AlertDialog
import com.aurora.store.compose.composable.OutlinedButton
import com.aurora.store.mise.LocalMiseUi
import java.text.Normalizer
import java.util.Locale

/** The region's name in the app's language, e.g. "Japan" for `JP`; the code itself if unknown. */
@Composable
fun regionName(region: String): String {
    val display = LocalConfiguration.current.locales[0]
    return Locale("", region).getDisplayCountry(display).ifBlank { region }
}

/**
 * The small pill that shows the store region by its code and opens the picker. A request
 * without any region — Google then goes by the network address — shows "?" in the warning
 * colour.
 */
@Composable
fun MiseRegionPill(region: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ui = LocalMiseUi.current
    val color = Color(if (region.isEmpty()) ui.warnColor else ui.accentColor)
    val border = Color(if (region.isEmpty()) ui.warnColor else ui.borderColor)
    val label = stringResource(
        R.string.mise_play_region,
        if (region.isEmpty()) "?" else "${regionName(region)} ($region)"
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .border(1.25.dp, border, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = region.ifEmpty { "?" },
            color = color,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

/**
 * Picks the store region. "Automatic" comes first and follows the Play language, then the
 * system; the countries follow by name, and a search narrows them.
 *
 * @param chosen The region picked by hand, blank while automatic.
 * @param automatic What automatic resolves to right now, blank when to nothing.
 * @param onPick Called with the picked code, blank for automatic.
 */
@Composable
fun MiseRegionDialog(
    chosen: String,
    automatic: String,
    onPick: (region: String) -> Unit,
    onDismiss: () -> Unit
) {
    val ui = LocalMiseUi.current
    val display = LocalConfiguration.current.locales[0]
    var query by remember { mutableStateOf("") }

    val countries = remember(display) {
        Locale.getISOCountries()
            .map { code -> code to Locale("", code).getDisplayCountry(display).ifBlank { code } }
            .sortedBy { it.second }
    }
    val shown = remember(query, countries) {
        val wanted = fold(query)
        if (wanted.isEmpty()) {
            countries
        } else {
            countries.filter { (code, name) ->
                fold(name).contains(wanted) || code.lowercase(Locale.ROOT) == wanted ||
                    fold(Locale("", code).getDisplayCountry(Locale.ENGLISH)).contains(wanted)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.mise_region_title), fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.mise_region_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.mise_region_search_hint)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_round_search),
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    if (query.isBlank()) {
                        item(key = "auto") {
                            RegionRow(
                                name = if (automatic.isEmpty()) {
                                    stringResource(R.string.mise_region_auto_none)
                                } else {
                                    stringResource(
                                        R.string.mise_region_auto,
                                        Locale("", automatic).getDisplayCountry(display)
                                            .ifBlank { automatic }
                                    )
                                },
                                code = automatic,
                                selected = chosen.isEmpty(),
                                onClick = { onPick("") }
                            )
                        }
                    }
                    items(items = shown, key = { it.first }) { (code, name) ->
                        RegionRow(
                            name = name,
                            code = code,
                            selected = code == chosen,
                            onClick = { onPick(code) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.mise_action_cancel))
            }
        }
    )
}

@Composable
private fun RegionRow(name: String, code: String, selected: Boolean, onClick: () -> Unit) {
    val ui = LocalMiseUi.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ui.cornerRadius.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.requiredSize(20.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = Color(ui.accentColor),
                    modifier = Modifier.requiredSize(18.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            fontWeight = if (selected) FontWeight.Bold else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = code,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Lower case without accents, so "cesko" finds "Česko". */
private fun fold(text: String): String = Normalizer
    .normalize(text.trim(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "")
    .lowercase(Locale.ROOT)
