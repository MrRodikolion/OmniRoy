#include "firmware.h"

constexpr uint8_t TPIN[] = {7, 5,
                            4, 3,
                            11, 12,
                            9, 8}; // D A B C
constexpr float KPIN[] = {0.956f,
                          0.877f,
                          0.904f,
                          1.0f}; // D A B C

constexpr float h = 0.48f;
constexpr float MAX_PSI = 24.0f;
constexpr float MAX_SPEED = 8.0f;
constexpr uint16_t MOTOR_UPDATE_MS = 10U;
constexpr uint16_t ENCODER_UPDATE_MS = 5U;
constexpr uint16_t PWM_TIMER_COMPARE = 15U;
constexpr uint16_t PWM_MAX_VALUE = 255U;

float speed = 0.0f;
float angle = 90.0f;

void setup()
{
  for (uint8_t i = 0; i < 8; ++i)
  {
    pinMode(TPIN[i], OUTPUT);
    digitalWrite(TPIN[i], LOW);
  }

  Serial.begin(115200);
  setupTimer2();
  setupEncoders();
}

void loop()
{
  if (readSerial(angle, speed))
  {
    driveByAngle(radians(angle), speed);
  }
  updateEncoders(ENCODER_UPDATE_MS);
}
