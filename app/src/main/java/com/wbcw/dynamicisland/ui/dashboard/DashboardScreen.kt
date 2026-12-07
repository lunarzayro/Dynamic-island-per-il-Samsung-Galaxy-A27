package com.wbcw.dynamicisland.ui.dashboard

import android.content.Context
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.service.IslandOverlayService
import com.wbcw.dynamicisland.util.Perm
import com.wbcw.dynamicisland.util.Permissions

private val TABS = listOf("Home", "Stile", "Animazioni", "Funzioni", "Permessi", "Info")
private const val TAB_PERMISSIONS = 4

@Composable
fun DashboardScreen() {
    val ctx = LocalContext.current
    val settings by IslandRuntime.settingsRepo.flow.collectAsState()
    var tab by remember { mutableIntStateOf(0) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header: logo + master switch
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WbcwLogo(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Switch(checked = settings.enabled, onCheckedChange = { on -> setEnabled(ctx, on) })
                Text(if (settings.enabled) "ON" else "OFF", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
            }
        }

        PreviewPanel(settings, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(4.dp))

        ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            TABS.forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label, fontSize = 14.sp) })
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tab) {
                0 -> HomeTab(settings) { tab = TAB_PERMISSIONS }
                1 -> StyleTab(settings)
                2 -> AnimationsTab(settings)
                3 -> FeaturesTab(settings)
                4 -> PermissionsTab()
                else -> AboutTab()
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Master switch. Turning ON needs the overlay permission first. */
private fun setEnabled(ctx: Context, on: Boolean) {
    val repo = IslandRuntime.settingsRepo
    if (on) {
        if (!Settings.canDrawOverlays(ctx)) {
            Toast.makeText(ctx, "Concedi prima «Mostra sopra altre app»", Toast.LENGTH_LONG).show()
            Permissions.settingsIntent(ctx, Perm.OVERLAY)?.let { ctx.startActivity(it) }
            return
        }
        repo.update { it.copy(enabled = true) }
        IslandOverlayService.start(ctx)
        if (!Permissions.isGranted(ctx, Perm.NOTIF_ACCESS)) {
            Toast.makeText(ctx, "Per notifiche e musica concedi l'accesso alle notifiche (scheda Permessi)", Toast.LENGTH_LONG).show()
        }
    } else {
        repo.update { it.copy(enabled = false) }
        IslandOverlayService.stop(ctx)
    }
}
