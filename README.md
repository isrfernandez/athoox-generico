# Athoox Auto

Lanzador, cuadro y asistente de voz para **cualquier radio Android** de coche, sin conexión con el vehículo. Bifurcado de [Athoox para BMW F30](https://github.com/isrfernandez/BMW) en la v1.0.130.

## Qué cambia respecto a la versión del BMW

- **Velocidad por GPS** (efecto Doppler), seguida entre medida y medida con la aceleración del coche (`vehicle/source/SpeedFusion.kt`). Si la radio lleva acelerómetro y cuadra con el GPS, se usa para afinar; si no, se ignora.
- **Potencia estimada** en lugar de revoluciones: sale de la aceleración, la pendiente, el aire y el peso del coche. Es una estimación, no una medida.
- **Ajustes › Conducción › Tu coche**: marca y modelo, peso, potencia máxima, carrocería y CV o kW.
- **Se adapta a la pantalla**: 1920×720, 1280×720, 1024×600, 2000×1200… sin bandas.
- Sin nada de la caja CAN ni de la radio Wondefoo: marcha, rpm, combustible, autonomía, llave, sonido del motor, botones de fábrica ni iDrive original.
- **Resumen del viaje** a los cuatro minutos parado o, si la radio se apaga antes, al volver a arrancar.

Sin GPS (garaje, túnel) no hay velocidad: el cuadro enseña `--` y el mapa sigue un rato con la última conocida.

## Poner en marcha

1. Instala el APK, elige Athoox como pantalla de inicio y da el permiso de ubicación **siempre**.
2. Pon los datos de tu coche en Ajustes › Conducción.
3. Las respuestas con IA y la voz en la nube piden claves propias (Ajustes › Asistente). No van en el código ni en el APK.

## Compilar

`./gradlew assembleRelease` con JDK 21. Paquete `com.athoox.auto`; el espacio de nombres del código sigue siendo `com.cockpitf30` para poder traer mejoras de la versión del BMW.
La clave de firma (`keystore/release.*`) no está en el repositorio; sin ella se firma con la de depuración.

## Más adelante: OBD-II

`VehicleDataSource` es el punto de enganche: un lector ELM327 sería otra fuente que rellena rpm, combustible y marcha en `VehicleState`.
