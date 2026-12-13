# CHIMBA TV 2.4.0 – Carpetas dinámicas M3U

## Nueva función
- Se agrega una sola vez la segunda lista M3U solicitada (`http://190.60.32.178:8178/playlist.m3u`) junto a IPTV-org. Si ya estaba guardada, no se duplica; se respeta el orden y el estado de las listas existentes. La migración no vuelve a insertar la lista si el usuario decide eliminarla después.
- Se detectan automáticamente los grupos reales declarados en las listas M3U/M3U8 mediante `group-title` y `#EXTGRP`.
- Se crean accesos de navegación para cada grupo encontrado, tanto en la barra lateral de Android TV / Fire TV Stick / ONN como en la navegación horizontal del teléfono.
- Al seleccionar una carpeta dinámica, se filtran los canales por coincidencia exacta del grupo M3U.
- La búsqueda sigue funcionando dentro de la carpeta seleccionada.
- Las carpetas se recalculan al cargar, actualizar, activar, desactivar o eliminar listas.

## Criterios de clasificación
- Se conserva el texto original de `group-title` / `#EXTGRP`; no se deduce el país por el nombre del canal ni se transforma una categoría en otra.
- No se crean carpetas para valores vacíos o etiquetas genéricas como `Otros`, `Unknown`, `Uncategorized`, `Sin categoría` o `País no identificado`.
- Las categorías fijas que ya tenía la aplicación (Inicio, TV en vivo, Películas, Series, Deportes, Favoritos, Infantil y Música) se conservan. Si una lista ya utiliza exactamente uno de esos nombres, no se duplica el acceso.
- No se agregan botones a la zona central; la nueva navegación queda en los menús existentes.

## Compatibilidad
- Los accesos dinámicos son seleccionables con control remoto. En el diseño lateral, flecha derecha lleva a la cuadrícula; en navegación horizontal, flecha abajo lleva a los canales.
- Versión: `versionCode 16`, `versionName 2.4.0`.

## Validación
- Se verifican la integridad del ZIP, la sintaxis del código Java, la extracción de grupos desde ejemplos M3U y la presencia de los recursos del proyecto.
- La compilación completa de APK requiere Android SDK y Gradle configurados; este entorno no contiene Android SDK, por lo que no se declara una APK compilada aquí.
