# CHIMBA TV 2.3.8 – Corrección de compilación

## Error corregido
GitHub Actions reportó dos errores en `MainActivity.java`:
- Línea 1181: `ViewGroup.FOCUS_AFTER_DESCENDANTS` no reconocido.
- Línea 1255: `ViewGroup.FOCUS_AFTER_DESCENDANTS` no reconocido.

Ambos errores tenían la misma causa: faltaba importar `android.view.ViewGroup`.
Se agregó una sola importación al inicio de `MainActivity.java`. No se cambió la lógica de navegación ni el diseño del administrador.

## Se conserva
- Banner GIF animado `chimba_banner_animated.gif`, reproducido por `AnimatedGifView`.
- Imagen completa ajustada sin recorte, para mantener visible el sombrero vueltiao.
- Imagen de respaldo estática si el dispositivo no puede decodificar el GIF.
- Ocultamiento del banner al desplazarse por los canales.
- Administrador IPTV con botones Agregar y Guardar y cargar arriba de la lista.
- Lista original sin filtros por país.
- Favoritos con pulsación prolongada de una sola acción.
- Selección automática/reintentos de audio.
- Búsqueda, categorías y cuadrícula.

## Versión
- `versionCode`: 14
- `versionName`: 2.3.8

## Validación
- Confirmada la presencia de la importación `android.view.ViewGroup`.
- Confirmados los dos usos de `ViewGroup.FOCUS_AFTER_DESCENDANTS`.
- ZIP íntegro y recursos del banner presentes.
- La compilación final del APK debe verificarse en GitHub Actions.
