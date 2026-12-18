#pragma once

#include <Arduino.h>

// Настройки из main.cpp
extern const uint8_t TPIN[8];
extern const float KPIN[4];
extern const float h;
extern const float MAX_PSI;
extern const float MAX_SPEED;
extern const uint16_t PWM_TIMER_COMPARE;
extern const uint16_t PWM_MAX_VALUE;

void setupTimer2();
void setMotorSpeed(byte motor, int speed);
void setMotorSpeeds(const int speeds[4]);
void driveByAngle(float V_angle, float speed);
bool readSerial(float &angle, float &speed);

void setupEncoders();
void updateEncoders(uint16_t intervalMs);
// Скорости в одинаковых единицах, dt в секундах, результат — ШИМ.
int updatePID(byte motor, float target, float measured, float dt,
              float kp, float ki, float kd);
