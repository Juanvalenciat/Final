# CHIMBA TV 2.3.6 – Acciones del administrador de listas siempre visibles

## Aclaración del problema
Los botones sí aparecían, pero quedaban demasiado abajo y parcialmente ocultos en Fire TV Stick y ONN. La corrección no trata los botones como ausentes: cambia su ubicación para evitar que queden en el borde inferior.

## Corrección
- `AGREGAR LISTA IPTV` queda arriba de la lista.
- `GUARDAR Y CARGAR` queda en una fila fija, encima de la lista desplazable.
- `CERRAR` acompaña a `GUARDAR Y CARGAR` en esa misma fila.
- Solo el listado de fuentes se desplaza; los botones permanecen visibles.
- Se conserva el recorrido por control remoto (DPAD) y el foco inicial en la lista o en Agregar cuando está vacía.
- Guardar y cargar conserva el comportamiento: copia las fuentes editadas, persiste la configuración y vuelve a cargar las listas.

## Conservado
- Lista original sin filtros de país.
- Favoritos con pulsación prolongada de una sola acción en Fire TV y ONN.
- Selección automática y reintentos de audio de 2.3.4.
- Banner superior compacto autoocultable.
- Búsqueda, categorías, cuadrícula, orden y activación de listas IPTV.

## Versión
- `versionCode`: 12
- `versionName`: 2.3.6

## Validación
- ZIP íntegro.
- Se verificó que `GUARDAR Y CARGAR` está en la parte superior, fuera del ScrollView.
- La compilación Android completa debe confirmarse en GitHub Actions.
