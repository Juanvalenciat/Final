# CHIMBA TV Premium 2.1.0

Proyecto fuente Android Studio para la prueba controlada de CHIMBA TV en celular, Android TV y TV Stick.

## Qué cambia en esta versión

- Identidad visual cyan/cyber inspirada en el concepto aprobado.
- Nuevo banner colombiano de CHIMBA TV con la chiva, el Willys, el sombrero vueltiao y el paisaje cafetero.
- En televisores y pantallas horizontales, navegación horizontal para usar con control remoto.
- Parrilla de canales en varias columnas, con desplazamiento vertical y foco D-pad sobre la tarjeta completa.
- Las tarjetas intentan mostrar el logotipo definido en `tvg-logo`; si no está disponible, muestran iniciales.
- Una sola fuente M3U: `https://iptv-org.github.io/iptv/index.m3u`.
- Se retiró la segunda lista deportiva integrada y se limpian las listas personalizadas que habían quedado guardadas en versiones anteriores.
- Se conservan los favoritos.
- El reproductor configura explícitamente el audio multimedia, el foco de audio, volumen completo y control de volumen del sistema. Si una señal no entrega pista de audio, la aplicación lo informa.

## Importante sobre la reproducción

CHIMBA TV es un reproductor y no aloja las señales. La lista IPTV-org contiene enlaces de terceros; un canal puede estar fuera de línea, bloqueado por región, requerir cabeceras específicas o no incluir audio. La aplicación puede mejorar la navegación y la configuración de reproducción, pero no puede garantizar que todos los enlaces externos funcionen ni añadir una pista de audio que la señal no transmita.

Esta entrega es el **código fuente actualizado**, no una APK compilada ni una prueba realizada en un televisor físico. La reproducción de audio y video debe confirmarse en el dispositivo con canales concretos.

## Compilar la APK con GitHub Actions

El workflow está en `.github/workflows/main.yml`. Configura Java 17, Android SDK 35 y Gradle 8.9 automáticamente; se ejecuta al enviar cambios a `main` o `premium-rebuild-v2`, o manualmente.

1. Descomprime este ZIP.
2. Sube el contenido de la carpeta `CHIMBA-TV-Premium-2.1.0` a la raíz del repositorio de GitHub, conservando las carpetas.
3. Confirma los cambios (`Commit`) y envíalos (`Push`).
4. En GitHub abre **Actions** y selecciona **Build CHIMBA TV APK**.
5. Espera a que el proceso termine correctamente.
6. Abre la ejecución y descarga el artefacto **CHIMBA-TV-Premium-2.1.0-APK**.
7. Dentro del artefacto estará `app-debug.apk`.

## Prueba breve en el televisor

1. Instala la nueva APK sin borrar primero la versión anterior; conserva el instalador anterior como respaldo.
2. Comprueba que aparece el nuevo banner y que las categorías se recorren con izquierda/derecha.
3. Entra a **TV en vivo** y usa arriba/abajo para recorrer varias filas de canales. El foco debe permanecer en la tarjeta y la parrilla debe desplazarse verticalmente.
4. Prueba primero un canal que sepas que anteriormente reproducía audio y video.
5. Si aparece el aviso de que no hay pista de audio, prueba otro canal: ese mensaje indica que la emisión no está entregando una pista de audio seleccionable.

## Estructura

- `app/src/main/java/com/chimba/tv/`: código de la aplicación.
- `app/src/main/res/drawable-nodpi/chimba_banner.webp`: nuevo banner horizontal.
- `app/src/main/res/`: recursos gráficos y selectores de foco.
- `.github/workflows/main.yml`: compilación automática de la APK.

Usa únicamente listas y emisiones para las que tengas autorización de acceso y reproducción.
