# CHIMBA TV 2.3.1 – Corrección de compilación

## Corrección
- Se eliminó `channelGrid.setItemsCanFocus(true)` de `MainActivity`.
- `GridView` no ofrece ese método en el API utilizado; por eso Javac detenía la compilación.
- Las tarjetas de canales siguen siendo enfocables individualmente mediante `ChannelAdapter`, por lo que se conserva la navegación D-pad prevista.

## Versión
- `versionCode`: 7
- `versionName`: 2.3.1

## Nota de validación
El ZIP fue verificado y contiene el cambio. La compilación local no pudo ejecutarse en este entorno porque el wrapper necesita descargar Gradle y no hay conectividad a `services.gradle.org`. La verificación definitiva debe hacerse en GitHub Actions.
