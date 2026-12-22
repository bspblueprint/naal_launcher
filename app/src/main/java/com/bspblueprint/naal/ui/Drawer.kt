package com.bspblueprint.naal.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.bspblueprint.naal.Store
import com.bspblueprint.naal.apps.Apps

/** All apps, with search. [open] is false once it has slid away, which clears the search. */
@Composable
fun Drawer(apps: Apps, store: Store, look: Look, open: Boolean, scroll: NestedScrollConnection, onClose: () -> Unit, onSettings: () -> Unit) {
    val ink = css(look.panelText)
    var query by remember { mutableStateOf("") }
    val grid = rememberLazyGridState()
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    LaunchedEffect(open) { if (!open) { query = ""; focus.clearFocus(); grid.scrollToItem(0) } }
    val q = query.trim()
    val shown = remember(apps.all, q) { if (q.isEmpty()) apps.all else apps.all.filter { it.label.contains(q, true) || it.tamil?.contains(q) == true } }
    val onHome = store.home.orEmpty()
    Column(Modifier.fillMaxSize().background(css(look.panel)).statusBarsPadding().imePadding().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column { Txt("எல்லா செயலிகள்", 24f, ink, weight = FontWeight.W700, family = Baloo, line = 1.15f); Txt("All apps", 18f, ink, weight = FontWeight.W700, family = Baloo, line = 1.15f) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(44.dp).clip(CircleShape).border(2.dp, Gold, CircleShape).clickable(onClick = onSettings).semantics { contentDescription = "Naal settings" }, Alignment.Center) { SettingsIcon(ink, Modifier.size(22.dp)) }
                Pill("Close", css(look.panel), ink, onClick = onClose)
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).background(css(look.word), RoundedCornerShape(24.dp)).border(1.5.dp, Gold, RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 11.dp), Alignment.CenterStart) {
            if (query.isEmpty()) Txt("Search apps", 16.5f, css(look.wordText).copy(alpha = .7f))
            BasicTextField(
                query, { query = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Search apps" }, singleLine = true, textStyle = type(16.5f).copy(color = css(look.wordText)), cursorBrush = SolidColor(css(look.wordTitle)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { shown.firstOrNull()?.let { apps.open(it, null, null) } }),
            )
        }
        if (shown.isEmpty() && q.isNotEmpty()) Txt("No app is called “$q”.", 16f, ink, Modifier.padding(6.dp, 22.dp))
        LazyVerticalGrid(
            GridCells.Fixed(4), Modifier.fillMaxSize().padding(top = 12.dp).nestedScroll(scroll), grid,
            PaddingValues(top = 6.dp, bottom = 20.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(shown, { it.key }) { a ->
                AppIcon(a, apps, store.names, ink, a.key in onHome, { Toast.makeText(context, "Home is full. Hold an app there to remove it first.", Toast.LENGTH_LONG).show() })
            }
        }
    }
}
