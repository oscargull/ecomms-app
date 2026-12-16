<p align="center"><img src="docs/logo.png" width="420" alt="E-COMMS"></p>

[English](README.md) · **Español**

La parte móvil de [ecomms](https://github.com/oscargull/ecomms), para quien lleva una tienda dentro. Entras, apuntas la cámara a un código de barras y el producto va a tu inventario. Sin teclear nada.

<p align="center">
  <img src="docs/login.png" width="250" alt="Pantalla de login">
  <img src="docs/store.png" width="250" alt="Pantalla de inicio: el nombre de la tienda y un mapa con ella en el centro">
  <img src="docs/scanner.jpg" width="250" alt="Escáner leyendo el código de barras de un bote de Nesquik">
</p>

## Qué hace

- **Login** con tu cuenta de ecomms. La sesión se queda en el móvil.
- **Tu tienda**, con su nombre, su dirección y un mapa pequeño. El mapa no se mueve: está para que veas qué tienda estás llenando.
- **Escáner**, con la cámara trasera. Lee los códigos de barras habituales de tienda, además de QR y Data Matrix.
- **Notificaciones push** con Firebase. El backend de ecomms las publica en Redis y un flujo de n8n se las pasa a Firebase.
- **Supabase** como base de datos alojada en la nube, para que la app pueda funcionar sin depender de un servidor en casa.

Está en español y en inglés, en claro y en oscuro, según tengas el móvil.

## Qué pasa al escanear

```mermaid
flowchart TB
  S[Cámara + ML Kit] -->|código| A[API de ecomms]
  A --> Q{¿Está en el catálogo?}
  Q -->|sí| I[Una unidad más en tu inventario]
  Q -->|no| F[Open Food Facts]
  F -->|aparece| I
  F -->|no aparece| X[Error en el móvil]
```

El código se lee en el propio móvil, no sale ninguna imagen. Si escaneas otra vez el mismo producto, suma otra unidad.

## Arrancarlo

Hace falta el backend de [ecomms](https://github.com/oscargull/ecomms) en marcha, el SDK de Android y un JDK que Gradle 8.13 acepte. Probado con el 21; el 25 es demasiado nuevo para él.

1. Pon el `google-services.json` de tu propio proyecto de Firebase en `app/`, con el paquete `com.cursoserbatic.proyecto.ecomms.android`.
2. Dile a la app dónde están el backend y tu proyecto de Supabase, en `local.properties`:

   ```properties
   api.baseUrl=http://192.168.1.50:8080/api
   supabase.url=https://tu-proyecto.supabase.co
   supabase.anonKey=tu-anon-key
   ```

   Sin `api.baseUrl` usa `http://10.0.2.2:8080/api`, que es tu propio ordenador visto desde el emulador. Sin las líneas de Supabase la app funciona igual y se salta esa parte.
3. Con el móvil conectado:

   ```bash
   ./gradlew installDebug
   ```

Para ver una tienda en la pantalla de inicio, la cuenta tiene que tener una. Se abre desde la web.

## Qué hay en cada sitio

| Ruta | Qué |
|---|---|
| `LoginActivity`, `MainActivity`, `BarcodeScannerActivity` | una por pantalla |
| `api/` | llamadas al backend y a Supabase |
| `MyFirebaseMessagingService` | recibe las notificaciones |
| `assets/map_style.json` | el estilo del mapa de la web, ya recoloreado |
| `res/values/colors.xml` | los mismos colores que la web |

El nombre del paquete viene del curso donde empezó esto.

## Pendiente

- La lista de notificaciones. La campana está, la pantalla de detrás no.
- Enviar las notificaciones sin n8n: el backend podría hablar directamente con Firebase y ahorrarse un paso.
- Poner el precio de un producto escaneado desde el móvil.
- Seguridad y tests listos para producción.

## Hecho con

Kotlin y layouts en XML, CameraX, ML Kit, Retrofit, Firebase Cloud Messaging, Supabase y MapLibre. El mapa es de [OpenFreeMap](https://openfreemap.org), con datos de [OpenStreetMap](https://www.openstreetmap.org/copyright).
