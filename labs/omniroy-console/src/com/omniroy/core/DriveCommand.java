package com.omniroy.core;

/**
 * Неизменяемый запрос движения. Создание объекта ещё не означает приём команды ядром.
 * @param angleDeg направление в целых градусах
 * @param speed запрошенная скорость в единицах конфигурации
 */
public record DriveCommand(int angleDeg, double speed) {
    /**
     * Проверяет угол от 0 до 359 и конечную положительную скорость не выше maxSpeed.
     * Нулевая скорость отклоняется. Для остановки служит отдельная команда stop.
     */
    public boolean validFor(double maxSpeed) {
        return angleDeg >= 0 && angleDeg < 360 && Double.isFinite(speed)
                && speed > 0 && speed <= maxSpeed;
    }
}
