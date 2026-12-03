package com.aria.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Editorial section header: optional small overline above a Title-size heading. */
@Composable
fun SectionHeader(title: String, overline: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(start = Space.margin, end = Space.margin, top = Space.xxl, bottom = Space.m)) {
        if (overline != null) Text(overline.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Text tab: no pill background; the selected tab is full strength with a short accent bar. */
@Composable
fun TextTab(text: String, selected: Boolean, onClick: () -> Unit) {
    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f), tween(200), label = "tabfg")
    val bar by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, tween(200), label = "tabbar")
    Column(Modifier.pressable(onClick).padding(vertical = Space.s), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = fg, fontSize = 15.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false)
        Spacer(Modifier.height(Space.xs))
        Box(Modifier.width(18.dp).height(2.dp).background(bar))
    }
}

@Composable
fun TextTabs(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = Space.margin), horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
        items.forEachIndexed { i, t -> TextTab(t, i == selected) { onSelect(i) } }
    }
}
