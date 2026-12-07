# WBCW Dynamic Island

Un'isola dinamica in stile iPhone per Android, in Kotlin + Jetpack Compose, ottimizzata per il **Samsung Galaxy A27 5G** (6,7" FHD+ AMOLED 120 Hz, foro camera frontale, Android 16 / One UI 8.5). Compatibile con Android 10 (API 29) e successivi.

> Stato: il codice è completo, ma **non è stato compilato né provato su un dispositivo** nell'ambiente in cui è stato scritto (nessun Android SDK né rete). Alla prima compilazione potrebbero esserci piccoli errori da correggere: vedi «Primo avvio» sotto.

## Compilare l'APK

### Opzione A: Android Studio (consigliata)
1. Installa Android Studio (Ladybug o successivo) con JDK 17.
2. `File → Open` e scegli questa cartella. Android Studio scarica da solo SDK 35 e Gradle.
3. Collega il telefono (Opzioni sviluppatore → Debug USB) e premi **Run**, oppure `Build → Build APK(s)`.
4. L'APK si trova in `app/build/outputs/apk/debug/app-debug.apk`.

### Opzione B: riga di comando
```bash
# serve un Android SDK (platform 35, build-tools) e JDK 17
export ANDROID_HOME=/percorso/Android/Sdk      # oppure crea local.properties (vedi local.properties.example)
./gradlew assembleDebug                        # APK debug
./gradlew assembleRelease                      # APK release (R8), firmato con la chiave debug
```

### Opzione C: GitHub Actions (senza installare nulla)
Carica la cartella in un repository GitHub: il workflow `.github/workflows/build-apk.yml` compila l'APK; lo scarichi da *Actions → Build APK → Artifacts*.

## Installare sul Galaxy A27
1. Copia l'APK sul telefono e aprilo (consenti l'installazione da questa fonte).
2. Apri **WBCW Dynamic Island** → scheda **Permessi** e concedi, in quest'ordine:
   - **Mostra sopra altre app** (essenziale).
   - **Accesso alle notifiche** (essenziale per notifiche, musica, navigazione, download, timer Orologio).
     Se il pulsante è grigio (Android 13+, APK fuori dal Play Store): *Info app → ⋮ → Consenti impostazioni con restrizioni*, poi riprova.
   - Facoltativi: Telefono (chiamate), Calendario, Bluetooth, notifiche, Accesso all'utilizzo (modalità gioco), esclusione dall'ottimizzazione batteria.
3. Samsung: *Impostazioni → Batteria → Limiti di utilizzo in background* → aggiungi l'app tra le **«App mai in stop»**.
4. Torna alla Home e attiva l'interruttore **ON**.

## Primo avvio: calibrare il foro della camera
Samsung non pubblica la posizione esatta del foro del A27, quindi i valori del preset sono stime. Home → **Applica preset Galaxy A27**, poi attiva **Modalità calibrazione** (bordo viola + mirino) e regola in *Stile*: larghezza/altezza compatta, spazio centrale e posizione verticale/orizzontale fino a coprire il foro. La pillola dell'anteprima è disegnata in dp reali, quindi corrisponde a quella sul telefono.

## Funzioni e come sono implementate
| Funzione | API Android usate |
|---|---|
| Musica (Spotify, YouTube Music, ogni player) con copertina, barra, play/pausa/prec/succ, seek | `MediaSessionManager` + `NotificationListenerService` (richiesto da Android per vedere le sessioni altrui) |
| Chiamate: in arrivo/in corso, timer, rispondi/termina, stato microfono | `TelephonyCallback` / `PhoneStateListener`, `TelecomManager.acceptRingingCall/endCall`; nome e foto dalla notifica del dialer |
| Timer, countdown, cronometro | timer interno (`SystemClock.elapsedRealtime`) + mirror del cronometro delle notifiche dell'app Orologio |
| Ricarica, percentuale, ricarica rapida, avviso batteria carica | `BroadcastReceiver` `ACTION_BATTERY_CHANGED`, `BATTERY_PROPERTY_CURRENT_NOW` |
| Notifiche con icona, mittente, anteprima, apri app, filtro per app | `NotificationListenerService`, `PendingIntent` della notifica |
| Navigazione, download, trasferimenti, registrazione schermo/audio, hotspot, sveglie | notifiche in corso (progress, chronometer, categoria), `AudioRecordingCallback`, broadcast AP |
| Silenzioso, Bluetooth, Wi-Fi | `RINGER_MODE_CHANGED`, `ACL_CONNECTED/DISCONNECTED`, `WIFI_STATE_CHANGED`, `NetworkCallback` |
| Calendario | `CalendarContract.Instances` (ogni minuto, solo a schermo acceso) |
| Overlay | `TYPE_APPLICATION_OVERLAY` con `SYSTEM_ALERT_WINDOW`, servizio in primo piano `specialUse` |

Gesture: tap espande · doppio tap apre l'app collegata · pressione lunga mostra controlli extra · scorri su chiude · scorri di lato cambia attività.
Animazioni: molle (spring) per larghezza/altezza/raggio, effetto liquido (squash & stretch conservando il volume), blur nelle transizioni (Android 12+), rimbalzo, velocità e stile regolabili.

## Limiti reali rispetto all'iPhone (spiegazione onesta)
- **Il foro della camera resta**: Android non permette di disegnarci dentro; la pillola nera lo copre e sembra un'isola, ma è una finestra overlay.
- **Schermata di blocco / app che bloccano gli overlay** (alcune app bancarie, contenuti DRM): l'isola può non comparire.
- **Onde audio sintetiche**: Android non consente di leggere l'audio di un'altra app senza il permesso microfono. Le barre si muovono quando la musica è in riproduzione.
- **Rispondere/terminare chiamate**: usa l'API Telecom; se One UI la ignora, si usa il pulsante della notifica del dialer.
- **Riconoscimento di hotspot, registrazione schermo, trasferimenti**: basato su pacchetti e parole chiave delle notifiche; può richiedere ritocchi in `NotificationRouter.kt` su altre versioni di One UI.
- **Ricarica rapida**: stimata dalla corrente istantanea (soglia 1800 mA in `BatteryMonitor.kt`).
- **Liquid Glass reale** (sfocatura dello sfondo dietro la pillola) non è possibile in una finestra non rettangolare: il tema «Vetro» è nero traslucido con bordo luminoso.
- **Timer interno**: finché il servizio è attivo suona e vibra a fine tempo, ma non sostituisce le sveglie dell'app Orologio.
- **Prestazioni**: con l'isola OFF il servizio non gira. Con l'isola ON ogni monitor viene avviato solo se la sua funzione è attiva; i timer di aggiornamento (musica, timer, calendario) girano solo con lo schermo acceso e contenuto visibile.

## Struttura del progetto
```
app/src/main/java/com/wbcw/dynamicisland/
  core/        modelli, IslandHub (stato centrale delle attività), stato UI
  data/        IslandSettings (tutte le impostazioni) + SettingsRepository
  monitor/     un monitor per funzione (batteria, media, chiamate, rete, calendario, timer…)
  service/     IslandOverlayService (overlay), listener notifiche, router, azioni, boot
  ui/island/   IslandHost (morphing, gesture), contenuti compatti/espansi, widget, spring
  ui/dashboard dashboard: anteprima live, Home, Stile, Animazioni, Funzioni, Permessi, Info
  util/        permessi, bitmap, canali di notifica
```
Per aggiungere una nuova attività: crea un `Monitor` che pubblica un `IslandActivity` su `IslandHub`, aggiungi il caso in `IslandContents.kt` e registralo in `MonitorManager`.

## Se la prima compilazione dà errori
Copia l'errore di Gradle (le righe `e: file.kt:riga`) e inviali: sono quasi sempre correzioni di una riga (import o firma).
