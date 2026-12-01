# Conexión física para la demostración BLE

## Componentes

- ESP32 DevKit V1 (ESP32 clásico con BLE)
- HC-SR04
- Servo SG90
- Protoboard MB-102 y jumpers
- Resistencia de 1 kΩ y resistencia de 2,0 kΩ o 2,2 kΩ
- Alimentación regulada de 5 V para el servo (recomendado 1 A o más)

## Cableado

| Elemento | Conectar a |
|---|---|
| ESP32 5V/VIN (cuando la placa recibe USB) | Carril rojo de la MB-102 |
| ESP32 GND | Carril azul de la MB-102 |
| HC-SR04 VCC | Carril rojo (+5 V) |
| HC-SR04 GND | Carril azul (GND) |
| HC-SR04 TRIG | ESP32 GPIO 23 |
| HC-SR04 ECHO | Entrada del divisor de voltaje indicado abajo |
| SG90 señal naranja/amarilla | ESP32 GPIO 19 |
| SG90 rojo | +5 V regulados de una fuente adecuada |
| SG90 marrón/negro | GND común con el ESP32 |

No usar el pin 3V3 del ESP32 para alimentar el HC-SR04 ni el servo. Identificar los terminales por las letras impresas en cada módulo; no asumir el orden físico.

## Divisor de voltaje obligatorio para ECHO

El pin ECHO del HC-SR04 puede entregar 5 V y no debe conectarse directamente a un GPIO del ESP32.

```text
HC-SR04 ECHO ---- [ 1 kΩ ] ----+---- ESP32 GPIO 18
                               |
                            [ 2,2 kΩ ]
                               |
                              GND
```

Con 1 kΩ arriba y 2,2 kΩ abajo la salida es aproximadamente 3,44 V. También se puede usar 2 kΩ abajo (aproximadamente 3,33 V). Verificar los colores de las resistencias antes de montar: 1 kΩ = marrón-negro-rojo; 2,2 kΩ = rojo-rojo-rojo; 2 kΩ = rojo-negro-rojo (código de cuatro bandas).

## Alimentación del servo

La opción recomendada es una fuente regulada de 5 V capaz de entregar al menos 1 A. Conectar el positivo externo solo al cable rojo del servo. Conectar el negativo de esa fuente al GND del ESP32. No unir el positivo de la fuente externa al pin 5V/VIN del ESP32 mientras este está conectado por USB. No usar una pila de 9 V.

Si solo se dispone del USB del PC, primero probar el ESP32 y el HC-SR04 sin el servo. No se garantiza que el puerto USB pueda entregar los picos de corriente del servo; un reinicio o desconexión indica alimentación insuficiente. Nunca alimentar el servo desde 3V3.

## Programar el ESP32

1. Instalar Arduino IDE 2.x.
2. En Boards Manager instalar **esp32 by Espressif Systems**, versión **2.0.17** (el sketch usa la API BLE clásica de esa rama).
3. En Library Manager instalar **ESP32Servo**.
4. Abrir `PuertaESP32_BLE.ino`.
5. Seleccionar placa **ESP32 Dev Module** y el puerto USB correspondiente.
6. Subir el programa y abrir Serial Monitor a 115200 baudios.
7. Deberían aparecer lecturas de distancia y el anuncio de BLE `PuertaESP32`.

## Conectar desde Android

1. Encender Bluetooth del teléfono.
2. Instalar la APK generada desde el proyecto actualizado.
3. Iniciar sesión como operador: `operador` / `operador123`.
4. Pulsar **Buscar y conectar ESP32** y conceder permisos Bluetooth cuando Android los solicite.
5. La pantalla debe mostrar el estado BLE y la distancia HC-SR04.
6. Probar ABRIR, CERRAR y DETENER con el servo sin carga mecánica.
7. Acercar un objeto a 15 cm o menos: el ESP32 debe marcar obstáculo y rechazar la orden CERRAR.

## Perfil BLE de esta demo

Nombre anunciado: `PuertaESP32`.

- Servicio: `12345678-1234-1234-1234-1234567890ab`
- Característica de comando (Write): `12345678-1234-1234-1234-1234567890ac`
- Característica de estado (Read/Notify): `12345678-1234-1234-1234-1234567890ad`
- Cargas aceptadas: `OPEN`, `CLOSE`, `STOP` (UTF-8)
- Estado notificado: `STATE=OPEN;DIST=23.4;OBSTACLE=0` (ejemplo)

**Alcance y seguridad:** este perfil utiliza comandos BLE de texto sin autenticación criptográfica, para comprobar la comunicación física en una evaluación académica. No implementa el HMAC, desafío anti-repetición, provisión individual de operadores, cifrado/apareamiento reforzado ni backend definidos en el contrato conceptual. No es apto para una puerta real ni para un entorno de alta seguridad. El servo es solo una maqueta; el sistema no reemplaza finales de carrera, paro de emergencia ni control de seguridad certificado.
