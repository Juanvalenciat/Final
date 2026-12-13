# CHIMBA TV 2.3.9 – Interfaz Premium Neón

## Diseño visual
- Se aplica una estética premium oscura con bordes neón a todas las tarjetas de canales de la cuadrícula.
- Los bordes alternan acentos cian eléctrico, violeta, azul, magenta y aqua, de forma estable por canal.
- La tarjeta enfocada/seleccionada con control remoto ilumina el mismo acento con mayor intensidad.
- Los paneles de logos pasan a un fondo oscuro tipo cristal para dar contraste a los logos originales.
- Las estrellas de favoritos se mantienen en su esquina y reciben un marco neón; los favoritos activos siguen en dorado.
- Se mantiene el tamaño de las tarjetas, la cuadrícula de seis columnas en TV, nombres, logos, categorías y orden de la lista.

## Identidad y navegación
- Se conserva la barra lateral, búsqueda, categorías, botones de listas IPTV y actualizar.
- No se agregan botones o categorías nuevos en la zona central.
- Se refuerza el nombre CHIMBA TV en la franja izquierda con tipografía más marcada y halo cian.
- La barra lateral recibe un borde cian muy discreto; las categorías conservan su comportamiento y estilo anterior.
- Fondo general más profundo y línea de sección con transición cian-violeta.

## Banner colombiano
- Se incorpora la versión panorámica aprobada con la chiva, el Willys, el logo y el sombrero vueltiao.
- Se integra como GIF animado de 12 cuadros en bucle, con destellos sutiles en las luces y reflejos que recorren el borde neón.
- Se conserva un WebP estático como respaldo para dispositivos que no decodifiquen GIF.
- El banner se ajusta a su proporción para mostrar la composición completa sin recortar los elementos.
- Se mantiene la ocultación sutil al desplazarse hacia abajo.

## Funciones conservadas
- Favoritos con pulsación larga de una sola acción en Fire Stick y ONN.
- Audio: selección automática y reintentos antes de advertir ausencia de pista.
- Administración de listas M3U: agregar, eliminar, ordenar, activar/desactivar y guardar/cargar con botones visibles.
- Lista original sin filtros por país.
- Búsqueda, categorías, seis columnas en TV, reproductor y navegación existentes.

## Versión
- versionCode: 15
- versionName: 2.3.9

## Validación
- Se verificará la integridad del ZIP, el número de cuadros del GIF, los recursos y las referencias de código.
- El workflow Android CI publica el artefacto `CHIMBA-TV-2.3.9-APK`. La compilación Android completa debe confirmarse en GitHub Actions antes de instalar el APK.
