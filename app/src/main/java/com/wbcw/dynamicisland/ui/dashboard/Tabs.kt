package com.wbcw.dynamicisland.ui.dashboard

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wbcw.dynamicisland.BuildConfig
import com.wbcw.dynamicisland.core.IslandRuntime
import com.wbcw.dynamicisland.data.IslandSettings
import com.wbcw.dynamicisland.monitor.TimerController
import com.wbcw.dynamicisland.ui.theme.Wbcw
import com.wbcw.dynamicisland.util.Perm
import com.wbcw.dynamicisland.util.Permissions

private fun upd(block: (IslandSettings) -> IslandSettings) = IslandRuntime.settingsRepo.update(block)

// ================================================================== HOME

@Composable
fun HomeTab(s: IslandSettings, goToPermissions: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val missing = remember(tick, s.enabled) { Permissions.missingRequired(ctx) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section("STATO") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (missing.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    null, tint = if (missing.isEmpty()) Wbcw.VioletLight else MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.padding(4.dp))
                Column {
                    Text(if (s.enabled) "Dynamic Island attiva" else "Dynamic Island disattivata", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (missing.isEmpty()) "Tutti i permessi essenziali sono concessi."
                        else "Mancano: " + missing.joinToString { it.title },
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (missing.isNotEmpty()) PrimaryButton("Concedi permessi", goToPermissions, Modifier.fillMaxWidth())
        }

        Section("GALAXY A27") {
            Text(
                "Il preset parte da valori stimati per il Galaxy A27 5G (6,7\" FHD+, foro camera frontale). " +
                    "Samsung non pubblica la posizione esatta del foro: attiva la calibrazione e regola larghezza, altezza e posizione fino a coprirlo perfettamente.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecondaryButton("Applica preset Galaxy A27", { upd { it.withA27Preset() } }, Modifier.fillMaxWidth())
            SwitchRow(
                "Modalità calibrazione", "Mostra bordo viola e mirino sulla pillola (anche con il telefono a riposo).",
                s.calibration,
            ) { v -> upd { it.copy(calibration = v) } }
        }

        TimerTools(s)
    }
}

@Composable
private fun TimerTools(s: IslandSettings) {
    val ctx = LocalContext.current
    fun guard(block: () -> Unit) {
        if (!s.enabled) Toast.makeText(ctx, "Attiva prima la Dynamic Island", Toast.LENGTH_SHORT).show() else block()
    }
    Section("TIMER E CRONOMETRO") {
        Text(
            "Compaiono nell'isola e restano visibili mentre usi altre app. " +
                "I timer dell'app Orologio di Samsung vengono rispecchiati automaticamente.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 5, 10, 25).forEach { m ->
                SecondaryButton("${m}m", { guard { TimerController.startCountdown(m * 60_000L) } }, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Cronometro", { guard { TimerController.startStopwatch() } }, Modifier.weight(1f))
            SecondaryButton("Ferma", { TimerController.reset() }, Modifier.weight(1f))
        }
    }
}

// ================================================================== STILE

@Composable
fun StyleTab(s: IslandSettings) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section("DIMENSIONI") {
            SliderRow("Larghezza compatta", s.collapsedWidthDp, 80..220, " dp", { v -> upd { it.copy(collapsedWidthDp = v) } })
            SliderRow("Altezza compatta", s.collapsedHeightDp, 20..50, " dp", { v -> upd { it.copy(collapsedHeightDp = v) } })
            SliderRow(
                "Spazio centrale (camera)", s.cameraGapDp, 10..80, " dp", { v -> upd { it.copy(cameraGapDp = v) } },
                subtitle = "Zona libera davanti al foro: le icone restano ai lati.",
            )
            SliderRow("Larghezza espansa", s.expandedWidthDp, 260..400, " dp", { v -> upd { it.copy(expandedWidthDp = v) } })
            SliderRow("Altezza espansa", s.expandedHeightPct, 80..130, " %", { v -> upd { it.copy(expandedHeightPct = v) } })
        }
        Section("POSIZIONE E FORMA") {
            SliderRow("Posizione orizzontale", s.offsetXDp, -120..120, " dp", { v -> upd { it.copy(offsetXDp = v) } })
            SliderRow("Posizione verticale", s.offsetYDp, -20..40, " dp", { v -> upd { it.copy(offsetYDp = v) } })
            SliderRow("Arrotondamento (espansa)", s.cornerExpandedDp, 16..48, " dp", { v -> upd { it.copy(cornerExpandedDp = v) } })
        }
        Section("ASPETTO") {
            ChoiceRow("Tema", listOf("Nero", "Auto", "Vetro"), s.islandTheme) { v -> upd { it.copy(islandTheme = v) } }
            Text(
                "Auto: nero con tema scuro, bianco con tema chiaro. Vetro: nero traslucido con bordo luminoso.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ColorRow(
                "Colore accento",
                listOf(0xFF9B5CFF, 0xFF0A84FF, 0xFFFF375F, 0xFF30D158, 0xFFFF9F0A, 0xFFFFFFFF),
                s.accentColor,
            ) { v -> upd { it.copy(accentColor = v) } }
            SliderRow("Trasparenza (opacità)", s.opacityPct, 30..100, " %", { v -> upd { it.copy(opacityPct = v) } })
        }
        Section("COMPORTAMENTO") {
            SwitchRow("Always On", "Mostra sempre la pillola nera, anche senza attività.", s.alwaysOn) { v -> upd { it.copy(alwaysOn = v) } }
            SwitchRow("Nascondi in orizzontale", "Utile per video e giochi a schermo intero.", s.hideInLandscape) { v -> upd { it.copy(hideInLandscape = v) } }
            SliderRow("Durata notifiche", s.notificationSeconds, 2..15, " s", { v -> upd { it.copy(notificationSeconds = v) } })
        }
    }
}

// ================================================================== ANIMAZIONI

@Composable
fun AnimationsTab(s: IslandSettings) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section("MOVIMENTO") {
            ChoiceRow("Stile", listOf("Elastico", "Morbido", "Sobrio"), s.animStyle) { v -> upd { it.copy(animStyle = v) } }
            SliderRow("Velocità", s.animSpeedPct, 50..200, " %", { v -> upd { it.copy(animSpeedPct = v) } })
            if (s.animStyle == 0) {
                SliderRow(
                    "Rimbalzo", s.bouncePct, 0..100, " %", { v -> upd { it.copy(bouncePct = v) } },
                    subtitle = "Quanto la pillola oltrepassa la misura finale prima di assestarsi.",
                )
            }
        }
        Section("EFFETTI") {
            SwitchRow("Effetto liquido", "La pillola si schiaccia e si allunga mentre cambia forma.", s.liquidEffect) { v -> upd { it.copy(liquidEffect = v) } }
            SwitchRow("Sfocatura nelle transizioni", "Il contenuto sfuma dal blur (Android 12+).", s.blurEffect) { v -> upd { it.copy(blurEffect = v) } }
            SwitchRow("Onde audio animate", "Barre animate durante musica e chiamate.", s.waveform) { v -> upd { it.copy(waveform = v) } }
            SwitchRow("Feedback aptico", "Una leggera vibrazione quando l'isola si espande.", s.haptics) { v -> upd { it.copy(haptics = v) } }
        }
    }
}

// ================================================================== FUNZIONI

@Composable
fun FeaturesTab(s: IslandSettings) {
    var picker by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section("PRINCIPALI") {
            SwitchRow("Musica", "Spotify, YouTube Music e ogni player con controlli multimediali.", s.fMusic) { v -> upd { it.copy(fMusic = v) } }
            SwitchRow("Chiamate", "In arrivo e in corso, con risposta e fine chiamata.", s.fCalls) { v -> upd { it.copy(fCalls = v) } }
            SwitchRow("Timer e cronometro", "Quelli dell'app e quelli dell'Orologio.", s.fTimer) { v -> upd { it.copy(fTimer = v) } }
            SwitchRow("Ricarica", "Percentuale, ricarica rapida e avviso di batteria carica.", s.fCharging) { v -> upd { it.copy(fCharging = v) } }
            SwitchRow("Notifiche", "Anteprima, mittente e apertura dell'app.", s.fNotifications) { v -> upd { it.copy(fNotifications = v) } }
        }
        Section("NOTIFICHE PER APP") {
            Text(
                if (s.blockedPackages.isEmpty()) "Tutte le app possono mostrare notifiche."
                else "${s.blockedPackages.size} app bloccate.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecondaryButton("Scegli le app", { picker = true }, Modifier.fillMaxWidth())
        }
        Section("ALTRE ATTIVITÀ") {
            SwitchRow("Navigazione GPS", "Google Maps, Waze e altre app di navigazione.", s.fNavigation) { v -> upd { it.copy(fNavigation = v) } }
            SwitchRow("Registrazione audio", "Microfono in uso e app Registratore.", s.fAudioRec) { v -> upd { it.copy(fAudioRec = v) } }
            SwitchRow("Registrazione schermo", null, s.fScreenRec) { v -> upd { it.copy(fScreenRec = v) } }
            SwitchRow("Modalità silenziosa", "Silenzioso, vibrazione, suoneria.", s.fRinger) { v -> upd { it.copy(fRinger = v) } }
            SwitchRow("Hotspot", null, s.fHotspot) { v -> upd { it.copy(fHotspot = v) } }
            SwitchRow("Bluetooth", "Connessioni e disconnessioni.", s.fBluetooth) { v -> upd { it.copy(fBluetooth = v) } }
            SwitchRow("Wi-Fi", null, s.fWifi) { v -> upd { it.copy(fWifi = v) } }
            SwitchRow("Sveglie", "Sveglia che suona, con i pulsanti reali.", s.fAlarms) { v -> upd { it.copy(fAlarms = v) } }
            SwitchRow("Eventi del calendario", "Nei 10 minuti prima dell'inizio.", s.fCalendar) { v -> upd { it.copy(fCalendar = v) } }
            SwitchRow("Download in corso", null, s.fDownloads) { v -> upd { it.copy(fDownloads = v) } }
            SwitchRow("Trasferimento file", "Quick Share e simili.", s.fTransfers) { v -> upd { it.copy(fTransfers = v) } }
        }
        Section("MODALITÀ GIOCO") {
            ChoiceRow("Durante i giochi", listOf("Normale", "Minimo", "Nascosta"), s.gameMode) { v -> upd { it.copy(gameMode = v) } }
            Text(
                "Minimo: solo chiamate e sveglie. Nascosta: nessuna isola. Richiede il permesso «Accesso all'utilizzo» per riconoscere i giochi.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (picker) {
        AppPickerDialog(
            blocked = s.blockedPackages,
            onToggle = { pkg, allowed ->
                upd { cur -> cur.copy(blockedPackages = if (allowed) cur.blockedPackages - pkg else cur.blockedPackages + pkg) }
            },
            onDismiss = { picker = false },
        )
    }
}

// ================================================================== PERMESSI

@Composable
fun PermissionsTab() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tick++
        IslandRuntime.refreshTick.value = IslandRuntime.refreshTick.value + 1
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section("PERMESSI") {
            Perm.entries.filter { it.applicable }.forEach { p ->
                val granted = remember(tick) { Permissions.isGranted(ctx, p) }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.title + if (p.required) "  •  essenziale" else "", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(p.why, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.padding(4.dp))
                    if (granted) {
                        Icon(Icons.Rounded.CheckCircle, "Concesso", tint = Wbcw.VioletLight)
                    } else {
                        SecondaryButton("Concedi", {
                            val intent = Permissions.settingsIntent(ctx, p)
                            if (intent != null) {
                                runCatching { ctx.startActivity(intent) }.onFailure {
                                    runCatching { ctx.startActivity(Permissions.appInfoIntent(ctx)) }
                                }
                            } else launcher.launch(p.runtime)
                        })
                    }
                }
            }
        }
        Section("APK INSTALLATO FUORI DAL PLAY STORE") {
            Text(
                "Su Android 13 e successivi, per un'app installata da APK il sistema blocca «Accesso alle notifiche» " +
                    "(impostazioni con restrizioni). Se il pulsante Concedi è grigio:\n" +
                    "1. Apri Info app di WBCW Dynamic Island.\n" +
                    "2. Tocca i tre puntini in alto a destra → «Consenti impostazioni con restrizioni».\n" +
                    "3. Torna qui e concedi l'accesso alle notifiche.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecondaryButton("Apri Info app", { ctx.startActivity(Permissions.appInfoIntent(ctx)) }, Modifier.fillMaxWidth())
        }
        Section("SAMSUNG: BATTERIA") {
            Text(
                "One UI può chiudere i servizi in background. In Impostazioni → Batteria → Limiti di utilizzo in background " +
                    "togli WBCW dalle «App in stop» e aggiungila alle «App mai in stop».",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ================================================================== INFO

@Composable
fun AboutTab() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section("INFORMAZIONI") {
            Text("WBCW Dynamic Island ${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.SemiBold)
            Text(
                "Un'isola dinamica in stile iPhone per Android, ottimizzata per Samsung Galaxy A27 5G (Android 16 / One UI 8.5). " +
                    "Compatibile con Android 10 e successivi.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Section("LIMITI DI ANDROID (DETTAGLIO)") {
            val items = listOf(
                "Il foro della camera non si può disattivare né ridisegnare: la pillola nera lo copre, ma resta una finestra sopra le altre app.",
                "Sulla schermata di blocco e nelle app che bloccano gli overlay (alcune banche, DRM) la pillola può non apparire.",
                "Le onde audio sono sintetiche: Android non permette di leggere l'audio di un'altra app senza il permesso microfono.",
                "Rispondere/terminare chiamate usa le API Telecom; alcune versioni di One UI possono ignorare il comando e si usa il pulsante della notifica.",
                "Hotspot, registrazione schermo e trasferimenti vengono riconosciuti da pacchetti e parole chiave: potrebbero servire ritocchi su altre versioni di One UI.",
                "La ricarica rapida è stimata dalla corrente istantanea della batteria.",
                "Il vetro liquido reale (sfocatura dello sfondo) non è disponibile in una finestra non rettangolare: il tema «Vetro» è traslucido con bordo luminoso.",
            )
            items.forEach { Text("•  $it", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
