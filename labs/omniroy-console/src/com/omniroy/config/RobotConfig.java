package com.omniroy.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Настройки одного запуска. После проверки значения доступны через методы записи.
 * @param timeoutMs срок действия цели в миллисекундах
 * @param tickMs период проверки времени в миллисекундах
 * @param maxSpeed наибольшая допустимая скорость, включая границу
 */
public record RobotConfig(long timeoutMs, long tickMs, double maxSpeed) {
    /**
     * Проверяет настройки независимо от способа создания записи. Верхний предел timeoutMs
     * защищает умножение на миллион от переполнения. Период должен быть короче срока цели.
     */
    public RobotConfig {
        if (timeoutMs <= 0 || timeoutMs > Long.MAX_VALUE / 1_000_000L)
            throw new IllegalArgumentException("timeoutMs must be in 1.." + Long.MAX_VALUE / 1_000_000L);
        if (tickMs <= 0 || tickMs >= timeoutMs)
            throw new IllegalArgumentException("tickMs must be positive and less than timeoutMs=" + timeoutMs);
        if (!Double.isFinite(maxSpeed) || maxSpeed <= 0)
            throw new IllegalArgumentException("maxSpeed must be finite and positive");
    }

    /**
     * Загружает настройки по пути path до запуска потоков. Отсутствие ключа или неверное
     * значение прерывает запуск. Ошибки чтения передаются в JetsonApp.main.
     */
    public static RobotConfig load(Path path) throws IOException {
        // В properties хранятся строковые пары ключей и значений.
        Properties properties = new Properties();
        // settings содержит исходный текст в UTF-8. Разбор выполняет стандартный Properties.
        String settings = Files.readString(path);
        properties.load(new java.io.StringReader(settings));
        return new RobotConfig(number(properties, "timeoutMs", Long::parseLong),
                number(properties, "tickMs", Long::parseLong),
                number(properties, "maxSpeed", Double::parseDouble));
    }

    /**
     * Извлекает обязательный ключ key из properties. Функция parse превращает текст в число
     * типа T. Для времени используется Long, для максимальной скорости — Double.
     */
    private static <T> T number(Properties properties, String key, java.util.function.Function<String,T> parse) {
        // Значение value равно null при отсутствии ключа. Пробелы по краям числа допускаются.
        String value = properties.getProperty(key);
        if (value == null) throw new IllegalArgumentException("missing " + key);
        try {
            return parse.apply(value.strip());
        // Сохраняем исходную причину parseError и добавляем имя ошибочного параметра.
        } catch (NumberFormatException parseError) {
            throw new IllegalArgumentException("invalid " + key + "=" + value, parseError);
        }
    }
}
