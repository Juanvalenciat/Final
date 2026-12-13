# CHIMBA TV Premium 2.2.0 — proyecto Android

Proyecto fuente de CHIMBA TV para celulares Android, Android TV, Fire TV Stick y ONN.

## Cambios de esta actualización

- La imagen principal se oculta con una transición suave al desplazarse por la parrilla en celulares en horizontal.
- En Android TV, Fire TV Stick y ONN, la flecha abajo desde las categorías y acciones superiores lleva el foco directamente al primer canal.
- La parrilla conserva la navegación con el control remoto y puede desplazarse verticalmente entre canales.
- El icono de CHIMBA TV en el escritorio/launcher aprovecha más espacio sin deformar el logo.
- Se incorpora **MIS LISTAS IPTV** para administrar fuentes M3U/M3U8:
  - Agregar una lista mediante nombre y URL HTTP/HTTPS.
  - Activar o desactivar cada fuente.
  - Eliminar listas.
  - Subir o bajar cada lista para cambiar el orden de carga.
  - Guardar la configuración para que permanezca después de cerrar o reiniciar la aplicación.
- La primera lista activa en el orden elegido se procesa primero. Si dos listas contienen la misma URL de canal, se conserva la primera aparición y no se duplica el canal.
- Se mantiene Media3/ExoPlayer como motor de reproducción y se conservan los favoritos.

## Administrar listas desde la aplicación

1. Abre CHIMBA TV y pulsa el botón **M3U** junto al botón de actualizar.
2. Entra en **AGREGAR LISTA IPTV**.
3. Escribe un nombre para identificarla y pega el enlace web M3U o M3U8.
4. Marca o desmarca **Activa** según quieras cargar esa fuente.
5. Usa las flechas **↑** y **↓** para establecer el orden de prioridad.
6. Pulsa **Guardar y cargar**. La aplicación descargará las listas activas en el orden establecido.

Las listas deben ser enlaces web HTTP o HTTPS accesibles desde el dispositivo. CHIMBA TV reproduce señales externas y no aloja ni suministra esos canales. Usa únicamente listas y emisiones para las que tengas autorización de acceso y reproducción.

## Pruebas recomendadas

- **Android horizontal:** entrar a Inicio, desplazarse hacia abajo por los canales y confirmar que el banner se oculta y deja más espacio a la parrilla; volver al inicio de la lista y confirmar que aparece de nuevo.
- **Fire TV Stick / ONN:** usar la flecha abajo desde las categorías, entrar a la parrilla, recorrer varias filas y comprobar que el foco acompaña el desplazamiento.
- **Listas IPTV:** agregar dos listas de prueba, cambiar el orden, desactivar una, guardar, cerrar y abrir la aplicación; comprobar que se conserva la configuración.
- **Icono:** revisar el icono de CHIMBA TV en el launcher del dispositivo.

## Compilar la APK con GitHub Actions

El workflow está en `.github/workflows/android.yml`.

1. Descomprime este ZIP.
2. Sube el contenido del proyecto a la raíz del repositorio de GitHub.
3. Confirma y envía los cambios a la rama `main`.
4. En GitHub abre **Actions** y ejecuta el workflow **Android CI** (o espera a que se ejecute tras el `push`).
5. Descarga el artefacto **CHIMBA-TV-APK**.
6. Dentro del artefacto estará `app-debug.apk`.

El proyecto utiliza Java 17, Android Gradle Plugin 8.7.3 y Gradle 8.9. La compilación debe verificarse en un entorno con Android SDK configurado.

## Importante sobre la reproducción

La aplicación es un reproductor. La disponibilidad, calidad, audio, restricciones geográficas y estabilidad dependen de cada señal externa. Un canal puede estar fuera de línea, bloqueado por región, requerir cabeceras específicas o no incluir audio. La aplicación no puede garantizar que todos los enlaces externos funcionen ni añadir una pista de audio que la señal no transmita.


## CHIMBA TV 2.3.11 – Panel lateral Premium Neón
Ver `CAMBIOS-2.3.11-PANEL-NEON.md` para el alcance visual aprobado.


## CHIMBA TV 2.3.12 – Optimización Fire TV / ONN
Ver `CAMBIOS-2.3.12-OPTIMIZACION-FIRE-TV.md`. Esta versión evita reconstruir toda la interfaz al cambiar de categoría, filtra los catálogos M3U en segundo plano y reduce el trabajo de renderizado de los efectos neón y del banner animado.
