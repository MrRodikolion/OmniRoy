#include "firmware.h"
#include <Wire.h>

void setupEncoders()
{
  Wire.begin();
}

void selectEncoder(byte encoder)
{
  Wire.beginTransmission(0x70);
  Wire.write(encoder);
  Wire.endTransmission();
}

int readEncoder(byte encoder)
{
  selectEncoder(encoder);
  Wire.beginTransmission(0x36);
  Wire.write(0x0C);

  if (Wire.endTransmission(false) != 0)
    return -1;
  if (Wire.requestFrom(0x36, 2) != 2)
    return -1;

  byte highByte = Wire.read();
  byte lowByte = Wire.read();

  return (highByte & 0x0F) | lowByte;
}

int previousEncoderValue[4] = {0, 0, 0, 0};
unsigned long previousMillis[4] = {0, 0, 0, 0};
bool isInitialized[4] = {false, false, false, false};

float readPVM(byte encoder)
{
  int rawValue = readEncoder(encoder);
  unsigned long currentMillis = micros();

  if (currentMillis < 0)
    return NAN;

  if (rawValue == -1)
    return NAN;

  if (!isInitialized[encoder])
  {
    previousEncoderValue[encoder] = rawValue;
    previousMillis[encoder] = currentMillis;
    isInitialized[encoder] = true;
    return NAN;
  }

  unsigned long dt = currentMillis - previousMillis[encoder];

  if (dt == 0)
    return NAN;

  int dValue = rawValue - previousEncoderValue[encoder];
  dValue = dValue > 2048 ? dValue - 4096 : (dValue < -2048 ? dValue + 4096 : dValue);

  float rmp = dValue * 600000.0f / (dt * 4096.0f);

  previousEncoderValue[encoder] = rawValue;
  previousMillis[encoder] = currentMillis;

  return rmp;
}

void updateEncoders(uint16_t intervalMs)
{
  static unsigned long lastUpdate = 0;
  const unsigned long now = millis();
  if (now - lastUpdate < intervalMs)
    return;
  lastUpdate = now;

  for (byte i = 0; i < 4; ++i)
  {
    float rmp = readPVM(i);
    if (isnan(rmp))
    {
      continue;
    }

    Serial.print(">RMP_");
    Serial.print(i);
    Serial.print(": ");
    Serial.println(rmp);
  }
}
