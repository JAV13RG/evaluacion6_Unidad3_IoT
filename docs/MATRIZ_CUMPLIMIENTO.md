# Matriz de cumplimiento de la retroalimentación

| Criterio | Implementación en esta entrega | Dependencia / evidencia pendiente |
|---|---|---|
| 2.1.1.1 Login con credenciales | Pantalla de acceso con usuario, contraseña y selección de rol. El backend autentica y devuelve token y rol. | Configurar el backend HTTPS y probar credenciales válidas/inválidas y bloqueo de intentos del lado servidor/controlador. |
| 2.1.1.2 Monitoreo y Activador con Material Design | Pantalla de monitoreo/configuración para administrador y pantalla de activación BLE para operador, construidas con Jetpack Compose y Material 3. | Capturas desde dos teléfonos reales y validación de estados contra el ESP32. |
| UML y Connextra | Diagrama de casos de uso gráfico y 15 historias de usuario en formato Connextra. | Incluirlos en la versión final del informe académico. |
| 2.1.2.3 Conectividad híbrida | Wi-Fi/HTTPS para monitoreo, eventos, configuración y operadores del administrador. BLE GATT local para operador y comandos de apertura/cierre/detención. | Desplegar API y adaptar el firmware ESP32 al contrato y UUID definidos. |
| 2.1.2.4 Solución efectiva | El administrador puede consultar y gestionar configuración sin estar junto a la puerta. El accionamiento físico permanece local y no se expone por Internet. | Demostrar monitoreo fuera del alcance BLE y cambios de configuración aplicados por el ESP32. |
| 2.1.3.5 Seguridad IoT / OT | HTTPS, roles, secretos individuales, HMAC-SHA256, desafío de un uso, contador persistente, rangos validados en el controlador y separación de seguridad física. | Revisar firmware, políticas de backend, emparejamiento cifrado y controles físicos. No es una certificación ISO/IEC. |
| 2.1.4.8 Estabilidad y eficiencia | Cola serial de operaciones GATT, reconexión manual, permisos por versión Android, telemetría por sondeo HTTPS y manejo de errores. | Ejecutar las pruebas de aceptación en `CONTRATO_INTEGRACION.md` y registrar resultados reales. |

## Pruebas a registrar antes de afirmar que cumple completamente

- [ ] Admin inicia sesión y consulta estado desde fuera del alcance Bluetooth.
- [ ] Admin cambia un parámetro; ESP32 recibe, valida y confirma el cambio.
- [ ] El sistema rechaza intentos de apertura remota del administrador.
- [ ] Operador autorizado encuentra el ESP32 por BLE y abre/cierra/detiene localmente.
- [ ] Segundo Android recibe cambios de estado publicados por el controlador/backend.
- [ ] Operador revocado no puede accionar la puerta.
- [ ] Se rechaza un comando repetido, una firma alterada y un desafío vencido.
- [ ] Se ejecutan pruebas de obstrucción, paro de emergencia y pérdida de conexión sin poner en riesgo a una persona.
- [ ] Se prueba Android 11 o anterior y Android 12 o superior, incluyendo permisos denegados.

**Estado real de esta entrega:** código fuente y contratos definidos; compilación APK, backend, firmware y pruebas con hardware no ejecutados porque esos componentes/configuraciones no fueron proporcionados y el entorno no dispone del SDK Android/Gradle.
