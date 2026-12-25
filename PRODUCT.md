# Product: Athoox Auto

## Qué es

Cuadro de instrumentos, lanzador y copiloto por voz para la radio Android de cualquier coche, sin conexión con el vehículo. Bifurcado de Athoox para BMW F30. Uso personal de Israel y sus conocidos: se reparte por APK y cada uno pone sus claves de API en Ajustes.

## Para quién y dónde

- Conductor (y a veces acompañante) mirando de reojo durante la marcha, a 60–80 cm, de día con sol directo y de noche.
- Se maneja con el dedo y con la voz («Athoox…»); también con mando o botones, si la radio los manda como teclas.
- Varios conductores, cada uno con sus ajustes; uno es el administrador (rol «Zeus»).

## Qué tiene que hacer bien

1. Mostrar la velocidad por GPS y la potencia estimada de forma legible al instante, diciendo siempre que la potencia es una estimación.
2. Avisar (radares, curvas, viento, mantenimiento) por voz sin distraer.
3. Dar acceso rápido a navegación, música, radio por internet, teléfono y ajustes.
4. No enseñar datos que no tiene: sin fuente, no hay rpm, marcha, combustible ni autonomía.

## Restricciones

- Hardware muy variado: Android 8 o posterior, pantallas de 1024×600 a 2000×1200, a menudo con poca GPU. Sin root.
- Sin GPS no hay velocidad: se enseña `--`.
- El acelerómetro solo se usa si cuadra con el GPS.
- OBD-II más adelante, como otra `VehicleDataSource`.
- Sin APIs de pago obligatorias; las opcionales (Google Cloud TTS, Gemini, SerpApi), con la clave de cada usuario.
- Sin base de datos: SharedPreferences (JSON), ficheros internos y caché.
- Idioma de la interfaz y de la voz: español.

## Personalidad

Precisa, técnica y con un punto de humor (el asistente habla como TARS). Visualmente, metal, cristal y luz, sin logotipos de ninguna marca.

## Platform

android
