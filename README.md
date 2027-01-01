# HR OSC Bridge

[Deutsch](#deutsch) · [English](#english) · [Français](#français)

<p align="center">
  <img src="docs/screenshots/start.jpg" width="360" alt="Startbildschirm: An Baun? / Smoke up? / On fume un pète ?">
</p>

Beliebige Uhr mit Puls-Broadcast → beliebiges Android-Handy → OSC/UDP → VRChat. Drei Sprachen, ein Startbildschirm.

## Deutsch

Die Uhr misst die Herzfrequenz und teilt sie per Bluetooth. Die App auf dem Handy leitet sie im WLAN per OSC an den PC, zum Beispiel an einen VRChat-Avatar. Kein Account, keine Cloud.

**Geräte**

Die App ist nicht an ein Handy gebunden. Sie läuft auf jedem Android ab 8.0 mit Bluetooth LE.

Die Uhr muss den Puls über das Standard-Profil teilen (Bluetooth Heart Rate, UUID `180D`). Das ist dasselbe, was Brustgurte und viele Uhren als Puls-Broadcast oder Bluetooth-Sharing anbieten, zum Beispiel Polar, Garmin oder Wahoo. Die Huawei Watch 5 kann das, aber nur im Energiesparmodus: App-Liste → Einstellungen → Puls-Broadcast → an. Bei anderen Uhren heißt der Schalter anders. Die einzelnen Wege stehen unter Hilfe → Uhren und in docs/watches.md. Teilt die Uhr den Puls nur über ein eigenes Protokoll und nicht über `180D`, findet die App sie nicht.

**Parameter**

Der Prefix ist einstellbar, Voreinstellung `/avatar/parameters`. Die Adresse ist immer `{Prefix}/Name`. Typen sind OSC 1.0: `i` = Int32, `f` = Float32, `T`/`F` = Bool ohne Datenbyte (nicht 0/1).

| Name | Typ | Wann es rausgeht | Wert |
|---|---|---|---|
| `HR` | `i` | bei jedem neuen Puls zwischen 20 und 250, und im eingestellten Intervall, solange die Uhr hängt und HR > 0 | bpm, auf 0..255 begrenzt |
| `onesHR` | `i` | zusammen mit `HR` | Einerstelle. Bei 89 ist das 9 |
| `tensHR` | `i` | zusammen mit `HR` | Zehnerstelle. Bei 89 ist das 8 |
| `hundredsHR` | `i` | zusammen mit `HR` | Hunderterstelle. Bei 89 ist das 0 |
| `HRPercent` | `f` | zusammen mit `HR` | `(HR − MinHR) / (MaxHR − MinHR)`, sonst 0 oder 1. Standard-MaxHR ist 255, wie HRtoVRChat_OSC |
| `FullHRPercent` | `f` | zusammen mit `HR` | `2 × HRPercent − 1`, also −1 bis 1 |
| `SessionHRMin` | `i` | beim neuen Tiefstwert seit App-Start, danach im Intervall, solange der Wert > 0 | tiefste gemessene HR. 0 heißt „noch keine“ und wird nicht gesendet |
| `SessionHRMax` | `i` | wie `SessionHRMin`, für den Höchstwert | höchste gemessene HR |
| `isHRBeat` | `T`/`F` | einmal pro Schlag: `false`, dann Pause `60 / (HR - 0.2)` Sekunden, dann `true` für 100 ms | gleicher Takt wie HRtoVRChat_OSC. Nicht bei jedem Wechsel kippen |
| `isHRConnected` | `T`/`F` | true, sobald der Heart-Rate-Service der Uhr hängt; false bei Trennung. Im Intervall nur true, wenn verbunden und HR > 0 | BLE-Verbindung |
| `isHRActive` | `T`/`F` | immer im selben Moment wie `isHRConnected` | kein eigener Zustand |
| `Steps` | `i` | nur mit „Steps mitsenden“. Bei jeder Änderung und im Intervall | Schritte des Handys seit App-Start, nicht die der Uhr |
| `Battery` | `i` | nur mit „Akku mitsenden“. Bei Änderung und im Intervall | Akkustand des Handys in Prozent, nicht der der Uhr |
| `isCharging` | `T`/`F` | zusammen mit `Battery` | true, wenn das Handy am Kabel hängt |

Die Bewegung sitzt auf einem eigenen Bildschirm (Button Bewegung). Sie nutzt dieselbe IP und denselben Port, aber nicht den Avatar-Prefix. Die Anordnung wird für die linke und die rechte Hand getrennt gespeichert.

| Adresse | Typ | Wann es rausgeht | Wert |
|---|---|---|---|
| `/input/Vertical` | `f` | beim Schieben des Sticks, und 0 beim Loslassen | −1 bis 1, oben ist + |
| `/input/Horizontal` | `f` | zusammen mit `Vertical` | −1 bis 1, rechts ist + |
| `/input/LookHorizontal` | `f` | nur bei Drehen: Achse. 0 beim Loslassen | −1 bis 1 |
| `/input/Jump` | `i` | 1 solange Sprung gehalten ist, 0 beim Loslassen | Sprung |
| `/input/Run` | `i` | Toggle. Erstes Tippen sendet 1 und lässt es an, zweites Tippen sendet 0 | Rennen bleibt, bis du wieder tippst |
| `/input/ComfortLeft` | `i` | nur bei Drehen: Tasten. 1 gedrückt, 0 losgelassen | Snap links, nur VR |
| `/input/ComfortRight` | `i` | wie `ComfortLeft`, nach rechts | Snap rechts, nur VR |
| `/input/Voice` | `i` | Antippen sendet 1, 80 ms später 0 | Stummschaltung. Mit Toggle Voice an kippt der Wechsel 0→1. Solange 1 anliegt, geht Stumm über Controller oder Tastatur nicht. Ist Toggle Voice aus, gilt 0 als stumm und 1 als offen |
| `/chatbox/input` | `s` `T` `T` | beim Tippen auf Senden, Text höchstens 144 Zeichen UTF-8 | erstes T sendet sofort, zweites T spielt den Ton. Die Bools sind nur Typ-Tags, ohne Datenbyte |

Eigene Tasten senden denselben Pfad, den du einträgst. Int ist 1 gedrückt und 0 losgelassen, Float 1.0 und 0.0, Bool `T` und `F`. Toggle ist Int 1/0, bleibt aber an bis zum nächsten Tippen. Tasten blendet die festen Tasten ein oder aus. Der Stick bleibt. Die Anordnung bleibt je Hand gespeichert.

IP, Port, MinHR, MaxHR, Prefix und das Intervall (200 bis 60000 ms) stellst du in der App ein. Die Oberfläche ist Deutsch, Englisch und Französisch; die Sprache sitzt auf dem Startbildschirm. Die Parameternamen bleiben in jeder Sprache gleich.

**Einrichten**

1. Auf der Uhr den Puls per Bluetooth teilen. Bei der Huawei Watch 5: App-Liste → Einstellungen → Puls-Broadcast → an, und nur im Energiesparmodus. Andere Uhren: deren eigener Schalter für Puls-Broadcast oder Bluetooth-Sharing.
2. In der App die IP des PCs eintragen. In VRChat muss OSC an sein, Port 9000.
3. Suchen, das Gerät wählen, Start.

Messwerte bleiben im lokalen Netz. Die App hat keinen Account und spricht keinen Server an. Der Stummel unten ist freiwillig: Er öffnet PayPal im Browser, 5 € sind nur vorausgefüllt und lassen sich ändern. Kein Medizinprodukt.

## English

The watch measures your heart rate and shares it over Bluetooth. The phone app forwards it over the LAN as OSC, for example into a VRChat avatar. No account, no cloud.

**Devices**

The app is not tied to one phone. It runs on any Android 8.0 or newer with Bluetooth LE.

The watch has to share heart rate over the standard profile (Bluetooth Heart Rate, UUID `180D`). That is the same broadcast chest straps and many watches offer, for example Polar, Garmin or Wahoo. A Huawei Watch 5 can do it, but only in power-saving mode: App list → Settings → Heart rate broadcast → on. On other watches the switch has another name. The steps are under Help → Watches and in docs/watches.md. If a watch shares heart rate only through its own protocol and not through `180D`, the app will not see it.

The parameter names, OSC types and the moment each one is sent are in the table above. They are not translated. Movement is a separate screen. It uses the same IP and port, not the avatar prefix. Left-hand and right-hand layouts are stored apart. You can change the prefix, the PC's IP, the port, min, max and the interval (200 to 60000 ms). Steps and battery are the phone's, and each can be turned off. The app is German, English and French; pick the language on the start screen.

**Setup**

1. On the watch, share heart rate over Bluetooth. On a Huawei Watch 5: App list → Settings → Heart rate broadcast → on, and only in power-saving mode. Other watches: their own heart-rate broadcast or Bluetooth-sharing switch.
2. Enter the PC's IP in the app. VRChat needs OSC enabled, port 9000.
3. Search, pick the device, start.

Readings stay on the local network. The app has no account and talks to no server. The stub at the bottom is optional: it opens PayPal in the browser with 5 € filled in, and you can change the amount. Not a medical device.

## Français

La montre mesure la fréquence cardiaque et la partage en Bluetooth. L'appli du téléphone la transmet en OSC sur le réseau local, par exemple vers un avatar VRChat. Pas de compte, pas de cloud.

**Appareils**

L'appli n'est pas liée à un téléphone. Elle tourne sur tout Android 8.0 ou plus récent avec Bluetooth LE.

La montre doit partager le pouls via le profil standard (Bluetooth Heart Rate, UUID `180D`). C'est la même diffusion que proposent les ceintures pectorales et beaucoup de montres, par exemple Polar, Garmin ou Wahoo. La Huawei Watch 5 le peut, mais seulement en mode économie d'énergie : liste des applis → réglages → diffusion du pouls → activée. Sur les autres montres, l'interrupteur porte un autre nom. Les étapes sont sous Aide → Montres et dans docs/watches.md. Si une montre ne partage le pouls que par son propre protocole et pas via `180D`, l'appli ne la voit pas.

Les noms, les types OSC et le moment d'envoi sont dans le tableau plus haut. Ils ne sont pas traduits. Le mouvement est un écran à part. Il utilise la même IP et le même port, pas le préfixe avatar. La disposition de la main gauche et de la main droite est enregistrée séparément. Préfixe, IP du PC, port, min, max et intervalle (200 à 60000 ms) se règlent dans l'appli. Les pas et la batterie sont ceux du téléphone, et chacun peut être coupé. L'appli est en allemand, anglais et français ; la langue se choisit à l'écran de démarrage.

**Mise en route**

1. Sur la montre, partager le pouls en Bluetooth. Sur une Huawei Watch 5 : liste des applis → réglages → diffusion du pouls → activée, et seulement en mode économie d'énergie. Autres montres : leur propre interrupteur de diffusion ou de partage Bluetooth.
2. Entrer l'IP du PC dans l'appli. Dans VRChat, OSC doit être activé, port 9000.
3. Chercher, choisir l'appareil, démarrer.

Les mesures restent sur le réseau local. L'appli n'a pas de compte et ne contacte aucun serveur. Le mégot en bas est facultatif : il ouvre PayPal dans le navigateur, 5 € sont seulement préremplis et peuvent être modifiés. Ce n'est pas un dispositif médical.

## Bauen / Build

JDK 17 und ein Android-SDK. In `android/local.properties` gehört `sdk.dir`. Gradle 8.7. Debug:

```
cd android
gradle assembleDebug
```

Die APK liegt danach unter `android/app/build/outputs/apk/debug/`. Eine Release-Signatur bleibt lokal: `android/key.properties` nach `key.properties.example`, plus die Keystore-Datei. Beides ist nicht in diesem Repo. Das Android-SDK und Gradle liegen ebenfalls nicht bei.

Die Watch-App (HarmonyOS) liegt unter `watchapp/`. Zum Packen braucht es die DevEco-CLI, die hier nicht mitgeliefert wird.
