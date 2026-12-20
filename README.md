# HR OSC Bridge

[Deutsch](#deutsch) · [English](#english) · [Français](#français)

<p align="center">
  <img src="docs/screenshots/start.jpg" width="360" alt="Startbildschirm: An Baun? / Smoke up? / On fume un pète ?">
</p>

Huawei Watch 5 → Handy → OSC/UDP → VRChat. Drei Sprachen, ein Startbildschirm.

## Deutsch

Die Uhr misst die Herzfrequenz. Die App auf dem Honor-Handy leitet sie im WLAN per OSC an den PC, zum Beispiel an einen VRChat-Avatar. Kein Account, keine Cloud.

**Parameter**

Der Prefix ist einstellbar, Voreinstellung `/avatar/parameters`. Die Adresse ist immer `{Prefix}/Name`. Typen sind OSC 1.0: `i` = Int32, `f` = Float32, `T`/`F` = Bool ohne Datenbyte (nicht 0/1).

| Name | Typ | Wann es rausgeht | Wert |
|---|---|---|---|
| `HR` | `i` | bei jedem neuen Puls zwischen 20 und 250, und im eingestellten Intervall, solange die Uhr hängt und HR > 0 | Schläge pro Minute |
| `HRPercent` | `f` | zusammen mit `HR` | `(HR − MinHR) / (MaxHR − MinHR)`, auf 0 bis 1 begrenzt. MinHR und MaxHR sind die Felder in der App |
| `FullHRPercent` | `f` | zusammen mit `HR` | `2 × HRPercent − 1`, also −1 bis 1 |
| `HRMin` | `i` | beim neuen Tiefstwert seit App-Start, danach im Intervall, solange der Wert > 0 | tiefste gemessene HR. 0 heißt „noch keine“ und wird nicht gesendet |
| `HRMax` | `i` | wie `HRMin`, für den Höchstwert | höchste gemessene HR |
| `isHRBeat` | `T`/`F` | kippt, sobald eine Schlagperiode um ist: `60000 / HR` ms, bei HR ≤ 30 jede Sekunde | Herzschlag-Takt. Wechselt nur zwischen true und false |
| `isHRConnected` | `T`/`F` | true, sobald der Heart-Rate-Service der Uhr hängt; false bei Trennung. Im Intervall nur true, wenn verbunden und HR > 0 | BLE-Verbindung |
| `isHRActive` | `T`/`F` | immer im selben Moment wie `isHRConnected` | kein eigener Zustand |
| `Steps` | `i` | nur mit „Steps mitsenden“. Bei jeder Änderung und im Intervall | Schritte des Handys seit App-Start, nicht die der Uhr |
| `Battery` | `i` | nur mit „Akku mitsenden“. Bei Änderung und im Intervall | Akkustand des Handys in Prozent, nicht der der Uhr |
| `isCharging` | `T`/`F` | zusammen mit `Battery` | true, wenn das Handy am Kabel hängt |

IP, Port, MinHR, MaxHR, Prefix und das Intervall (200 bis 60000 ms) stellst du in der App ein. Die Oberfläche ist Deutsch, Englisch und Französisch; die Sprache sitzt auf dem Startbildschirm. Die Parameternamen bleiben in jeder Sprache gleich.

**Einrichten**

1. Auf der Uhr: App-Liste → Einstellungen → Puls-Broadcast → an. Das geht nur im Energiesparmodus.
2. In der App die IP des PCs eintragen. In VRChat muss OSC an sein, Port 9000.
3. Suchen, die Uhr wählen, Start.

Messwerte bleiben im lokalen Netz. Die App hat keinen Account und spricht keinen Server an. Der Stummel unten ist freiwillig: Er öffnet PayPal im Browser, 5 € sind nur vorausgefüllt und lassen sich ändern. Kein Medizinprodukt.

## English

The watch measures your heart rate. The phone app forwards it over the LAN as OSC, for example into a VRChat avatar. No account, no cloud.

The parameter names, OSC types and the moment each one is sent are in the table above. They are not translated. You can change the prefix, the PC's IP, the port, min, max and the interval (200 to 60000 ms). Steps and battery are the phone's, and each can be turned off. The app is German, English and French; pick the language on the start screen.

**Setup**

1. On the watch: App list → Settings → Heart rate broadcast → on. Power-saving mode only.
2. Enter the PC's IP in the app. VRChat needs OSC enabled, port 9000.
3. Search, pick the watch, start.

Readings stay on the local network. The app has no account and talks to no server. The stub at the bottom is optional: it opens PayPal in the browser with 5 € filled in, and you can change the amount. Not a medical device.

## Français

La montre mesure la fréquence cardiaque. L'appli du téléphone la transmet en OSC sur le réseau local, par exemple vers un avatar VRChat. Pas de compte, pas de cloud.

Les noms, les types OSC et le moment d'envoi sont dans le tableau plus haut. Ils ne sont pas traduits. Préfixe, IP du PC, port, min, max et intervalle (200 à 60000 ms) se règlent dans l'appli. Les pas et la batterie sont ceux du téléphone, et chacun peut être coupé. L'appli est en allemand, anglais et français ; la langue se choisit à l'écran de démarrage.

**Mise en route**

1. Sur la montre : liste des applis → réglages → diffusion du pouls → activée. Uniquement en mode économie d'énergie.
2. Entrer l'IP du PC dans l'appli. Dans VRChat, OSC doit être activé, port 9000.
3. Chercher, choisir la montre, démarrer.

Les mesures restent sur le réseau local. L'appli n'a pas de compte et ne contacte aucun serveur. Le mégot en bas est facultatif : il ouvre PayPal dans le navigateur, 5 € sont seulement préremplis et peuvent être modifiés. Ce n'est pas un dispositif médical.

## Bauen / Build

JDK 17 und ein Android-SDK. In `android/local.properties` gehört `sdk.dir`. Gradle 8.7. Debug:

```
cd android
gradle assembleDebug
```

Die APK liegt danach unter `android/app/build/outputs/apk/debug/`. Eine Release-Signatur bleibt lokal: `android/key.properties` nach `key.properties.example`, plus die Keystore-Datei. Beides ist nicht in diesem Repo. Das Android-SDK und Gradle liegen ebenfalls nicht bei.

Die Watch-App (HarmonyOS) liegt unter `watchapp/`. Zum Packen braucht es die DevEco-CLI, die hier nicht mitgeliefert wird.
