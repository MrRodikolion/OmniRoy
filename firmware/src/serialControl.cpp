#include "firmware.h"

bool readSerial(float &angle, float &speed)
{
  static char data[32];
  static byte index = 0;

  while (Serial.available() > 0)
  {
    char ch = Serial.read();

    if (ch == '\n' || ch == '\r')
    {
      if (index > 0)
      {
        data[index] = '\0';

        char *comma = strchr(data, ',');
        if (comma != nullptr)
        {
          *comma = '\0';
          char *angleStr = data;
          char *speedStr = comma + 1;

          angle = atof(angleStr);
          speed = constrain(atof(speedStr), 0.0f, MAX_SPEED);
        }

        index = 0;
      }
    }
    else
    {
      if (index < sizeof(data) - 1)
      {
        data[index++] = ch;
      }
    }
  }

  return index > 0;
}
