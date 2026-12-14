# Abyssal — descargador de audio y video para Android

Versión Android del programa de Windows. En vez de detectar enlaces solo, **compartes el video desde cualquier
app** (YouTube, TikTok, Instagram, el navegador…) → "Abyssal" → una ventana pequeña (sin abrir la app) para eliges la calidad más baja, la más alta u otra.

## Qué hace
* Hoja inferior al compartir: miniatura, título, Video / Audio (MP3 o M4A) y botones **Más baja** / **Más alta** (con peso) + "Elegir otra calidad".
* Cola con Pausar / Reanudar / Cancelar / Reintentar, 1, 2, 3 o 5 descargas a la vez (Ajustes).
* Reanudar vuelve a pedir la página del video (enlace nuevo) y continúa donde quedó; reintenta solo hasta 3 veces.
* Guarda en Descargas/DescargadorMedia o en la carpeta que elijas. Notificación mientras descarga.
* Motor: yt-dlp + ffmpeg incluidos (biblioteca youtubedl-android). Botón "Actualizar yt-dlp" en Ajustes.

Requiere Android 10 o superior.

## Compilar el APK con GitHub + Termux
1. Crea un repositorio vacío en github.com (por ejemplo `descargador-android`) y un **token** (Settings → Developer settings → Personal access tokens, permiso `repo`).
2. En Termux, dentro de esta carpeta:
   ```
   bash subir_a_github.sh https://github.com/TU_USUARIO/descargador-android.git
   ```
   (usuario: tu nombre de GitHub; contraseña: el token).
3. En GitHub: pestaña **Actions** → "Compilar APK" → cuando termine (≈5-10 min) baja el artefacto `DescargadorMedia-apk`, descomprímelo e instala `app-debug.apk` (permite "instalar apps desconocidas").
4. Si falla la compilación: abre el job fallido y copia el error para corregirlo.

## Probar
Abre un video en YouTube → Compartir → Abyssal. La primera vez el motor tarda unos segundos en prepararse.
