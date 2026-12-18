#include "firmware.h"
#include <math.h>

static inline int rad2PWM(float psi)
{
  const float ratio = psi / MAX_PSI;
  int pwm = static_cast<int>(round(ratio * static_cast<float>(PWM_MAX_VALUE)));

  if (pwm > static_cast<int>(PWM_MAX_VALUE))
    return static_cast<int>(PWM_MAX_VALUE);
  if (pwm < -static_cast<int>(PWM_MAX_VALUE))
    return -static_cast<int>(PWM_MAX_VALUE);
  return pwm;
}

void driveByAngle(float V_angle, float speed)
{
  const float Vx = speed * cos(V_angle);
  const float Vy = speed * sin(V_angle);

  const float psi_13 = (Vx - Vy) / h;
  const float psi_24 = -(Vx + Vy) / h;

  const int motorSpeeds[4] = {
      static_cast<int>(roundf(rad2PWM(psi_13) * KPIN[0])),
      static_cast<int>(roundf(rad2PWM(psi_24) * KPIN[1])),
      static_cast<int>(roundf(rad2PWM(psi_13) * KPIN[2])),
      static_cast<int>(roundf(rad2PWM(psi_24) * KPIN[3]))};

  setMotorSpeeds(motorSpeeds);
}
