# HR OSC Bridge by kulimuh666 — Store Listing (DE + EN + FR)

---

## 🇩🇪 Deutsch

### Kurzbeschreibung (max. 80 Zeichen)
Herzfrequenz von der Watch nach VRChat – in Echtzeit per OSC/UDP.

### Vollbeschreibung (max. 4000 Zeichen)
HR OSC Bridge sendet deine Herzfrequenz von der Uhr (oder jedem BLE-Fitnessgerät) in Echtzeit per OSC/UDP an VRChat oder jeden anderen OSC-Empfänger.

**Funktionen**
- Herzfrequenz von jedem Gerät, das den Puls über Bluetooth Heart Rate teilt (UUID 180D): Huawei Watch 5 (nur im Energiesparmodus), Polar, Garmin, Wahoo und andere Uhren mit Puls-Broadcast
- Läuft auf jedem Android ab 8.0 mit Bluetooth LE, nicht an ein Handy gebunden
- OSC 1.0, Prefix einstellbar (Standard /avatar/parameters): HR (int, bpm), HRPercent (float, 0..1 aus MinHR/MaxHR), FullHRPercent (float, −1..1), SessionHRMin/SessionHRMax (int, Extremwerte seit App-Start, 0 wird gesendet, auch bevor etwas gemessen wurde), isHRBeat (bool T/F, kippt jede Schlagperiode), isHRConnected und isHRActive (bool, immer zusammen)
- Bewegung auf einem eigenen Bildschirm, eine Hand. Anordnung für linke und rechte Hand getrennt gespeichert. Dieselbe IP und derselbe Port, nicht der Avatar-Prefix. /input/Vertical und /input/Horizontal (float −1..1, 0 beim Loslassen), /input/LookHorizontal (float, nur bei Drehen: Achse), /input/Jump, /input/Run, /input/ComfortLeft, /input/ComfortRight (int 1 gehalten, 0 losgelassen; Comfort nur in VR). /input/Voice (int 1, 80 ms später 0). /chatbox/input (Text UTF-8 bis 144 Zeichen, sofort senden, Ton an). Eigene Tasten: Pfad plus Int, Float, Bool oder Toggle. /input/Run ist ein Toggle.
- Optional: Steps (int, Schritte des Handys seit App-Start), Battery (int, Akku des Handys in Prozent), isCharging (bool)
- Min/Max-Herzfrequenz der Session (0 wird gesendet, bevor etwas gemessen wurde)
- Einstellbare Update-Rate, Ziel-IP, Port und OSC-Prefix
- Oberfläche auf Deutsch, Englisch und Französisch (Sprache auf dem Startbildschirm)
- Kein Internet nötig, keine Datenerhebung, keine Werbung

**Setup in 3 Schritten**
1. Puls-Broadcast auf der Uhr aktivieren (Watch 5: Energiesparmodus erforderlich)
2. Ziel-IP des PCs mit dem OSC-Receiver (z. B. VRChat) in der App eintragen
3. START drücken – fertig!

**Voraussetzungen**
- Android 8.0+
- Uhr bzw. Herzfrequenzgerät mit BLE-Heart-Rate-Profil
- WLAN: Handy und Empfänger im selben Netz

**Datenschutz**
Die App braucht neben Bluetooth nur das lokale Netzwerk. Es werden keine Daten gesammelt und nichts verlässt dein Netzwerk. Der optionale Tipp-Button öffnet PayPal im Browser.

---

## 🇫🇷 Français

### Description courte (80 caractères max.)
Fréquence cardiaque de la montre vers VRChat, en OSC/UDP.

### Description complète
HR OSC Bridge envoie la fréquence cardiaque de la montre (ou de tout appareil BLE) en OSC/UDP vers VRChat ou un autre récepteur OSC.

**Fonctions**
- Fréquence cardiaque de tout appareil qui la partage via Bluetooth Heart Rate (UUID 180D) : Huawei Watch 5 (uniquement en mode économie d'énergie), Polar, Garmin, Wahoo et autres montres avec diffusion du pouls
- Tourne sur tout Android 8.0 ou plus récent avec Bluetooth LE, pas liée à un téléphone
- OSC 1.0, préfixe réglable (par défaut /avatar/parameters) : HR (int, bpm), HRPercent (float, 0..1 selon MinHR/MaxHR), FullHRPercent (float, −1..1), SessionHRMin/SessionHRMax (int, extrêmes depuis le lancement, 0 est envoyé, même avant une mesure), isHRBeat (bool T/F, bascule à chaque période), isHRConnected et isHRActive (bool, toujours ensemble)
- Mouvement sur un écran à part, une seule main. Disposition enregistrée séparément pour la main gauche et la main droite. Même IP et même port, pas le préfixe avatar. /input/Vertical et /input/Horizontal (float −1..1, 0 au relâchement), /input/LookHorizontal (float, seulement Tourner : axe), /input/Jump, /input/Run, /input/ComfortLeft, /input/ComfortRight (int 1 tenu, 0 relâché ; Comfort seulement en VR). /input/Voice (int 1, puis 0 après 80 ms). /chatbox/input (texte UTF-8, 144 caractères, envoi immédiat, son activé). Touches perso : chemin plus Int, Float ou Bool.
- En option : Steps (int, pas du téléphone depuis le lancement), Battery (int, batterie du téléphone en %), isCharging (bool)
- Fréquence, IP, port et préfixe OSC réglables
- Interface en allemand, anglais et français (choix à l'écran de démarrage)
- Pas de compte, pas de pub

**Trois étapes**
1. Activer la diffusion du pouls sur la montre (Watch 5 : mode économie d'énergie)
2. Entrer l'IP du PC qui reçoit l'OSC (par ex. VRChat)
3. Appuyer sur START

**Prérequis**
- Android 8.0+
- Montre ou capteur avec le profil BLE Heart Rate
- Wi-Fi : téléphone et récepteur sur le même réseau

**Confidentialité**
L'appli n'a besoin que du Bluetooth et du réseau local. Rien n'est collecté et rien ne quitte le réseau. Le bouton pourboire, facultatif, ouvre PayPal dans le navigateur.

---

## 🇬🇧 English

### Short description (max. 80 chars)
Heart rate from your watch to VRChat in real time via OSC/UDP.

### Full description (max. 4000 chars)
HR OSC Bridge sends your heart rate from your watch (or any BLE fitness device) to VRChat or any other OSC receiver in real time via OSC/UDP.

**Features**
- Heart rate from any device that shares it over Bluetooth Heart Rate (UUID 180D): Huawei Watch 5 (power-saving mode only), Polar, Garmin, Wahoo and other watches with heart-rate broadcast
- Runs on any Android 8.0 or newer with Bluetooth LE, not tied to one phone
- OSC 1.0, configurable prefix (default /avatar/parameters): HR (int, bpm), HRPercent (float, 0..1 from MinHR/MaxHR), FullHRPercent (float, −1..1), SessionHRMin/SessionHRMax (int, extremes since app start, 0 is sent, even before anything is measured), isHRBeat (bool T/F, flips every beat period), isHRConnected and isHRActive (bool, always sent together)
- Movement on its own screen, one hand. Left-hand and right-hand layouts are stored apart. Same IP and port, not the avatar prefix. /input/Vertical and /input/Horizontal (float −1..1, 0 on release), /input/LookHorizontal (float, only with Turn: axis), /input/Jump, /input/Run, /input/ComfortLeft, /input/ComfortRight (int 1 while held, 0 on release; Comfort is VR only). /input/Voice (int 1, then 0 after 80 ms). /chatbox/input (UTF-8 text up to 144 characters, sent immediately, sound on). Custom buttons: path plus Int, Float or Bool.
- Optional: Steps (int, phone steps since app start), Battery (int, phone battery percent), isCharging (bool)
- Session min/max heart rate (0 is sent before anything is measured)
- Configurable update rate, target IP, port and OSC prefix
- Interface in German, English and French (chosen on the start screen)
- No internet required, no data collection, no ads

**Setup in 3 steps**
1. Enable the heart rate broadcast on your watch (Watch 5: power saving mode required)
2. Enter the target IP of the PC running the OSC receiver (e.g. VRChat) in the app
3. Press START – done!

**Requirements**
- Android 8.0+
- Watch or heart rate device with BLE Heart Rate profile
- Wi-Fi: phone and receiver on the same network

**Privacy**
The app needs Bluetooth and the local network only. No data is collected and nothing leaves your network. The optional tip button opens PayPal in the browser.