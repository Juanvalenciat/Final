# CHIMBA TV 2.3.3 – Favoritos y filtros por país

## Favoritos
- La estrella sigue respondiendo al toque en móviles.
- En Android TV / Fire TV / ONN, mantener presionado OK/ENTER sobre la tarjeta agrega o quita el canal de favoritos.
- También se admite la tecla MENÚ del control remoto.
- Se conserva la pulsación corta de OK/ENTER para reproducir el canal.
- Se muestra confirmación al agregar o quitar un favorito y se conserva la lista localmente.

## Países
- El lector M3U ahora extrae `tvg-country` y, como alternativa, `country`.
- Los valores se normalizan a códigos ISO de dos letras cuando pueden reconocerse.
- Cada tarjeta muestra bandera y nombre del país; si falta el dato, indica “País no identificado”.
- Se agrega una lista dinámica de países con cantidades en el menú lateral de TV/tablet.
- En pantallas móviles se agrega un selector de países.
- El filtro permite ver todos los países, uno en particular o los canales sin país identificado.
- Si dos listas tienen el mismo canal y una aporta el país que falta en la otra, se conserva ese dato.

## Conservado
- Banner compacto superior que se oculta al desplazarse y vuelve al regresar al inicio.
- Menú lateral, búsqueda, categorías, seis columnas en TV y administración/orden de listas M3U.

## Versión
- `versionCode`: 9
- `versionName`: 2.3.3

## Validación
- ZIP verificado.
- `CountryUtils`, `Channel` y `M3uParser` compilados con `javac`.
- Prueba local del parser confirmó la lectura de `tvg-country="CO"` y `tvg-country="United States"`.
- La compilación Android completa debe confirmarse en GitHub Actions porque este entorno no tiene Android SDK instalado.
