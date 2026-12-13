# CHIMBA TV 2.3.4 – Selección automática y recuperación de audio

## Problema identificado
La versión 2.3.3 comprobaba si había una pista de audio seleccionada inmediatamente al recibir `STATE_READY`, y marcaba la comprobación como terminada. En transmisiones HLS en vivo, las pistas pueden actualizarse después de ese primer evento; el aviso podía aparecer antes de que ExoPlayer terminara de informar las pistas.

## Corrección
- Se prefiere audio en español cuando la transmisión lo ofrece.
- Si no hay pista seleccionada, se espera a que el reproductor actualice sus pistas.
- Si existe una pista de audio compatible pero no fue seleccionada automáticamente, se intenta seleccionar explícitamente una.
- Si no hay audio disponible, el aviso se muestra solo después de esperar y reintentar.
- El mensaje ahora distingue mejor entre una transmisión sin pista compatible y un error de la fuente.
- Se cancelan las comprobaciones pendientes al salir del reproductor.

## Conservado
Todas las funciones de CHIMBA TV 2.3.3: favoritos, países, banderas, filtros, banner superior autoocultable, cuadrícula, navegación y listas IPTV.

## Versión
- `versionCode`: 10
- `versionName`: 2.3.4

## Validación
El código fue revisado y el ZIP se verificará. La compilación Android completa debe confirmarse en GitHub Actions; no se afirma que exista un APK compilado hasta que esa tarea termine correctamente.
