#include <SoftwareSerial.h>

#define INTERRUPPIN 3
#define buzzPin 13
/*
Arduino/hardware/arduino/variants
static const uint8_t A0 = 14;
static const uint8_t A1 = 15;
static const uint8_t A2 = 16;
static const uint8_t A3 = 17;
static const uint8_t A4 = 18;
...
static const uint8_t A7 = 21;
*/
#define numberBit1 A1 //15
#define numberBit2 A2 //16
#define numberBit3 A3 //17
#define numberBit4 A4 //18
#define slaveCommandPin 2
#define buttonPin A5
#define analogPin A0

const byte numPins = 4;
byte pins[] = {15,16,17,18};

enum STATE {NORMAL, WARNING};
STATE state = NORMAL;
boolean changeMode = false;
boolean msg_P = false;
boolean msg_E = false;
boolean buttonPressed = false;

uint8_t mode = 0;
uint8_t modeMem = 0;
int adcValue = 0;
int val = 0;
uint8_t i = 0;
uint8_t j = 0;
uint8_t mess = 0;

/*
* Interrupt Handler
* make signal to android, warning phone just has come to new card's position
*/
void makeSignal(){
  Serial.write('0');
}

void setup() {
  // put your setup code here, to run once:

  pinMode(INTERRUPPIN, INPUT);
  pinMode(buzzPin, OUTPUT);
  digitalWrite(buzzPin, HIGH);
  delay(200);
  digitalWrite(buzzPin, LOW);
  delay(200);
  digitalWrite(buzzPin, HIGH);
  delay(100);
  digitalWrite(buzzPin, LOW);
  delay(50);
  digitalWrite(buzzPin, HIGH);
  delay(100);
  digitalWrite(buzzPin, LOW);
  delay(100);
  digitalWrite(buzzPin, HIGH);
  delay(100);
  digitalWrite(buzzPin, LOW);
  
  pinMode(numberBit1, OUTPUT);
  pinMode(numberBit2, OUTPUT);
  pinMode(numberBit3, OUTPUT);
  pinMode(numberBit4, OUTPUT);
  pinMode(slaveCommandPin, OUTPUT);
  pinMode(buttonPin, INPUT);
  pinMode(analogPin, INPUT);
  for(i = 4; i <= 12; i++){
    pinMode(i, OUTPUT);
    }

  for(i = 4; i <= 12; i++){
      digitalWrite(i, HIGH);
      delay(100);
  }

  
  
  /*  
  for(i = 4; i <= 12; i++){
      for(j = 4; j <= i; j++){
        digitalWrite(j, HIGH);
        }
      delay(100);
    }
  */
  adcValue = analogRead(analogPin);
  if ( adcValue < 38)
    mode = 12;
  else if (adcValue < 173)
    mode = 11;
  else if (adcValue < 291)
    mode = 10;
  else if (adcValue < 393)
    mode = 9;
  else if (adcValue < 517)
    mode = 8;
  else if (adcValue < 660)
    mode = 7;
  else if (adcValue < 768)
    mode = 6;
  else if (adcValue < 893)
    mode = 5;
  else
    mode = 4;
  modeMem = mode;
  for(i = 12; i > mode; i--){
    digitalWrite(i, LOW);
    delay(100);
    }
  Serial.begin(9600);
  attachInterrupt(digitalPinToInterrupt(INTERRUPPIN), makeSignal, RISING);
  digitalWrite(slaveCommandPin, LOW);
  digitalWrite(buzzPin, LOW);  
  delay(1000);
}

void loop() {
  // put your main code here, to run repeatedly:
  // refresh variables and state ================================================================ > read sensor and button to refresh
  // 1. update changeMode
  adcValue = analogRead(analogPin);
  if ( adcValue < 38)
    mode = 12;
  else if (adcValue < 173)
    mode = 11;
  else if (adcValue < 291)
    mode = 10;
  else if (adcValue < 393)
    mode = 9;
  else if (adcValue < 517)
    mode = 8;
  else if (adcValue < 660)
    mode = 7;
  else if (adcValue < 768)
    mode = 6;
  else if (adcValue < 893)
    mode = 5;
  else
    mode = 4;
  if(mode != modeMem){
    changeMode = true;
    modeMem = mode;
    }
  else{
    changeMode = false;
    }
  // 2. update mess_P and mess_E
  if(Serial.available() > 0){
    mess = Serial.read();
    if(mess == '0'){
      msg_E = true;
      }
    else if(mess == '1'){
      msg_P = true;
      }
  }
  else{
    msg_P = false;
    msg_E = false;
    }
  // 3. update buttonPressed
  val = digitalRead(buttonPin);
  if(val == 1){
    buttonPressed = true;
    }
  else{
    buttonPressed = false;
    }
    
  // action ======================================================================================== > follows variable and state
  // 1. changeMode 
  if(changeMode){
      for(i = 4; i <= 12; i++){
        digitalWrite(i,LOW);     
      }
      for(i = 4; i <= mode; i++){
        digitalWrite(i,HIGH);     
      }
  }
  // 2. mess_P and mess_E
  if(msg_P){
    // send command "next" to slave
    sendCommand(0);
    }
  if(msg_E){
    // turn on buzz and set state = WARNING
    digitalWrite(buzzPin, HIGH);
    state = WARNING;
    }
  // 3. buttonPressed and state
  
  if(buttonPressed){
    if(state == NORMAL){
      //send command "start" to slave
      sendCommand(mode - 3);
      }
    else if(state == WARNING){
      // send command "next" to slave, turn off buzzer and set state to NORMAL
      sendCommand(0);
      digitalWrite(buzzPin, LOW);
      state = NORMAL;
      }
    }    
}

/*
  list code and meaning:
  0: next
  1: mode = 1 and start if slave is in home
  2: mode = 2 and start if slave is in home
  3: mode = 3 and start if slave is in home
  ...
  9: mode = 9 and start if slave is in home

  just send mode from 0 to 9
*/
void sendCommand(uint8_t code){
  // change output
  byte state = 0;
  for (byte i = 0; i < numPins; i ++){
      state = bitRead(code, i);
      digitalWrite(pins[i], state);
    }
  delay(200);
  // make signal
  digitalWrite(slaveCommandPin, HIGH);
  delay(100); 
  digitalWrite(slaveCommandPin, LOW);
}

