#include <Arduino_FreeRTOS.h>
#include "AccelStepper.h"
#include "MultiStepper.h"
#include <SoftwareSerial.h>

void TaskUartRead(void *pvParameters);
String storedData = "";
void receivedSignal();
void homeingCycle();

#define softwareSerialRX 12
#define softwareSerialTX 13
SoftwareSerial mySerial(softwareSerialRX, softwareSerialTX);

#define makeSignalPin 5

#define numberBit1 A0 //14
#define numberBit2 A1 //15
#define numberBit3 A2 //16
#define numberBit4 A3 //17

const byte numPins = 4;
byte pins[] = {14,15,16,17};

#ifndef __AVR_ATmega328P__
#error Oops! Make sure you have 'Arduino Duemilanove w/ ATMega328' selected from the 'Tools -> Boards' menu.
#endif

#define NANO

#ifdef NANO
#define X_STEP_PIN 7 //#define Z_STEP_PIN 7
#define Y_STEP_PIN 6

#define X_DIR_PIN 4 // #define Z_DIR_PIN 4
#define Y_DIR_PIN 3

//============================================== interrupt
#define INTERRUPPIN 2
#define LEDPIN 5
volatile boolean ledOn = false;
char c = 'a';
int command = -1;
int commandMem = -1;
String readString;
uint8_t initial = 1;

#define JOYSTICK_X A6
#define JOYSTICK_Y A7
#endif
#ifdef UNO
#define X_STEP_PIN 2
#define Y_STEP_PIN 3
#define Z_STEP_PIN 4
#define X_DIR_PIN 5
#define Y_DIR_PIN 6
#define Z_DIR_PIN 7/*
#define X_STEP_PIN 5
#define Y_STEP_PIN 6
#define Z_STEP_PIN 7
#define X_DIR_PIN 2
#define Y_DIR_PIN 3
#define Z_DIR_PIN 4*/
#define JOYSTICK_X A4
#define JOYSTICK_Y A5
#endif

#define XY_ENABLE_PIN 8
#define Z_ENABLE_PIN -1

#define X_MIN_ENDSTOP 9 // investigate whats the deal with the asterisk there
#define Y_MIN_ENDSTOP 10
#define Z_MIN_ENDSTOP 11

#define MICRO_STEP 4
//#define STEP_PER_MM 20.00
#define STEP_PER_MM 5.00

#define HOME_X
#define HOME_Y

#define BALANCE_COMMAND 2
#define MOVE_COMMAND    3

#define BOARDID 7

AccelStepper stepperX(1, X_STEP_PIN, X_DIR_PIN);// pin step, pin dir
AccelStepper stepperY(1, Y_STEP_PIN, Y_DIR_PIN);// pin step, pin dir
MultiStepper steppers;
//int speedX, maxSpeedX = STEP_PER_MM*1500, accelX = STEP_PER_MM*600, homeSpeedX = STEP_PER_MM*50;
//int speedY, maxSpeedY = STEP_PER_MM*1500, accelY = STEP_PER_MM*600, homeSpeedY = STEP_PER_MM*50;
float speedX, maxSpeedX = STEP_PER_MM*1200, accelX = STEP_PER_MM*320, homeSpeedX = STEP_PER_MM*80;
float speedY, maxSpeedY = STEP_PER_MM*1200, accelY = STEP_PER_MM*320, homeSpeedY = STEP_PER_MM*80;
float middleX = 25, middleY = 25;
long distance[2];
int joystickVal_X, joystickVal_Y;

int speedLevel[5] = { 
                      STEP_PER_MM*16*4,
                      STEP_PER_MM*60*4,
                      STEP_PER_MM*80*4,
                      STEP_PER_MM*120*4,
                      STEP_PER_MM*150*4
                      };
int joyStickLevel[5] = {100,110,120,130,140};
int levelMax = 5;
int lv, tmpX, tmpY;

String readStr, str;
char data[100];
float varParse[20];
int index;
bool endCommand;
float angleTmp;

long lastSendTime;

int mess = 0;

//============================================================ make signal to master
void makeSignal(){
    digitalWrite(makeSignalPin, HIGH);
    delay(100);
    digitalWrite(makeSignalPin, LOW);
}

//============================================================ interrupt handle
void receivedSignal()
{   
  uint8_t mess = 0;
  uint8_t state = 0;  
  for( byte i = 0; i < numPins; i++){
      state = digitalRead(pins[i]);
      mess = mess + state*pow(2,i);
    }  
  command = mess;
}

int rows = 6;
int colums = 5;
float XO = 83;
float YO = 55;

float X = 43;
float Y = 54;
int i = 0;
int j = 0;

//+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++ SET UP
void setup() {
  Serial.begin(9600);
  mySerial.begin(9600);

  pinMode(makeSignalPin, OUTPUT);
  pinMode(XY_ENABLE_PIN, OUTPUT); // Enable
  pinMode(X_MIN_ENDSTOP, INPUT);
  pinMode(Y_MIN_ENDSTOP, INPUT);
  
  pinMode(INTERRUPPIN, INPUT);
  pinMode(LEDPIN, OUTPUT);
  
  pinMode(JOYSTICK_X, INPUT);
  pinMode(JOYSTICK_Y, INPUT);

  digitalWrite(makeSignalPin, LOW);
  digitalWrite(XY_ENABLE_PIN, LOW); // Dặt Enable xuống low để khởi động động cơ
  digitalWrite(LEDPIN, LOW);

  for(byte i = 0; i < numPins; i++){
      pinMode(i, INPUT);
    }
  stepperX.setMaxSpeed(maxSpeedX);
  stepperX.setAcceleration(accelX);
  
  stepperY.setMaxSpeed(maxSpeedY);
  stepperY.setAcceleration(accelY);
  
  steppers.addStepper(stepperX);
  steppers.addStepper(stepperY);
    
  
  homeingCycle();
  
  attachInterrupt(0, receivedSignal, RISING);
}

//--------------------------------------------------------------------------------------->>> LOOP 
void loop() {

  if(initial == 1){
    command = -1;
    initial = 0;
  }
    
  if(command != -1 && command != 0)
  {    
    commandMem = command;
    stepperX.moveTo(stepperX.currentPosition() + XO*STEP_PER_MM);
    stepperY.moveTo(stepperY.currentPosition() + YO*STEP_PER_MM);
    stepperX.runToPosition();
    stepperY.runToPosition();
    command = commandMem; // sometimes, command value is set to 0 by android app. So you must reset it's value before start reading new card
    makeSignal();
    
    while(1){
      Serial.println("-");
      if(command == 0){
          Serial.println(".");
          command = commandMem;
          break;
      }
    }

    for(i = 0; i < rows; i++)
    {
      for(j = 0; j <(colums-1); j++)
      {
        if(i%2 == 0) // hang chan .... dau doc di sang trai
        {
          //Serial.println("1");
          stepperX.moveTo(stepperX.currentPosition() + X*STEP_PER_MM);
          stepperX.runToPosition();
          makeSignal();
          command = commandMem; // sometimes, command value is set to 0 by android app. So you must reset it's value before start reading new card
          while(1){
            Serial.println("-");
            if(command == 0){
                Serial.println(".");
                command = commandMem;
                break;
            }
          }
        }
        else // hang le ... dau doc di sang phai
        {
          stepperX.moveTo(stepperX.currentPosition() - X*STEP_PER_MM); 
          stepperX.runToPosition();
          makeSignal();
          command = commandMem; // sometimes, command value is set to 0 by android app. So you must reset it's value before start reading new card
          while(1){
            Serial.println("-");
            if(command == 0){
                Serial.println(".");
                command = commandMem;
                break;
            }
          }
        }      
      }
      if(i != (rows-1)) // neu hang hien tai khac hang cuoi
      { // chi thuc hien khi khong la hang cuoi
        stepperY.moveTo(stepperY.currentPosition() + Y*STEP_PER_MM);
        stepperY.runToPosition();  
        makeSignal(); 
        command = commandMem; // sometimes, command value is set to 0 by android app. So you must reset it's value before start reading new card         
        while(1){
            Serial.println("-");
            if(command == 0){
                Serial.println(".");
                command = commandMem;
                break;
            }
          }
      }              
    }
    
    homeingCycle();
    command = -1;
  }
}
/*
 * 7,3,x,y;
 */
void irControlHandle() {
  readStr = "";
  endCommand = false;
  index = 0;
  while (!endCommand) {
    //delay(3);  //delay to allow buffer to fill 
    if (Serial.available() >0) {
      char c = Serial.read();  //gets one byte from serial buffer
      if (int(c) > 42 && int(c) < 59) {
        data[index++] = c; //makes the string readStr
#ifdef DEBUG_PRINT
        Serial.print(c);
#endif
      } else if (c == 59) {
        endCommand = true;
#ifdef DEBUG_PRINT
        Serial.println(';');
        Serial.print("Str: ");
        Serial.println(index);
#endif
      }
    } 
  }
  str = "";
  lv = 0;
  for (int i = 0; i < index; i++) {
    if (data[i] == ',') {
      varParse[lv++] = str.toFloat();
#ifdef DEBUG_PRINT
      Serial.println(varParse[lv-1]);
#endif
      str = "";
    } else if (i == index - 1) {
      str = str + data[i];
      varParse[lv++] = str.toFloat();
#ifdef DEBUG_PRINT
      Serial.println(varParse[lv-1]);
#endif
    } else {
      str = str + data[i];
    }
  }
  if (varParse[0] == BOARDID) {
    if (lv == 3 && varParse[1] == BALANCE_COMMAND) {
      angleTmp = varParse[2];
      stepperY.move(angleTmp*STEP_PER_MM);
#ifdef DEBUG_PRINT
      Serial.print("Balance command: ");
      Serial.println(stepperY.targetPosition());
#endif
      stepperY.runToPosition();
      stepperY.setCurrentPosition(0);
    } else if (lv == 4 && varParse[1] == MOVE_COMMAND) {
      distance[0] = varParse[2]*STEP_PER_MM;
      distance[1] = varParse[3]*STEP_PER_MM;
      steppers.moveTo(distance);
#ifdef DEBUG_PRINT
      Serial.print("Move cmd: ");
      Serial.print(varParse[2]);
      Serial.print(" - ");
      Serial.println(varParse[3]);
#endif
      steppers.runSpeedToPosition();
    } else {
#ifdef DEBUG_PRINT
      Serial.print("Command invalid: ");
      Serial.println(varParse[1]);
#endif
    }
  } else if (lv == 1 && varParse[0] == 1) {
      Serial.print(BOARDID);
      Serial.println(";");
  } else {
#ifdef DEBUG_PRINT
    Serial.print("Board invalid: ");
    Serial.println(varParse[0]);
#endif
  }
#ifdef DEBUG_PRINT
  Serial.println("End parse");
#endif
}

// ====================================================================================================================================================
void homeingCycle() {
  stepperX.setMaxSpeed(homeSpeedX); // Set max speed of stepper X = STEP_PER_MM*50 = 20*50
  stepperY.setMaxSpeed(homeSpeedY); // Set max speed of stepper Y = STEP_PER_MM*50 = 20*50
  stepperX.move(30); // move to Current position + 30
  stepperY.move(30);
  for (int i = 0; i < 20; i++) {
    stepperX.run();
    stepperY.run();
  }
  stepperX.moveTo(8000*STEP_PER_MM);
  stepperY.moveTo(8000*STEP_PER_MM);
  
  bool xmin = HIGH, ymin = HIGH;
  //while(1) stepperX.run();
  lastSendTime = millis();
  while (xmin == HIGH || ymin == HIGH)
  {
      xmin = digitalRead(X_MIN_ENDSTOP);
      ymin = digitalRead(Y_MIN_ENDSTOP);
            
      if (xmin == HIGH) {
        stepperX.moveTo(stepperX.currentPosition()-100);
        stepperX.run();
      } 
      else 
      {
        stepperX.stop();
      }
      
      if (ymin == HIGH) 
      {
        stepperY.moveTo(stepperY.currentPosition()-100);
        stepperY.run();
      } 
      else 
      {
        stepperY.stop();
      }
  }

    stepperX.setCurrentPosition(0);
    stepperX.setMaxSpeed(homeSpeedX);
    stepperY.setCurrentPosition(0);
    stepperY.setMaxSpeed(homeSpeedY);

 
}
// ====================================================================================================================================================
void balanceYaxis() {
  
}

void joystickHandle() {
  speedX = 0;
  speedY = 0;
  tmpX = -(analogRead(JOYSTICK_X) - 512);
  tmpY = analogRead(JOYSTICK_Y) - 512;
  //if (digitalRead(X_MIN_ENDSTOP) == HIGH)
  //  stepperX.run();
  //if (digitalRead(Y_MIN_ENDSTOP) == HIGH)
  //  stepperY.run();
  joystickVal_X = abs(tmpX);
  joystickVal_Y = abs(tmpY);
  lv = 4;
  while (lv >= 0) {
    if (joystickVal_X > joyStickLevel[lv])
    {
      speedX = speedLevel[lv];
      break;
    }
    lv--;
  }
  stepperX.setMaxSpeed(speedX);
  lv = 4;
  while (lv >= 0) {
    if (joystickVal_Y > joyStickLevel[lv]) 
    {
      speedY = speedLevel[lv];
      break;
    }
    lv--;
  }
  stepperY.setMaxSpeed(speedY);
  if (speedX == 0 || digitalRead(X_MIN_ENDSTOP) == LOW) {
    stepperX.stop();
    stepperX.moveTo(stepperX.targetPosition()-stepperX.distanceToGo());
    //if (digitalRead(X_MIN_ENDSTOP) == LOW) Serial.println("X END STOP ACTIVE");
  } else {
    if (tmpX > 0) {
      stepperX.move(100);
      //stepperX.moveTo(stepperX.currentPosition()+100);
    } else {
      stepperX.move(-100);
      //stepperX.moveTo(stepperX.currentPosition()-100);
    }
    stepperX.run();
  }
  if (speedY == 0 || digitalRead(Y_MIN_ENDSTOP) == LOW) {
    stepperY.stop();
    stepperY.moveTo(stepperY.targetPosition()-stepperY.distanceToGo());
    //if (digitalRead(Y_MIN_ENDSTOP) == LOW) Serial.println("Y END STOP ACTIVE");
  } else {
    if (tmpY > 0) {
      stepperY.move(100);
      //stepperY.moveTo(stepperY.currentPosition()+100);
    } else {
      stepperY.move(-100);
      //stepperY.moveTo(stepperY.currentPosition()-100);
    }
    stepperY.run();
  }
  //steppers.run();

  Serial.print(BOARDID);
  Serial.print(",");
  //Serial.print(tmpX);
  //Serial.print(" - ");
  //Serial.print(tmpY);
  //Serial.print(" - ");
  
  //Serial.print(stepperX.maxSpeed());
  //Serial.print(" - ");
  //Serial.print(stepperY.maxSpeed());
  //Serial.print(" - ");
  Serial.print(stepperX.currentPosition()/STEP_PER_MM - middleX);
  Serial.print(",");
  Serial.println(stepperY.currentPosition()/STEP_PER_MM - middleY);
  //Serial.print(" - ");
  //Serial.print(stepperX.distanceToGo());
  //Serial.print(" - ");
  //Serial.println(stepperY.distanceToGo());
}

void testDistance() {
  long round1[] = {40*STEP_PER_MM, 40*STEP_PER_MM};
  long round2[] = {20*STEP_PER_MM, 20*STEP_PER_MM};
  long round3[] = {0,0};
  while (1)
  {
    Serial.println("32mm - 1 round");
    stepperX.setMaxSpeed(MICRO_STEP*600);
    stepperY.setMaxSpeed(MICRO_STEP*600);
    //stepperX.moveTo(32*STEP_PER_MM);
    //stepperY.moveTo(32*STEP_PER_MM);
    steppers.moveTo(round1);
    steppers.runSpeedToPosition();
    delay(1000);

    Serial.println("16mm - 0.5 round");
    stepperX.setMaxSpeed(MICRO_STEP*300);
    stepperY.setMaxSpeed(MICRO_STEP*300);
    //stepperX.moveTo(16*STEP_PER_MM);
    //stepperY.moveTo(16*STEP_PER_MM);
    steppers.moveTo(round2);
    steppers.runSpeedToPosition();
    delay(1000);

    Serial.println("16mm - 0.5 round");
    stepperX.setMaxSpeed(MICRO_STEP*300);
    stepperY.setMaxSpeed(MICRO_STEP*300);
    //stepperX.moveTo(16*STEP_PER_MM);
    //stepperY.moveTo(16*STEP_PER_MM);
    steppers.moveTo(round3);
    while (stepperX.distanceToGo() > 0 || stepperY.distanceToGo() > 0)
      steppers.run();
    delay(1000);
  }
}

void TaskUartRead(void *pvParameters) {
  
  for (;;)
  {
     if( Serial.available() ){ // if new data is coming from the HW Serial
       while(Serial.available())          // reading data into char array 
       {
         delay(2); // delay for sure all datas are come
         char inChar = Serial.read();
         storedData += inChar;
       }
       Serial.println(storedData);
       storedData="";
     }
     vTaskDelay(100);
  }
}

//TaskControlStepper
void TaskControlStepper(void *pvParameters) {
  homeingCycle();
  for (;;)
  {
     vTaskDelay(1);
  }
}
