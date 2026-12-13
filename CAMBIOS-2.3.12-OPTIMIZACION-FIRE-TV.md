# CHIMBA TV 2.3.12 – Optimización Fire TV / ONN

## Objetivo
Reducir el retraso al moverse por el menú lateral y al cambiar entre categorías en Fire Stick y ONN, conservando la apariencia Premium Neón.

## Cambios
- Cambiar de categoría ya no reconstruye toda la Activity ni vuelve a crear el sidebar, banner y GridView.
- Se actualiza la selección del menú y el encabezado en las vistas existentes.
- El filtrado del catálogo M3U se ejecuta en un hilo de fondo; los resultados obsoletos se descartan.
- El contorno neón usa trazos acelerados por hardware en lugar de sombras difuminadas por software.
- La animación del contorno limita las invalidaciones a aproximadamente 30 fps.
- Se elimina la capa de software innecesaria de la cinta tricolor estática.
- Se conserva el aspecto neón, el movimiento del contorno, el banner, las seis columnas, favoritos, reproductor y administración de listas.

## Validación pendiente
El código fuente y el ZIP se revisan localmente. La compilación Android debe confirmarse en GitHub Actions y el rendimiento real debe probarse en Fire Stick y ONN; no se declara validado en dispositivo hasta realizar esa prueba.
