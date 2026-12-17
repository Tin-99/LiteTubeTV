# LiteTube Vale Tv

Cliente liviano de YouTube para **Android TV (Android 10 / API 26+, optimizado para 1 GB de RAM)**.
Usa el motor `WebView` del sistema **sin cursor de mouse virtual**, con navegación por foco con las flechas del control remoto y atajos para reproducir/pausar y adelantar/retroceder.

## Controles en el televisor

* **Navegando por los videos:**
  * `▲ ▼ ◀ ▶` — Mueve el recuadro rojo de selección entre videos y botones (sin mouse).
  * `OK` — Abre el video o botón seleccionado.
  * `Menú` (o `Atrás` en la pantalla principal) — Abre el menú rápido: Inicio, Buscar video (teclado nativo de TV), Pantalla completa, Recargar, Liberar memoria y Salir.
* **Viendo un video en pantalla completa:**
  * `OK` (o botón `Play/Pausa`) — Pausar / Reproducir.
  * `◀` / `▶` — Retroceder / Adelantar 10 segundos.
  * `▲` — Activar controles web del reproductor (para tocar *Saltar anuncio*, subtítulos o calidad; presiona `▼` para volver a los atajos rápidos).
  * `Atrás` — Salir de pantalla completa.

## Cómo compilar y descargar el APK directo en tu Android TV

1. Crea un repositorio nuevo en tu cuenta de **GitHub** (por ejemplo `LiteTubeTV`).
2. Sube todos los archivos de esta carpeta a la rama `main`.
3. Ve a la pestaña **Actions** en GitHub y espera ~2–3 minutos a que termine el workflow **Build Android TV APK** (marca verde).
4. En tu **Android TV**, abre la app **Downloader** (o un navegador) y entra a:
   * `https://github.com/Tin-99/LiteTubeTV/releases/latest/download/LiteTubeTV.apk`
5. Descarga e instala `LiteTubeTV.apk` (habilitando instalar aplicaciones de fuentes desconocidas para esa app si Android TV te lo pide).

---

*Creado exclusivamente para Vale.*
