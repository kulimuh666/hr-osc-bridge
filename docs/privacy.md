# Datenschutzerklärung / Privacy policy / Politique de confidentialité

HR OSC Bridge (`com.kulim.hroscc`) · 22. Dezember 2026 · kulimuh666

## Deutsch

Diese App ist eine Brücke. Sie liest die Herzfrequenz von einer Uhr oder einem anderen Bluetooth-Gerät und schickt sie per OSC/UDP an die Adresse, die du selbst einträgst. Der Entwickler betreibt dafür keinen Server und bekommt diese Daten nicht.

### Was die App verarbeitet

- Herzfrequenz des Bluetooth-Geräts, das du verbindest (Profil Heart Rate, UUID 180D), plus Verbindungsstatus.
- Optional die Schritte des Handys seit dem App-Start, wenn du „Steps“ einschaltest.
- Optional den Akkustand des Handys und ob es lädt, wenn du „Battery“ einschaltest.

Diese Werte gehen nur an die IP und den Port, die du in der App einträgst, im lokalen Netz. Sie werden nicht an den Entwickler, nicht an einen Analysedienst und nicht an einen Werbedienst gesendet.

### Was auf dem Handy bleibt

- Deine Einstellungen: Ziel-IP, Port, Min-/Max-Herzfrequenz, OSC-Prefix, Aktualisierungsrate, ob Schritte und Akku gesendet werden, die zuletzt gewählte Geräteadresse, die gewählte Sprache.
- Eine lokale Logdatei (`hroscc.log`) im privaten Speicher der App. Darin stehen Zeitstempel und Statuszeilen. Die können Herzfrequenzwerte und die Geräteadresse enthalten. Die Datei verlässt das Handy nicht.

Beides liegt nur auf deinem Gerät. Wenn du die Android-Sicherung nutzt, kann dein eigenes Backup diese Daten enthalten. Der Entwickler hat darauf keinen Zugriff. Deinstallieren löscht Einstellungen und Logdatei vom Gerät.

### Berechtigungen

- Bluetooth: Gerät suchen und die Herzfrequenz lesen.
- Standort, nur Android 8 bis 11: Android verlangt das für die Bluetooth-Suche. Die App ermittelt damit nicht, wo du bist. Ab Android 12 wird sie nicht mehr angefordert.
- Benachrichtigungen und Vordergrunddienst: die Verbindung bleibt aktiv, wenn das Display aus ist.
- Internet: OSC/UDP an deine eingetragene Adresse, und um die PayPal-Seite im Browser zu öffnen.

### PayPal

Der Tipp-Button öffnet [paypal.me/kulimuh666/5EUR](https://paypal.me/kulimuh666/5EUR) im Browser. Ab dann gilt die Datenschutzerklärung von PayPal. Die App sieht keine Zahlungsdaten.

### Was wir nicht tun

Kein Konto, keine Werbung, kein Tracking, kein Verkauf von Daten. Die App ist kein Medizinprodukt und kein Diagnosegerät.

### Kontakt

[github.com/kulimuh666/hr-osc-bridge](https://github.com/kulimuh666/hr-osc-bridge/issues)

## English

This app is a bridge. It reads the heart rate from a watch or another Bluetooth device and sends it by OSC/UDP to the address you enter. The developer runs no server for this and does not receive the data.

### What the app handles

- Heart rate of the Bluetooth device you connect (Heart Rate profile, UUID 180D), plus connection status.
- Optionally the phone’s step count since the app was started, if you turn Steps on.
- Optionally the phone’s battery level and charging state, if you turn Battery on.

Those values go only to the IP address and port you enter in the app, on the local network. They are not sent to the developer, to an analytics service, or to an ad service.

### What stays on the phone

- Your settings: target IP, port, min/max heart rate, OSC prefix, update rate, whether steps and battery are sent, the last chosen device address, and the chosen language.
- A local log file (`hroscc.log`) in the app’s private storage. It holds timestamps and status lines, which can include heart-rate values and the device address. The file never leaves the phone.

Both stay on your device. If you use Android backup, your own backup may include them. The developer cannot read that backup. Uninstalling the app deletes the settings and the log from the device.

### Permissions

- Bluetooth: find the device and read the heart rate.
- Location, Android 8 through 11 only: Android requires it for a Bluetooth scan. The app does not use it to find where you are. It is not requested on Android 12 or newer.
- Notifications and a foreground service: keep the connection while the screen is off.
- Internet: OSC/UDP to the address you entered, and to open the PayPal page in the browser.

### PayPal

The tip button opens [paypal.me/kulimuh666/5EUR](https://paypal.me/kulimuh666/5EUR) in the browser. From there, PayPal’s own privacy policy applies. The app never sees payment data.

### What we do not do

No account, no ads, no tracking, no sale of data. The app is not a medical device and not a diagnostic tool.

### Contact

[github.com/kulimuh666/hr-osc-bridge](https://github.com/kulimuh666/hr-osc-bridge/issues)

## Français

Cette application est un pont. Elle lit la fréquence cardiaque d’une montre ou d’un autre appareil Bluetooth et l’envoie en OSC/UDP à l’adresse que vous saisissez. Le développeur n’exploite aucun serveur pour cela et ne reçoit pas ces données.

### Ce que l’application traite

- La fréquence cardiaque de l’appareil Bluetooth que vous connectez (profil Heart Rate, UUID 180D), et l’état de la connexion.
- En option, les pas du téléphone depuis le lancement, si vous activez Steps.
- En option, le niveau de batterie du téléphone et l’état de charge, si vous activez Battery.

Ces valeurs ne partent que vers l’adresse IP et le port que vous saisissez, sur le réseau local. Elles ne sont envoyées ni au développeur, ni à un service d’analyse, ni à un service publicitaire.

### Ce qui reste sur le téléphone

- Vos réglages : IP cible, port, fréquence cardiaque min/max, préfixe OSC, fréquence de mise à jour, envoi des pas et de la batterie, dernière adresse d’appareil choisie, langue choisie.
- Un journal local (`hroscc.log`) dans le stockage privé de l’application. Il contient des horodatages et des lignes d’état, qui peuvent inclure des valeurs de fréquence cardiaque et l’adresse de l’appareil. Ce fichier ne quitte pas le téléphone.

Tout cela reste sur votre appareil. Si vous utilisez la sauvegarde Android, votre propre sauvegarde peut les contenir. Le développeur n’y a pas accès. Désinstaller l’application supprime les réglages et le journal de l’appareil.

### Autorisations

- Bluetooth : trouver l’appareil et lire la fréquence cardiaque.
- Localisation, uniquement d’Android 8 à 11 : Android l’exige pour la recherche Bluetooth. L’application ne s’en sert pas pour savoir où vous êtes. Elle n’est plus demandée à partir d’Android 12.
- Notifications et service de premier plan : garder la connexion quand l’écran est éteint.
- Internet : OSC/UDP vers l’adresse saisie, et ouvrir la page PayPal dans le navigateur.

### PayPal

Le bouton pourboire ouvre [paypal.me/kulimuh666/5EUR](https://paypal.me/kulimuh666/5EUR) dans le navigateur. Ensuite, la politique de PayPal s’applique. L’application ne voit aucune donnée de paiement.

### Ce que nous ne faisons pas

Pas de compte, pas de publicité, pas de suivi, pas de vente de données. L’application n’est pas un dispositif médical et ne sert pas au diagnostic.

### Contact

[github.com/kulimuh666/hr-osc-bridge](https://github.com/kulimuh666/hr-osc-bridge/issues)
