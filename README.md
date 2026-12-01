# Puerta Automática IoT — Android + ESP32

Proyecto de demostración académica en Kotlin, Jetpack Compose y ESP32. La vista **Operador** está preparada para comunicarse por Bluetooth LE con un ESP32 físico usando el firmware incluido. La vista **Administrador** conserva funcionalidades simuladas de la demo (Wi-Fi/HTTPS, ajustes, operadores e historial); no usa backend real.

## 1. Componentes

- ESP32 DevKit V1
- Sensor ultrasónico HC-SR04
- Servomotor SG90
- Protoboard MB-102, jumpers y resistencias de 1 kΩ y 2 kΩ/2,2 kΩ
- Fuente regulada de 5 V para el servo (recomendado 1 A o más)

## 2. Montar y programar el ESP32

Sigue el esquema de `docs/Esquema_ESP32_HC-SR04_SG90.png` y las instrucciones de `docs/CONEXION_FISICA_ESP32.md`. Es importante colocar el divisor de voltaje entre ECHO y GPIO 18: **no conectes ECHO directamente al ESP32**.

Pines usados:

| Componente | ESP32 |
|---|---|
| HC-SR04 TRIG | GPIO 23 |
| HC-SR04 ECHO | GPIO 18, a través del divisor de voltaje |
| HC-SR04 VCC | 5V/VIN |
| HC-SR04 GND | GND |
| SG90 señal | GPIO 19 |
| SG90 rojo | 5 V regulados |
| SG90 marrón/negro | GND común |

1. Instala Arduino IDE 2.x.
2. En Boards Manager instala **esp32 by Espressif Systems**, versión **2.0.17** (el sketch usa la API BLE clásica de esa rama).
3. En Library Manager instala **ESP32Servo**.
4. Abre `docs/PuertaESP32_BLE.ino`.
5. Selecciona **ESP32 Dev Module**, el puerto correcto y sube el programa.
6. Abre Serial Monitor a 115200 baudios. Debes ver lecturas del sensor y el mensaje de inicio BLE.

No alimentes el servo desde 3V3. Se recomienda una fuente externa regulada de 5 V; comparte GND con el ESP32. No unas el positivo de esa fuente externa con 5V/VIN de la placa mientras el ESP32 está conectado por USB.

## 3. Abrir la app en Android Studio

1. Descomprime el ZIP.
2. Abre la carpeta raíz `PuertaAutomaticaAndroid` (la que contiene `settings.gradle.kts`).
3. Usa JDK 17 y espera Gradle Sync; la primera sincronización necesita Internet.
4. Conecta un teléfono Android o usa un dispositivo físico. BLE no funciona en el emulador Android común.
5. Pulsa Run para instalar la app o genera APK mediante **Build > Build Bundle(s)/APK(s) > Build APK(s)**.

## 4. Probar la conexión física

Credenciales:

| Perfil | Usuario | Contraseña |
|---|---|---|
| Administrador | `admin` | `admin123` |
| Operador | `operador` | `operador123` |

1. Activa Bluetooth en el teléfono.
2. Inicia sesión como **Operador**.
3. Pulsa **Buscar y conectar ESP32** y concede los permisos que Android solicite.
4. El teléfono debe encontrar `PuertaESP32`.
5. La app muestra distancia medida por HC-SR04 y estado recibido desde el ESP32.
6. Prueba ABRIR, CERRAR y DETENER con el servo sin carga mecánica.
7. Acerca un objeto a 15 cm o menos y prueba CERRAR: el ESP32 debe rechazar la orden mientras detecta el obstáculo.

En caso de no encontrar el módulo, revisa que el firmware esté cargado, el Serial Monitor muestre el inicio de BLE, Bluetooth esté activado y los permisos estén concedidos. Android 8–11 puede requerir activar también Ubicación para escanear BLE.

## 5. Qué está conectado y qué sigue simulado

- **Real en el perfil Operador:** búsqueda BLE, conexión GATT, envío de `OPEN`, `CLOSE`, `STOP`, notificaciones de estado y distancia del HC-SR04.
- **Simulado en el perfil Administrador:** conexión Wi-Fi/HTTPS, configuración remota, gestión de operadores e historial compartido.
- **No implementado:** backend, registro/autorización criptográfica de operadores, HMAC y protección anti-repetición, sincronización entre móviles, finales de carrera, botón de emergencia, motor/puerta física ni seguridad industrial certificada.

El perfil BLE de esta evaluación usa comandos de texto sin autenticación criptográfica. Sirve para demostrar comunicación y control de un servo de maqueta, no para accionar una puerta real ni para presentarlo como sistema de alta seguridad. Nunca pruebes el servo unido a un mecanismo que pueda atrapar dedos o golpear a una persona.
