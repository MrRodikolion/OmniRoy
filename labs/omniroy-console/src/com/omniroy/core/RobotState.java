package com.omniroy.core;

/**
 * Снимок решения ядра на момент чтения. Обновление цели в ядре не меняет старые снимки.
 * @param mode режим ядра при получении снимка
 * @param target принятая команда только для DRIVING, в остальных случаях null
 */
public record RobotState(Mode mode, DriveCommand target) {
    /**
     * IDLE допускает новую цель, DRIVING хранит активную цель, CLOSED запрещает дальнейшее управление.
     */
    public enum Mode { IDLE, DRIVING, CLOSED }

    /**
     * Проверяет согласованность режима и цели даже при создании снимка вне RobotCore.
     */
    public RobotState {
        java.util.Objects.requireNonNull(mode);
        if ((mode == Mode.DRIVING) != (target != null))
            throw new IllegalArgumentException("Only DRIVING must have a target");
    }

    /**
     * Формирует ответ status. Состояние платы и телеметрии пока задано константами.
     * TODO (Future.md) При подключении телеметрии вынести форматирование в адаптеры.
     */
    @Override public String toString() {
        // targetText содержит угол и скорость через запятую либо none при отсутствии цели.
        String targetText = target == null ? "none" : target.angleDeg() + "," + target.speed();
        return "STATUS " + mode + " board=DISABLED telemetry=NA target=" + targetText;
    }
}
