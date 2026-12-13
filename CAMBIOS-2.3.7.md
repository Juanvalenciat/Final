# CHIMBA TV 2.3.7 – Banner animado con sombrero visible

## Cambio principal
- Se integra el GIF animado de la chiva, el Willys y el sombrero vueltiao en el banner superior.
- Se usa la composición original completa, sin recortar el sombrero ni los vehículos.
- La animación es sutil: destellos en los faros y reflejos que recorren el neón y la cinta tricolor.
- El GIF se optimizó a 960 × 330 px, 12 cuadros, 180 ms por cuadro (bucle continuo), con un tamaño aproximado de 216 KB.
- Se implementó `AnimatedGifView` con `android.graphics.Movie`, compatible con versiones antiguas de Android usadas por Fire TV / ONN.
- El banner conserva el auto-ocultamiento al desplazarse por la lista de canales.
- Si un dispositivo no decodifica el GIF, se muestra una copia estática de la composición original completa como respaldo.

## Se conserva de 2.3.6
- Administrador IPTV con botones Agregar, Cerrar y Guardar y cargar por encima de la lista desplazable.
- Favoritos y navegación con control remoto.
- Lista M3U original, sin organización por países.
- Ajustes previos de audio, cuadrícula, búsqueda y banner autoocultable.

## Versión
- `versionCode`: 13
- `versionName`: 2.3.7

## Compilación
El proyecto incluye el workflow de GitHub Actions existente. La compilación final del APK debe confirmarse en Actions y probarse en Fire TV Stick y ONN.
