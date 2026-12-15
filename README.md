# Flowmodoro

Aplicación Android para aplicar el método Flowmodoro: sesiones de concentración sin límites rígidos y descansos proporcionales al tiempo enfocado.

## Funcionalidades

- Temporizador de flujo con estados de preparación, concentración y descanso.
- Cálculo de descansos proporcionales según una relación configurable.
- Seguimiento de tareas, categorías, etiquetas y distracciones.
- Estadísticas de sesiones, rachas, fatiga y distribución de estados de flujo.
- Historial con búsqueda y registro manual de sesiones.
- Notificaciones persistentes y alarmas de descanso.
- Almacenamiento local con Room y sincronización opcional con Firebase/Firestore.
- Inicio de sesión con Google y modo local sin cuenta.

## Tecnologías

- Kotlin
- Jetpack Compose y Material 3
- Android SDK 36
- Room
- DataStore
- Firebase Authentication y Cloud Firestore
- Credential Manager
- Gradle 9.3

## Requisitos

- Android Studio con SDK de Android 36.
- JDK 17 o compatible.
- Android Emulator o dispositivo físico con Android 7.0 (API 24) o superior.
- Proyecto de Firebase para usar autenticación y sincronización en la nube.

## Configuración

1. Clona el repositorio y abre la carpeta raíz en Android Studio.
2. Crea un proyecto en Firebase o utiliza uno existente.
3. Habilita **Authentication** con el proveedor de Google.
4. Habilita **Cloud Firestore**.
5. Registra la aplicación Android con el `applicationId` definido en `app/build.gradle.kts`:

   ```text
   com.aistudio.flowmodoro.vn4k2m
   ```

6. Descarga `google-services.json` y colócalo en `app/google-services.json`.
7. Sincroniza el proyecto desde Android Studio.

Para compilaciones locales, copia `.env.example` como `.env` solo si necesitas configurar variables mediante el plugin de secretos:

```bash
cp .env.example .env
```

No agregues claves privadas ni archivos de configuración reales al control de versiones.

## Ejecutar la aplicación

Desde la línea de comandos:

```bash
./gradlew assembleDebug
./gradlew installDebug
```

O abre el proyecto en Android Studio y ejecuta el módulo `app` en un emulador o dispositivo.

## Pruebas

Ejecuta las pruebas unitarias:

```bash
./gradlew testDebugUnitTest
```

Ejecuta las pruebas instrumentadas con un emulador o dispositivo conectado:

```bash
./gradlew connectedDebugAndroidTest
```

El emulador de Firestore puede iniciarse con la configuración definida en `firebase.json`:

```bash
firebase emulators:start --only firestore
```

## Estructura del proyecto

```text
app/src/main/java/com/example/
├── data/         # Room, DataStore, repositorios y Firestore
├── domain/       # Cálculos de temporizador y modelos
├── service/      # Servicio, alarmas y notificaciones
├── ui/           # Jetpack Compose, pantallas y ViewModels
└── util/         # Utilidades de tiempo y audio
```
