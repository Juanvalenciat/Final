# Registro de cambios — CHIMBA TV 2.2.0

## Base de trabajo

- Proyecto fuente recibido: `Final-main.zip`.
- APK de referencia recibida: `CHIMBA APK ULTIMO.apk`.
- Se conserva Media3/ExoPlayer como motor de reproducción.
- Se conserva la fuente IPTV-org como lista inicial de la instalación nueva.

## Cambios incluidos en el proyecto fuente

- La imagen principal se contrae y oculta con una transición al desplazarse por la lista en horizontal en celulares.
- En TV/Fire TV Stick/ONN, la flecha abajo desde los controles superiores envía el foco a la parrilla de canales.
- Se ajusta la respuesta visual del banner cuando el foco entra o sale de la parrilla.
- Se amplía el arte del icono de CHIMBA TV en los recursos adaptativos y en los tamaños de launcher.
- Se agrega un administrador de listas IPTV con alta por URL HTTP/HTTPS, activación/desactivación, eliminación y orden manual.
- El orden de las listas se conserva en preferencias locales.
- Las listas activas se descargan en el orden elegido. Se eliminan duplicados de canal por URL y prevalece la primera lista.
- Se mantiene la configuración de favoritos.

## Alcance y límites

- La importación implementada es por URL M3U/M3U8 HTTP/HTTPS; no se implementó selector de archivos locales.
- La primera instalación conserva IPTV-org como fuente inicial activa. El usuario puede desactivarla o eliminarla.
- No se garantiza la disponibilidad ni la reproducción de señales de terceros.

## Verificación pendiente en dispositivos

- Compilar APK con Android SDK y Gradle 8.9.
- Probar desplazamiento vertical en celular Android horizontal.
- Probar navegación con D-pad en Fire TV Stick y ONN.
- Probar agregar, activar, desactivar, eliminar y reordenar varias listas.
- Confirmar persistencia tras cerrar y reiniciar la aplicación.
- Revisar tamaño visual del icono en los launchers físicos.

## Estado de esta entrega

Se actualizaron los archivos fuente y los recursos gráficos. En el entorno de edición no está instalado Android SDK, por lo que no se pudo compilar ni ejecutar la APK aquí. La validación final debe hacerse mediante GitHub Actions y pruebas en los dispositivos indicados.
