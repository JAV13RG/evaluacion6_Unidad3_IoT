/*
  Puerta Automatica IoT - ESP32 + HC-SR04 + SG90 + BLE
  Hardware:
    HC-SR04 TRIG -> GPIO 23
    HC-SR04 ECHO -> GPIO 18 THROUGH a voltage divider:
        ECHO -- 1 kOhm --+-- GPIO 18
                         |
                       2.2 kOhm
                         |
                        GND
    HC-SR04 VCC -> 5V/VIN (USB-powered ESP32)
    HC-SR04 GND -> GND
    SG90 signal (orange/yellow) -> GPIO 19
    SG90 red -> regulated 5V supply
    SG90 brown/black -> GND shared with ESP32

  BLE name: PuertaESP32
  Commands to COMMAND_UUID: OPEN, CLOSE, STOP
  STATUS_UUID notifications: STATE=...;DIST=...;OBSTACLE=0/1

  Educational prototype only. Not a certified safety controller.
*/

#include <Arduino.h>
#include <string>
#include <ESP32Servo.h>
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

const int TRIG_PIN = 23;
const int ECHO_PIN = 18;
const int SERVO_PIN = 19;
const float OBSTACLE_LIMIT_CM = 15.0;

const char* SERVICE_UUID = "12345678-1234-1234-1234-1234567890ab";
const char* COMMAND_UUID = "12345678-1234-1234-1234-1234567890ac";
const char* STATUS_UUID  = "12345678-1234-1234-1234-1234567890ad";

Servo doorServo;
BLECharacteristic* statusCharacteristic = nullptr;
volatile bool deviceConnected = false;
volatile bool obstacleDetected = false;
float distanceCm = 999.0;
String doorState = "CLOSED";
unsigned long lastNotifyMs = 0;
unsigned long lastSerialMs = 0;

float measureDistanceCm() {
  digitalWrite(TRIG_PIN, LOW);
  delayMicroseconds(2);
  digitalWrite(TRIG_PIN, HIGH);
  delayMicroseconds(10);
  digitalWrite(TRIG_PIN, LOW);

  const unsigned long duration = pulseIn(ECHO_PIN, HIGH, 30000UL);
  if (duration == 0) return 999.0;
  return (duration * 0.0343f) / 2.0f;
}

void publishStatus() {
  if (!deviceConnected || statusCharacteristic == nullptr) return;
  if (millis() - lastNotifyMs < 500) return;
  lastNotifyMs = millis();

  String message = "STATE=" + doorState + ";DIST=";
  if (distanceCm >= 900.0) {
    message += "NO_ECHO";
  } else {
    message += String(distanceCm, 1);
  }
  message += ";OBSTACLE=";
  message += obstacleDetected ? "1" : "0";

  const std::string payload(message.c_str());
  statusCharacteristic->setValue(payload);
  statusCharacteristic->notify();
}

class DoorServerCallbacks : public BLEServerCallbacks {
  void onConnect(BLEServer* server) override {
    deviceConnected = true;
    Serial.println("Telefono conectado por BLE");
  }

  void onDisconnect(BLEServer* server) override {
    deviceConnected = false;
    Serial.println("Telefono desconectado; reiniciando anuncio BLE");
    BLEDevice::startAdvertising();
  }
};

class DoorCommandCallbacks : public BLECharacteristicCallbacks {
  void onWrite(BLECharacteristic* characteristic) override {
    const std::string received = characteristic->getValue();
    if (received.empty()) return;

    String command = String(received.c_str());
    command.trim();
    command.toUpperCase();
    Serial.print("Comando BLE recibido: ");
    Serial.println(command);

    if (command == "OPEN") {
      doorServo.write(90);
      doorState = "OPEN";
    } else if (command == "CLOSE") {
      if (obstacleDetected) {
        // No cerrar si el sensor detecta un objeto a 15 cm o menos.
        doorState = "BLOCKED";
        Serial.println("Cierre bloqueado: obstaculo detectado");
      } else {
        doorServo.write(0);
        doorState = "CLOSED";
      }
    } else if (command == "STOP") {
      // El servo mantiene su ultima posicion ordenada.
      doorState = "STOPPED";
    } else {
      doorState = "UNKNOWN_COMMAND";
    }
  }
};

void setup() {
  Serial.begin(115200);
  pinMode(TRIG_PIN, OUTPUT);
  pinMode(ECHO_PIN, INPUT);
  digitalWrite(TRIG_PIN, LOW);

  doorServo.setPeriodHertz(50);
  doorServo.attach(SERVO_PIN, 500, 2400);
  doorServo.write(0);

  BLEDevice::init("PuertaESP32");
  BLEServer* server = BLEDevice::createServer();
  server->setCallbacks(new DoorServerCallbacks());

  BLEService* service = server->createService(SERVICE_UUID);

  statusCharacteristic = service->createCharacteristic(
    STATUS_UUID,
    BLECharacteristic::PROPERTY_READ | BLECharacteristic::PROPERTY_NOTIFY
  );
  statusCharacteristic->addDescriptor(new BLE2902());
  statusCharacteristic->setValue("STATE=CLOSED;DIST=NO_ECHO;OBSTACLE=0");

  BLECharacteristic* commandCharacteristic = service->createCharacteristic(
    COMMAND_UUID,
    BLECharacteristic::PROPERTY_WRITE
  );
  commandCharacteristic->setCallbacks(new DoorCommandCallbacks());

  service->start();

  BLEAdvertising* advertising = BLEDevice::getAdvertising();
  advertising->addServiceUUID(SERVICE_UUID);
  advertising->setScanResponse(true);
  advertising->start();

  Serial.println("Sistema listo. Busca PuertaESP32 desde la app BLE.");
}

void loop() {
  distanceCm = measureDistanceCm();
  // Fails safe for this demo: if no echo is received, refuse closing as well.
  obstacleDetected = (distanceCm >= 900.0 || distanceCm <= OBSTACLE_LIMIT_CM);

  if (millis() - lastSerialMs >= 500) {
    lastSerialMs = millis();
    Serial.print("Distancia: ");
    if (distanceCm >= 900.0) Serial.print("sin eco");
    else {
      Serial.print(distanceCm, 1);
      Serial.print(" cm");
    }
    Serial.print(" | Obstaculo: ");
    Serial.print(obstacleDetected ? "SI" : "NO");
    Serial.print(" | Puerta: ");
    Serial.println(doorState);
  }

  publishStatus();
  delay(60);
}
