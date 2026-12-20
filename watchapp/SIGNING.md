# Signierung der Watch-HAP (Huawei Watch 5)

Die gebaute `entry-default-unsigned.hap` ist **unsigniert** und lässt sich so
nicht auf der Uhr installieren. Für Test + AppGallery-Store braucht es einen
kostenlosen Huawei-Entwickler-Account.

## 1. Debug-Zertifikat + Profil erzeugen

1. https://developer.huawei.com → Account (Huawei ID) → "Entwickler" werden
2. AppGallery Connect → **Users and permissions** → UDID der Watch 5 eintragen
   (UDID: Uhr an Handy gekoppelt, in der Huawei Health App unter
   Geräte → mehr → Gerätinfo, oder per `hdc shell bm get -u`)
3. AppGallery Connect → **证书、APP ID和签名** (Zertifikate/APP IDs):
   - **Debug-Zertifikat** erzeugen ( CSR nicht nötig, der Browser generiert alles)
   - **APP ID** anlegen: Bundle Name `com.kulimuh666.hroscc.watch`
   - **Profil (Debug)** erzeugen: APP ID + Zertifikat + UDID der Watch
4. Daraus resultieren drei Dateien:
   - `*.cer` (Zertifikat)
   - `*.p7b` (Profil)
   - `*.p12` (Keystore, inkl. Passwort) + Keyalias/Keypassword

## 2. HAP signieren (SDK-Tool im CLT-Paket)

```
java -jar <CLT>/sdk/default/openharmony/toolchains/lib/hap-sign-tool.jar sign-app \
  -mode local \
  -keyAlias "debugKey" -keyPwd "***" \
  -keystoreFile "debug.p12" -keystorePwd "***" \
  -appCertFile "debug.cer" \
  -profileFile "debug.p7b" \
  -inFile entry-default-unsigned.hap \
  -outFile entry-default-signed.hap \
  -signAlg "SHA256withECDSA"
```

(Falls `hap-sign-tool.jar` fehlt: liegt im DevEco-Studio-Paket unter
`sdk/default/openharmony/toolchains/lib/` — im CLT-ZIP ist nur das
Sign-Tool ohne GUI dabei; alternativ `hstack`/CLI-Signierung.)

## 3. Auf die Uhr installieren

```
hdc install entry-default-signed.hap
```
(Uhr per WLAN/USB mit dem PC verbinden, Developer-Mode + "Allow via WLAN
debugging" auf der Uhr.)

## 4. AppGallery-Store

AppGallery Connect → **My apps** → App anlegen (Bundle `com.kulimuh666.hroscc.watch`,
Gerätetyp **Wearables/Smart Wearable**) → Release-HAP (signiert mit
Release-Zertifikat) hochladen → Review. Hinweis: Heart-Rate-Sensor-Listing
in der App-Beschreibung truthful halten (Sensorzugriff ohne User-Permission
bei HarmonyOS Wearables).