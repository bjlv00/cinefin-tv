# Cinefin TV

Cliente ligero, editorial y nocturno de **Jellyfin** para **Android TV**, escrito en **Kotlin + Jetpack Compose + Media3/ExoPlayer**.

## Características principales

- **Diseño nocturno de bajo brillo** pensado para ver cine en sala oscura (negro profundo, texto crema suave y acento champán apagado).
- **Inicio editorial**: Hero automático con las mejor valoradas (IMDb) de las últimas 20 películas, *Seguir viendo*, *Ver más tarde*, *Joyas por descubrir*, *Efemérides*, filas de temporada (*Navidad / Halloween*), *Premios del año* (*Goya, Oscar, Cannes, Venecia/San Sebastián*) y **festival rotatorio** en cada carga.
- **Colecciones y Catálogo**: vista dedicada de colecciones y catálogo con filtros por biblioteca, década, género, país (en español), duración (*«Tengo 90 min»*) y favoritos.
- **Ficha de película y serie**:
  - Botones directos **«Reproducir en español»** y **«Con subtítulos» (V.O.S.E.)**.
  - Puntuaciones de **IMDb**, **Rotten Tomatoes** y **FilmAffinity** (vía Wikidata + caché en memoria).
  - Selector de **versión** cuando hay varias copias, **«Termina a las HH:mm»** y **tráiler integrado en YouTube**.
  - Filas en orden: *Afines*, *Más del mismo director* y *Colecciones*.
- **Ruleta «¿Qué veo esta noche?»** con filtros de no vistas, duración máxima, nota mínima IMDb, década, género y país.
- **Reproductor Media3/ExoPlayer**: Direct Play con respaldo HLS, pista de audio/subtítulos, **búsqueda remota de subtítulos**, **desfase de `.srt` (`±0.5 s`)**, **capítulos**, **saltar intro/créditos**, **cuenta atrás al siguiente episodio**, **pausa informativa**, **temporizador de sueño**, **panel de diagnóstico** y opción de **VLC externo**.
- **Ajustes estilo Jellyfin TV & Moonfin**: idioma de audio, mezcla de canales, *passthrough* HDMI, modo noche de voz (`+4,5 dB`), modo automático y estilo nocturno de subtítulos, saltos personalizables y **cambio rápido de perfiles**.
- **Mando móvil por QR** (servidor HTTP local integrado para buscar escribiendo desde el móvil), **Historial**, **Resumen del año** y **Salvapantallas** de películas con título.

## Compilar

Requisitos: JDK 17 y Android SDK (`compileSdk 36`).

```bash
./gradlew assembleRelease
```

El APK optimizado (R8 full mode + `allowRgb565`, ~3 MB) se genera en `app/build/outputs/apk/release/app-release.apk`.

## Instalar por ADB

```bash
adb connect IP_DE_TU_TV:5555
adb install -r app/build/outputs/apk/release/app-release.apk
```

## Licencia

Distribuido bajo la licencia **GNU General Public License v3.0 (GPL-3.0)**. Consulta el archivo [LICENSE](LICENSE) para más detalles.

## Librerías de terceros

Cinefin TV utiliza las siguientes librerías de código abierto (todas bajo licencia **Apache 2.0**, compatible con GPL-3.0):

- [Kotlin & kotlinx.serialization / coroutines](https://github.com/JetBrains/kotlin)
- [AndroidX / Jetpack Compose / Compose for TV / Media3 (ExoPlayer)](https://developer.android.com/jetpack)
- [OkHttp](https://square.github.io/okhttp/) y [Retrofit](https://square.github.io/retrofit/)
- [Coil](https://coil-kt.github.io/coil/)
- [ZXing](https://github.com/zxing/zxing)

*Cinefin TV es un cliente independiente y no está afiliado oficialmente con Jellyfin.*


