/*
  ControlAccesoDC - Firmware Fase 5 (Arduino UNO + HC-06 + Servomotor)
  Protocolo Bluetooth SPP (9600 baudios, 1 byte):
    'A' -> Abrir puerta con retorno automatico Fail-Secure (5 segundos)
    'L' -> Activar Lockdown (cierre inmediato + sirena)
    'D' -> Desarmar Lockdown y volver a estado seguro
    'P' -> Ping de verificacion de enlace Bluetooth
  Controles fisicos internos:
    Pin 10 -> Boton de Salida Interna (REX)
    Pin 11 -> Boton de Panico Interno (Lockdown)
*/
#include <Keypad.h>
#include <Wire.h>
#include <LiquidCrystal_I2C.h>
#include <SoftwareSerial.h>
#include <Servo.h>

/*
  Definicion de pines de actuadores y pulsadores internos.
*/
const int pinServo = 2;
const int ledRojo = 3;
const int zumbador = A3;

const int btnSalidaInterna = 10;
const int btnPanicoInterno = 11;

/*
  Angulos mecanicos del servomotor (ajustar segun montaje fisico).
*/
const int ANGULO_CERRADO = 0;
const int ANGULO_ABIERTO = 90;

/*
  Modulo Bluetooth HC-06 en pines 9 (RX) y 12 (TX).
*/
SoftwareSerial bluetooth(9, 12);

/*
  Servomotor de cerradura Fail-Secure.
*/
Servo cerraduraServo;

/*
  Configuracion del teclado matricial 4x4 para contingencia offline.
*/
const byte FILAS = 4;
const byte COLUMNAS = 4;
char teclas[FILAS][COLUMNAS] = {
  {'1', '2', '3', 'A'},
  {'4', '5', '6', 'B'},
  {'7', '8', '9', 'C'},
  {'*', '0', '#', 'D'}
};
byte pinesFilas[FILAS] = {4, 5, 6, 7};
byte pinesColumnas[COLUMNAS] = {8, A0, A1, A2};

Keypad teclado = Keypad(makeKeymap(teclas), pinesFilas, pinesColumnas, FILAS, COLUMNAS);

/*
  Pantalla LCD 16x2 I2C en direccion 0x3F.
*/
LiquidCrystal_I2C lcd(0x3F, 16, 2);

/*
  Credencial de contingencia offline (reemplaza el antiguo "1234").
*/
const String PIN_CONTINGENCIA = "749205";
const int MAX_INTENTOS_FALLIDOS = 3;

/*
  Variables de estado y temporizacion asincrona (sin bloqueos).
*/
bool puertaAbierta = false;
bool alarmaActiva = false;
unsigned long tiempoAperturaInicio = 0;
const unsigned long DURACION_APERTURA_MS = 5000;

unsigned long tiempoAlarmaTono = 0;
bool faseTono = false;

String pinIngresado = "";
int intentosFallidos = 0;

void setup() {
  /*
    Inicializacion de pines, pulsadores internos y puerto serie.
  */
  Serial.begin(9600);
  pinMode(ledRojo, OUTPUT);
  pinMode(zumbador, OUTPUT);
  pinMode(btnSalidaInterna, INPUT_PULLUP);
  pinMode(btnPanicoInterno, INPUT_PULLUP);

  /*
    Inicializacion del servomotor en posicion cerrada (Fail-Secure).
  */
  cerraduraServo.attach(pinServo);
  cerraduraServo.write(ANGULO_CERRADO);

  /*
    Inicializacion del enlace Bluetooth HC-06 a 9600 baudios.
  */
  bluetooth.begin(9600);

  /*
    Inicializacion de la pantalla LCD I2C.
  */
  Wire.begin();
  lcd.init();
  lcd.backlight();

  estadoEspera();
  Serial.println("SISTEMA: ControlAccesoDC iniciado en modo Fail-Secure");
}

void loop() {
  /*
    1. Lectura no bloqueante de comandos de 1 byte desde la App del Guardia.
  */
  if (bluetooth.available() > 0) {
    char comando = bluetooth.read();
    procesarComandoBluetooth(comando);
  }

  /*
    2. Monitoreo de pulsadores fisicos internos (Salida REX y Panico).
  */
  procesarBotonesInternos();

  /*
    3. Autocierre autonomo Fail-Secure tras 5 segundos de apertura.
  */
  if (puertaAbierta && (millis() - tiempoAperturaInicio >= DURACION_APERTURA_MS)) {
    puertaAbierta = false;
    cerraduraServo.write(ANGULO_CERRADO);
    tone(zumbador, 1200, 120);
    estadoEspera();
    Serial.println("SISTEMA: Autocierre Fail-Secure ejecutado");
  }

  /*
    4. Sirena asincrona durante estado de Lockdown.
  */
  if (alarmaActiva) {
    if (millis() - tiempoAlarmaTono >= 300) {
      tiempoAlarmaTono = millis();
      faseTono = !faseTono;
      if (faseTono) {
        tone(zumbador, 1500);
      } else {
        tone(zumbador, 1000);
      }
    }
  }

  /*
    5. Teclado 4x4 activo para contingencia offline o desarme local.
  */
  procesarTecladoContingencia();
}

/*
  Gestiona el boton de salida desde el interior y el boton fisico de panico.
*/
void procesarBotonesInternos() {
  /*
    Prioridad maxima: Boton de panico interno activa Lockdown inmediato.
  */
  if (digitalRead(btnPanicoInterno) == LOW && !alarmaActiva) {
    delay(50);
    if (digitalRead(btnPanicoInterno) == LOW) {
      iniciarEstadoAlarma("Panico Interno");
    }
    return;
  }

  /*
    Boton de salida interna (REX): abre la puerta si no hay Lockdown activo.
  */
  if (digitalRead(btnSalidaInterna) == LOW && !puertaAbierta && !alarmaActiva) {
    delay(50);
    if (digitalRead(btnSalidaInterna) == LOW) {
      concederAcceso("Salida Interna");
    }
  }
}

/*
  Interpreta los 4 comandos del protocolo SPP definidos en ControladorPuerta.kt.
*/
void procesarComandoBluetooth(char comando) {
  if (comando == '\r' || comando == '\n' || comando == ' ') {
    return;
  }

  switch (comando) {
    case 'A':
    case 'a':
      if (!alarmaActiva) {
        concederAcceso("App Guardia BT");
      } else {
        Serial.println("BT: Apertura rechazada (Lockdown activo)");
      }
      break;

    case 'L':
    case 'l':
      iniciarEstadoAlarma("Lockdown Remoto");
      break;

    case 'D':
    case 'd':
      desarmarAlarma();
      break;

    case 'P':
    case 'p':
      ejecutarPing();
      break;

    default:
      Serial.print("BT: Comando desconocido -> ");
      Serial.println(comando);
      break;
  }
}

/*
  Permite apertura de emergencia o desarme de Lockdown mediante PIN de 6 digitos.
  '*' limpia el ingreso, '#' confirma la credencial.
*/
void procesarTecladoContingencia() {
  char tecla = teclado.getKey();
  if (!tecla) {
    return;
  }

  tone(zumbador, 2200, 40);

  if (tecla == '*') {
    pinIngresado = "";
    actualizarLineaPin();
    return;
  }

  if (tecla == '#') {
    if (pinIngresado == PIN_CONTINGENCIA) {
      intentosFallidos = 0;
      pinIngresado = "";
      if (alarmaActiva) {
        desarmarAlarma();
      } else {
        concederAcceso("PIN Contingencia");
      }
    } else {
      pinIngresado = "";
      intentosFallidos++;
      tone(zumbador, 600, 250);

      if (!alarmaActiva && intentosFallidos >= MAX_INTENTOS_FALLIDOS) {
        iniciarEstadoAlarma("Fuerza Bruta");
      } else {
        lcd.setCursor(0, 1);
        lcd.print("PIN Incorrecto  ");
      }
    }
    return;
  }

  if (pinIngresado.length() < 6) {
    pinIngresado += tecla;
    actualizarLineaPin();
  }
}

/*
  Muestra asteriscos en la segunda fila del LCD sin revelar los digitos.
*/
void actualizarLineaPin() {
  lcd.setCursor(0, 1);
  lcd.print("PIN:            ");
  lcd.setCursor(5, 1);
  for (unsigned int i = 0; i < pinIngresado.length(); i++) {
    lcd.print("*");
  }
}

/*
  Abre el servomotor, apaga el LED rojo e inicia el conteo Fail-Secure de 5 s.
*/
void concederAcceso(const char* origen) {
  alarmaActiva = false;
  noTone(zumbador);
  puertaAbierta = true;
  tiempoAperturaInicio = millis();
  intentosFallidos = 0;
  pinIngresado = "";

  digitalWrite(ledRojo, LOW);
  cerraduraServo.write(ANGULO_ABIERTO);
  tone(zumbador, 2000, 150);

  lcd.clear();
  lcd.setCursor(0, 0);
  lcd.print("Acceso Aprobado");
  lcd.setCursor(0, 1);
  lcd.print(origen);

  Serial.print("SISTEMA: Puerta abierta por -> ");
  Serial.println(origen);
}

/*
  Cierra el servomotor inmediatamente y activa alerta visual y sonora.
*/
void iniciarEstadoAlarma(const char* motivo) {
  alarmaActiva = true;
  puertaAbierta = false;
  pinIngresado = "";

  cerraduraServo.write(ANGULO_CERRADO);
  digitalWrite(ledRojo, HIGH);

  lcd.clear();
  lcd.setCursor(0, 0);
  lcd.print("LOCKDOWN ACTIVO!");
  lcd.setCursor(0, 1);
  lcd.print(motivo);

  Serial.print("ALERTA: Lockdown activado -> ");
  Serial.println(motivo);
}

/*
  Silencia la sirena y devuelve la cerradura al estado de reposo bloqueado.
*/
void desarmarAlarma() {
  alarmaActiva = false;
  puertaAbierta = false;
  intentosFallidos = 0;
  pinIngresado = "";

  noTone(zumbador);
  cerraduraServo.write(ANGULO_CERRADO);
  tone(zumbador, 1800, 120);

  lcd.clear();
  lcd.setCursor(0, 0);
  lcd.print("Alarma Desarmada");
  lcd.setCursor(0, 1);
  lcd.print("Estado Seguro");
  delay(1200);

  estadoEspera();
  Serial.println("SISTEMA: Alarma desarmada");
}

/*
  Responde al comando 'P' enviado por el boton "Probar Enlace (Ping)" del Guardia.
*/
void ejecutarPing() {
  bluetooth.println("OK");
  tone(zumbador, 2600, 80);

  if (!alarmaActiva && !puertaAbierta) {
    lcd.setCursor(0, 1);
    lcd.print("Enlace BT: OK   ");
  }

  Serial.println("BT: Ping recibido y respondido");
}

/*
  Estado de reposo seguro con cerradura a 0 grados y LED rojo encendido.
*/
void estadoEspera() {
  digitalWrite(ledRojo, HIGH);
  cerraduraServo.write(ANGULO_CERRADO);
  pinIngresado = "";

  lcd.clear();
  lcd.setCursor(0, 0);
  lcd.print("Data Center DC");
  lcd.setCursor(0, 1);
  lcd.print("Puerta Bloqueada");
}