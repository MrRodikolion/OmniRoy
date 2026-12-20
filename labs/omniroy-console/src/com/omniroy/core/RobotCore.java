package com.omniroy.core;

import com.omniroy.config.RobotConfig;
import java.util.List;
import java.util.function.LongSupplier;
import static com.omniroy.core.RobotState.Mode.*;

/**
 * Хранит состояние одной консольной сессии. Публичные операции защищены общим монитором.
 * Возвращает ответы в порядке печати. Само ядро не ждёт ввода, вывода или таймера.
 */
public final class RobotCore {
    /**
     * Неизменяемые ограничения скорости и времени из файла настроек.
     */
    private final RobotConfig config;
    /**
     * Источник монотонного времени в наносекундах. В тестах его заменяет ручной счётчик.
     */
    private final LongSupplier clock;
    /**
     * Принятая цель. Значение null означает, что действующей команды нет.
     */
    private DriveCommand target;
    /**
     * Отсчёт часов при принятии последней допустимой команды. Значим только при наличии target.
     */
    private long sinceNs;
    /**
     * После закрытия запрещает новое движение и повторное сообщение о завершении.
     */
    private boolean closed;

    /**
     * Получает настройки config и источник времени clock. Начальное состояние IDLE.
     */
    public RobotCore(RobotConfig config, LongSupplier clock) {
        this.config = config;
        this.clock = clock;
    }

    /**
     * Сравнивает текущий отсчёт nowNs с началом действия цели. Миллисекунды переводим
     * в наносекунды. Равенство на границе уже означает истечение срока.
     */
    private boolean expired(long nowNs) {
        return target != null && nowNs - sinceNs >= config.timeoutMs() * 1_000_000L;
    }

    /**
     * Снимает цель и сбрасывает время. Причина reason входит в единственный ответ STOP.
     */
    private List<String> clear(String reason) {
        target = null;
        sinceNs = 0;
        return List.of("STOP " + reason);
    }

    /**
     * Проверяет старую цель перед обработкой новой команды command. После закрытия ответов нет.
     * Если прежняя цель истекла, первым ответом будет STOP timeout даже при неверной новой цели.
     * TODO (Future.md) Для сети проверять срок получения и право управления, выделить типы событий.
     */
    public synchronized List<String> drive(DriveCommand command) {
        if (closed) return List.of();
        // Общий отсчёт nowNs позволяет проверить старую и принять новую цель в один момент.
        long nowNs = clock.getAsLong();
        // Флаг previousExpired сохраняет необходимость отправить STOP после очистки target.
        boolean previousExpired = expired(nowNs);
        if (previousExpired) target = null;
        // Ответ reply по умолчанию означает отказ. Ошибка не продлевает срок активной цели.
        String reply = "ERROR range";
        if (command != null && command.validFor(config.maxSpeed())) {
            sinceNs = nowNs;
            target = command;
            // Угол angleDeg в градусах и скорость speed копируем в подтверждение принятой цели.
            int angleDeg = command.angleDeg();
            double speed = command.speed();
            reply = "DRIVE " + angleDeg + " " + speed;
        }
        return previousExpired ? List.of("STOP timeout", reply) : List.of(reply);
    }

    /**
     * Планировщик и обработчик status вызывают эту проверку. Снятие цели исключает повторный STOP.
     */
    public synchronized List<String> tick() {
        return expired(clock.getAsLong()) ? clear("timeout") : List.of();
    }

    /**
     * Ручная остановка подтверждается даже в IDLE. Закрытое ядро не выдаёт ответ.
     */
    public synchronized List<String> stop() {
        return closed ? List.of() : clear("manual");
    }

    /**
     * Возвращает снимок без изменения состояния. Для проверки срока перед чтением вызывают tick.
     */
    public synchronized RobotState snapshot() {
        return new RobotState(closed ? CLOSED : target == null ? IDLE : DRIVING, target);
    }

    /**
     * Необратимо закрывает ядро и один раз возвращает STOP shutdown.
     */
    public synchronized List<String> close() {
        if (closed) return List.of();
        closed = true;
        return clear("shutdown");
    }
}
