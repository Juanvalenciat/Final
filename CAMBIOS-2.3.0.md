# CHIMBA TV 2.3.0

## Cambios de interfaz y navegación

- En Android TV / Fire TV / ONN y tabletas compatibles, la búsqueda, las categorías y el acceso a **MIS LISTAS IPTV** quedan en una barra lateral izquierda.
- La cuadrícula ocupa el área principal de la derecha. En televisores se fuerza un mínimo de seis columnas y se calculan columnas adicionales según el ancho real disponible.
- Se elimina el banner superior grande en el diseño de televisor/tableta para recuperar espacio vertical.
- Se reducen el alto de las tarjetas, el tamaño del panel de logo, los textos y los espacios entre tarjetas.
- En teléfonos en posición vertical se muestran dos columnas con tarjetas más compactas.
- Se añade navegación explícita con el control remoto: arriba/abajo recorren filas, izquierda/derecha recorren tarjetas; desde el primer borde se puede volver a la barra lateral.
- Se conserva el gestor de listas IPTV de la versión 2.2.0: agregar, eliminar, activar/desactivar y ordenar las fuentes.
- Se amplía el arte del icono de la aplicación y se rellena el fondo del icono para evitar franjas negras vacías arriba y abajo.

## Versión

- `versionCode`: 6
- `versionName`: 2.3.0

## Compilación

Ejecutar `./build-apk.sh` en un entorno con Android SDK instalado, o usar el workflow de GitHub Actions incluido en `.github/workflows/android.yml`.
