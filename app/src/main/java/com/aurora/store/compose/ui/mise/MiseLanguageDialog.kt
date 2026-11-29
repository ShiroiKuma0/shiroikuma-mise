/*
 * 白い熊 店 (shiroikuma-mise) fork: the app-language picker.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.mise

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.store.R
import com.aurora.store.compose.composable.AlertDialog
import com.aurora.store.compose.composable.TextButton
import com.aurora.store.mise.ColorSlot
import com.aurora.store.mise.LocalMiseUi
import com.aurora.store.mise.MiseLanguage

private val THICK = 3.dp
private val THIN = 1.25.dp

/**
 * The language picker in its settled form. From top to bottom: the title with the globe; 日本語
 * and English as two full-width outlined pills that never scroll; one framed box that scrolls by
 * itself, with "System default" first and the other listed languages by their own name as plain
 * rows; Cancel. Every pill and row carries its selection ring, a bundled flag, the language in
 * its own words with the country beneath in the dim colour, and the tag in dim monospace in a
 * right-hand column of its own — also for a right-to-left language. Choosing applies at once.
 */
@Composable
fun MiseLanguageDialog(onDismiss: () -> Unit) {
    val ui = LocalMiseUi.current
    val context = LocalContext.current
    val activity = LocalActivity.current
    val current = remember { MiseLanguage.tag(context) }
    val pinned = remember { MiseLanguage.pinned(context) }
    // An empty tag is "System default": the app has no language of its own and follows the phone.
    val boxed = remember {
        listOf(MiseLanguage.Entry("", "", "", "", R.drawable.sk_flag_globe)) +
            MiseLanguage.boxed(context)
    }
    val frame = Color(ui.borderColor)
    val hairline = lerp(Color(ui.background), Color(ui.accentColor), 0.7f)
    val choose: (String) -> Unit = { tag ->
        onDismiss()
        if (tag != current) activity?.let { MiseLanguage.set(it, tag) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(ui.surface),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_mise_language),
                    contentDescription = null,
                    tint = Color(ui.colorOf(ColorSlot.SECTION_WORDS)),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.mise_ui_section_language),
                    color = Color(ui.accentColor),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            // The tag column stays at the right whatever the language of the app.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column {
                    pinned.forEach { row ->
                        val selected = row.tag == current
                        LanguageRow(
                            row = row,
                            selected = selected,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .border(if (selected) THICK else THIN, frame, CircleShape),
                            onClick = { choose(row.tag) }
                        )
                    }
                    val boxShape = RoundedCornerShape(16.dp)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp)
                            .border(THIN, frame, boxShape)
                            .clip(boxShape)
                            .padding(4.dp)
                    ) {
                        itemsIndexed(boxed, key = { _, row -> row.tag }) { index, row ->
                            val selected = row.tag == current
                            val nextSelected = boxed.getOrNull(index + 1)?.tag == current
                            LanguageRow(
                                row = row,
                                selected = selected,
                                modifier = if (selected) {
                                    Modifier
                                        .padding(vertical = 3.dp)
                                        .border(THICK, frame, CircleShape)
                                } else {
                                    Modifier
                                },
                                onClick = { choose(row.tag) }
                            )
                            if (index < boxed.lastIndex && !selected && !nextSelected) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp)
                                        .height(1.dp)
                                        .background(hairline)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/** One language: ring, flag, name over country, tag. The caller's [modifier] draws any frame. */
@Composable
private fun LanguageRow(
    row: MiseLanguage.Entry,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val ui = LocalMiseUi.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val ring = Color(if (selected) ui.accentColor else ui.colorOf(ColorSlot.SWITCH_OFF))
        Box(
            modifier = Modifier.size(18.dp).border(2.dp, ring, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Box(Modifier.size(8.dp).background(ring, CircleShape))
        }
        Spacer(Modifier.width(10.dp))
        Image(
            painter = painterResource(row.flag),
            contentDescription = null,
            modifier = Modifier.size(width = 26.dp, height = 24.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = row.name.ifEmpty { stringResource(R.string.mise_ui_language_system) },
                color = Color(ui.textColor),
                fontSize = ui.fontSize.sp,
                fontWeight = if (selected) FontWeight.Bold else null
            )
            if (row.country.isNotEmpty()) {
                Text(
                    text = row.country,
                    color = Color(ui.textDimColor),
                    fontSize = ui.labelSize.sp
                )
            }
        }
        if (row.shownTag.isNotEmpty()) {
            Text(
                text = row.shownTag,
                color = Color(ui.textDimColor),
                fontSize = ui.labelSize.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
