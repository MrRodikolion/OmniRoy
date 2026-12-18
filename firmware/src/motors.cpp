#include "firmware.h"
#include "avr/interrupt.h"
#include "avr/io.h"

volatile uint8_t pinD[] = {0, 0,
                           0, 0,
                           0, 0,
                           0, 0};
volatile uint8_t pinC[] = {0, 0, 0, 0, 0, 0, 0, 0};

static inline void setPinFast(uint8_t pin, bool level)
{
  const uint8_t port = digitalPinToPort(pin);
  if (port == NOT_A_PIN)
  {
    return;
  }

  volatile uint8_t *out = portOutputRegister(port);
  const uint8_t mask = digitalPinToBitMask(pin);

  if (level)
  {
    *out |= mask;
  }
  else
  {
    *out &= static_cast<uint8_t>(~mask);
  }
}

void setupTimer2()
{
  cli();
  TCCR2A = 0;
  TCCR2B = 0;

  TCCR2A |= (1 << WGM21);    // CTC mode
  TCCR2B |= (1 << CS22);     // prescaler 64
  OCR2A = PWM_TIMER_COMPARE; // ~15.6 kHz ISR: 16e6 / (64 * (15 + 1))
  TIMSK2 |= (1 << OCIE2A);

  sei();
}

ISR(TIMER2_COMPA_vect)
{
  for (uint8_t i = 0; i < 8; ++i)
  {
    if (pinC[i] == 0 && pinD[i] > 0)
    {
      setPinFast(TPIN[i], HIGH);
    }
    if (pinC[i] == pinD[i])
    {
      setPinFast(TPIN[i], LOW);
    }
    pinC[i]++;
  }
}

void setMotorSpeed(uint8_t motor, int speed)
{
  if (motor >= 4)
  {
    return;
  }

  speed = constrain(speed, -255, 255);

  const uint8_t forwardChannel = motor * 2;
  const uint8_t reverseChannel = forwardChannel + 1;

  noInterrupts();

  if (speed > 0)
  {
    pinD[forwardChannel] = speed;
    pinD[reverseChannel] = 0;
  }
  else if (speed < 0)
  {
    pinD[forwardChannel] = 0;
    pinD[reverseChannel] = -speed;
  }
  else
  {
    pinD[forwardChannel] = 0;
    pinD[reverseChannel] = 0;
  }

  interrupts();
}

void setMotorSpeeds(const int speeds[4])
{
  noInterrupts();

  for (uint8_t motor = 0; motor < 4; ++motor)
  {
    const int value = constrain(speeds[motor], -255, 255);
    const uint8_t forwardChannel = motor * 2;
    const uint8_t reverseChannel = forwardChannel + 1;

    if (value > 0)
    {
      pinD[forwardChannel] = value;
      pinD[reverseChannel] = 0;
    }
    else if (value < 0)
    {
      pinD[forwardChannel] = 0;
      pinD[reverseChannel] = -value;
    }
    else
    {
      pinD[forwardChannel] = 0;
      pinD[reverseChannel] = 0;
    }
  }

  interrupts();
}
