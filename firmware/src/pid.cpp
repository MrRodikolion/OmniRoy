#include "firmware.h"

int updatePID(byte motor, float target, float measured, float dt,
              float kp, float ki, float kd)
{
  static float integral[4] = {};
  static float previousError[4] = {};
  static bool initialized[4] = {};

  if (motor >= 4)
    return 0;

  if (target == 0.0f || !isfinite(measured) || dt <= 0.0f)
  {
    integral[motor] = 0.0f;
    initialized[motor] = false;
    return 0;
  }

  const float limit = PWM_MAX_VALUE;
  const float error = target - measured;
  const float derivative = initialized[motor] ? (error - previousError[motor]) / dt : 0.0f;
  previousError[motor] = error;
  initialized[motor] = true;

  const float nextIntegral = integral[motor] + ki * error * dt;
  integral[motor] = constrain(nextIntegral, -limit, limit);
  const float pwm = kp * error + integral[motor] + kd * derivative;
  return static_cast<int>(roundf(constrain(pwm, -limit, limit)));
}
