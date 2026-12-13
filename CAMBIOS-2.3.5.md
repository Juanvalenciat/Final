# CHIMBA TV 2.3.5 – Lista original y favoritos con pulsación prolongada estable

## 1. Organización de canales
- Se elimina por completo el selector/filtro por países.
- Se retiran las opciones «Todos los países» y «País no identificado».
- Se quitan banderas y nombres de países de las tarjetas.
- Se restaura el modelo original de canales y el parser M3U sin metadatos de país.
- Se conserva la organización original por categorías, favoritos y listas IPTV.

## 2. Favoritos en Fire TV Stick y ONN
- Se reemplaza el conteo de eventos repetidos de la tecla OK por un temporizador de pulsación prolongada.
- Una pulsación corta de OK/ENTER reproduce el canal al soltar la tecla.
- Mantener OK/ENTER durante 650 ms agrega o quita el canal de favoritos una sola vez.
- Los eventos repetidos de la tecla se consumen sin volver a alternar el favorito.
- El estado de la pulsación se guarda en el adaptador, no en cada tarjeta reciclable, para que una actualización del GridView no reinicie el bloqueo.
- Se mantiene la estrella táctil y la tecla MENÚ como alternativa.
- Se muestra confirmación al agregar o quitar un favorito.

## 3. Conservado
- Se mantiene PlayerActivity de 2.3.4 con selección automática/reintento de audio.
- Se conserva el banner superior compacto autoocultable, la barra lateral, la cuadrícula, la búsqueda y la administración/orden de listas M3U.

## Versión
- `versionCode`: 11
- `versionName`: 2.3.5

## Validación
- ZIP verificado.
- Revisado que no queden controles, etiquetas o filtros de país en los archivos de interfaz/modelo/parser.
- La compilación Android completa debe confirmarse en GitHub Actions.
