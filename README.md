<p align="center"><img src="docs/logo.png" width="420" alt="E-COMMS"></p>

**English** · [Español](README.es.md)

The phone side of [ecomms](https://github.com/oscargull/ecomms), for whoever runs a store in it. You log in, point the camera at a barcode and the product goes into your inventory. No typing involved.

<p align="center">
  <img src="docs/login.png" width="250" alt="Login screen">
  <img src="docs/store.png" width="250" alt="Home screen: the name of the store and a map with it in the middle">
  <img src="docs/scanner.jpg" width="250" alt="Scanner reading the barcode of a tin of Nesquik">
</p>

## What it does

- **Login** with your ecomms account. The session stays on the phone.
- **Your store**, with its name, its address and a small map. The map doesn't move: it is there so you can see which store you are stocking.
- **Scanner**, with the rear camera. It reads the usual shop barcodes, plus QR and Data Matrix.
- **Push notifications** through Firebase. The ecomms backend publishes them to Redis and an n8n flow sends them on to Firebase.
- **Supabase** as a database hosted in the cloud, so the app can work without depending on a server at home.

It is in English and Spanish, light and dark, whatever the phone is set to.

## What happens when you scan

```mermaid
flowchart TB
  S[Camera + ML Kit] -->|barcode| A[ecomms API]
  A --> Q{Already in the catalog?}
  Q -->|yes| I[One more unit in your inventory]
  Q -->|no| F[Open Food Facts]
  F -->|found| I
  F -->|not found| X[Error on the phone]
```

The barcode is read on the phone, no image leaves it. Scanning the same product again adds another unit.

## Running it

You need the [ecomms](https://github.com/oscargull/ecomms) backend running, the Android SDK and a JDK that Gradle 8.13 accepts. Tested with 21; 25 is too new for it.

1. Put the `google-services.json` of your own Firebase project in `app/`, with the package `com.cursoserbatic.proyecto.ecomms.android`.
2. Tell the app where the backend and your Supabase project are, in `local.properties`:

   ```properties
   api.baseUrl=http://192.168.1.50:8080/api
   supabase.url=https://your-project.supabase.co
   supabase.anonKey=your-anon-key
   ```

   Without `api.baseUrl` it uses `http://10.0.2.2:8080/api`, which is your own computer seen from the emulator. Without the Supabase lines the app works the same and skips that part.
3. With the phone connected:

   ```bash
   ./gradlew installDebug
   ```

To see a store on the home screen, the account needs one. You open it from the web.

## What is where

| Path | What |
|---|---|
| `LoginActivity`, `MainActivity`, `BarcodeScannerActivity` | one per screen |
| `api/` | calls to the backend and to Supabase |
| `MyFirebaseMessagingService` | receives the notifications |
| `assets/map_style.json` | the web's map style, already recoloured |
| `res/values/colors.xml` | the same colours as the web |

The package name comes from the course where this started.

## To do

- The notification list. The bell is there, the screen behind it isn't.
- Sending notifications without n8n: the backend could talk to Firebase directly and save a step.
- Setting the price of a scanned product from the phone.
- Production-ready security and tests.

## Built with

Kotlin and XML layouts, CameraX, ML Kit, Retrofit, Firebase Cloud Messaging, Supabase and MapLibre. The map comes from [OpenFreeMap](https://openfreemap.org), with data from [OpenStreetMap](https://www.openstreetmap.org/copyright).
