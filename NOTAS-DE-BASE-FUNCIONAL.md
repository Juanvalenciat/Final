# Registro de cambios — CHIMBA TV Premium 2.1.0

## Base de trabajo

- Proyecto fuente: `CHIMBA-TV-Premium-Entorno-Trabajo-2.0.1`.
- Se conserva Media3/ExoPlayer como motor de reproducción.
- Se conserva la lista principal IPTV-org: `https://iptv-org.github.io/iptv/index.m3u`.

## Cambios aplicados

- Se retiró la lista deportiva M3U integrada.
- Se retiró la interfaz de importación de archivos y enlaces M3U adicionales.
- Al iniciar, se eliminan las preferencias de listas personalizadas guardadas por versiones anteriores.
- Se mantiene el almacenamiento de favoritos.
- Se sustituyó la navegación lateral de TV por navegación horizontal.
- Se ajustó la parrilla para 3–5 columnas según el ancho disponible.
- Las tarjetas de canal reciben el foco como una sola unidad para evitar que el control remoto se quede atrapado en botones internos.
- Se añadieron logotipos M3U con carga asíncrona y fallback a iniciales.
- Se incorporó el banner colombiano cyber aprobado.
- El reproductor configura explícitamente audio multimedia, foco de audio, volumen y control de volumen del sistema; también avisa cuando la emisión no presenta una pista de audio seleccionada.

## Verificación pendiente

- No se pudo compilar en este entorno porque no hay Android SDK instalado.
- La APK debe generarse con el workflow de GitHub Actions.
- La reproducción de cada canal y la navegación con el control remoto deben probarse en el televisor real.
- Un aviso de ausencia de pista de audio puede deberse a la señal externa; no implica por sí solo un fallo del reproductor.
