# M327 PLUS — proyecto base

Proyecto Android nuevo e independiente. Incluye una primera pantalla Compose y un flujo GitHub Actions para generar APK debug.

## Requisitos
- Android Studio/Gradle para compilación local, o GitHub Actions.
- JDK 17.
- Android SDK 35.

## Compilar desde GitHub usando el teléfono
1. Crea un repositorio privado llamado `M327-PLUS`.
2. Sube **todo el contenido** de este ZIP a la raíz del repositorio (incluida `.github/workflows/build.yml`).
3. Haz commit en la rama `main`.
4. Abre Actions y ejecuta `M327 PLUS - Android Build`.
5. Descarga el artefacto `M327-PLUS-debug` y prueba la APK.

## Estado real de esta base
- Pantalla inicial visual de demostración, adaptable mediante Compose.
- Navegación horizontal bajo el carrusel.
- Filas de canales y contenido con datos de muestra claramente genéricos.
- Dependencias AndroidX Media3 (ExoPlayer), HLS y DASH preparadas.
- Sin VLC ni LibVLC.
- No incluye todavía conexión Xtream, catálogo real, login, reproducción conectada, descargas, Cast ni IA.

## Próximas etapas
1. Validar compilación e instalación en teléfono.
2. Añadir navegación y adaptación Android TV/Fire TV con pruebas de control remoto.
3. Implementar conexión Xtream de forma segura.
4. Conectar catálogo real y reproductor Media3.
5. Añadir perfiles, deportes, descargas permitidas, Cast y funciones adicionales.

No publiques credenciales, listas privadas ni datos de acceso en el repositorio.
