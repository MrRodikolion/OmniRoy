package com.omniroy.app;

import com.omniroy.config.RobotConfig;
import com.omniroy.core.*;
import java.io.*;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.*;

/**
 * Связывает терминал и ядро. Поток ввода и таймер по очереди меняют состояние.
 * Печать выполняет отдельный поток, поэтому ожидание вывода не удерживает монитор ядра.
 */
public final class JetsonApp {
    /**
     * Журнал для технических подробностей. Командный протокол использует отдельный канал stdout.
     */
    private static final System.Logger LOG = System.getLogger(JetsonApp.class.getName());
    /**
     * Единственное ядро с общей для всех команд целью и временем её принятия.
     */
    private final RobotCore core;
    /**
     * Планировщик с одним рабочим потоком проверяет срок, даже когда пользователь не нажимает Enter.
     */
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    /**
     * Очередь ответов в порядке поступления. Из 1 025 мест одно оставляем под STOP shutdown.
     */
    private final BlockingQueue<String> lines = new ArrayBlockingQueue<>(1025);
    /**
     * Поток writer забирает готовые строки из lines и единолично пишет в stdout.
     */
    private final Thread writer = new Thread(this::writeLines, "console-output");
    /**
     * Под монитором приложения запрещает новые команды и повторное закрытие.
     */
    private boolean closing;
    /**
     * Признак сбоя виден главному потоку даже при чтении вне synchronized.
     */
    private volatile boolean failed;

    /**
     * Передаёт ядру настройки config и монотонные часы JVM.
     * Поток вывода отмечен как фоновый, чтобы зависшая печать не удерживала процесс.
     */
    private JetsonApp(RobotConfig config) {
        core = new RobotCore(config, System::nanoTime);
        writer.setDaemon(true);
    }

    /**
     * Ставит ответ line в очередь без ожидания свободного места.
     * При переполнении вызывающий код перейдёт в fail, чтобы исключить работу без обратной связи.
     */
    private void emit(String line) {
        if (lines.remainingCapacity() <= 1 || !lines.offer(line))
            throw new IllegalStateException("console output queue full");
    }

    /**
     * Ждёт очередной ответ вне блокировок приложения. Последняя строка завершает цикл.
     * PrintStream может скрыть ошибку записи, поэтому после печати вызываем checkError.
     */
    private void writeLines() {
        try {
            while (true) {
                // Строка line уже отражает принятое решение ядра. Печать может запаздывать.
                String line = lines.take();
                System.out.println(line);
                if (System.out.checkError()) throw new IOException("stdout failed");
                if (line.equals("STOP shutdown")) return;
            }
        } catch (IOException | InterruptedException failure) {
            // failure сообщает об ошибке вывода или прерывании ожидания очереди.
            fail(failure);
        }
    }

    /**
     * Разбирает поля fields одной строки. Первое поле задаёт команду, остальные содержат аргументы.
     * Возвращает false при выходе. Под одним монитором меняем цель и ставим ответы в очередь,
     * чтобы таймер не вставил свой ответ между двумя сообщениями одной команды.
     * TODO (Future.md) Перед подключением сети и UART выделить единый цикл CoreLoop.
     */
    private synchronized boolean handle(String[] fields) {
        if (closing) return false;
        if (fields.length == 1) {
            switch (fields[0].toLowerCase(Locale.ROOT)) {
                case "stop" -> { core.stop().forEach(this::emit); return true; }
                case "status" -> {
                    // Сначала снимаем просроченную цель. Сам snapshot только читает состояние.
                    core.tick().forEach(this::emit);
                    emit(core.snapshot().toString());
                    return true;
                }
                case "exit" -> { return false; }
            }
        }
        if (fields.length == 3 && fields[0].equalsIgnoreCase("drive")) {
            try {
                // Разбор числа проверяет синтаксис. Диапазон проверит DriveCommand внутри ядра.
                core.drive(new DriveCommand(Integer.parseInt(fields[1]),
                        Double.parseDouble(fields[2]))).forEach(this::emit);
                return true;
            } catch (NumberFormatException invalidNumber) {
                // invalidNumber хранит причину ошибки разбора. Срок прежней команды не меняется.
                LOG.log(System.Logger.Level.DEBUG, "Invalid drive arguments", invalidNumber);
                emit("ERROR syntax");
                return true;
            }
        }
        emit("ERROR syntax");
        return true;
    }

    /**
     * Вызов планировщика. При исключении периодическая задача могла бы прекратиться незаметно.
     * Передаём сбой в fail после освобождения монитора приложения.
     */
    private void tick() {
        try {
            synchronized (this) {
                if (!closing) core.tick().forEach(this::emit);
            }
        } catch (RuntimeException failure) {
            // failure описывает сбой проверки срока или постановки ответа в очередь.
            fail(failure);
        }
    }

    /**
     * Закрывает приложение один раз при выходе из цикла, ошибке или завершении JVM.
     * Сначала запрещаем ввод, затем останавливаем планировщик и снимаем цель.
     */
    private synchronized void shutdown() {
        if (closing) return;
        closing = true;
        timer.shutdownNow();
        // message содержит завершающий ответ. Прямой offer использует резервное место.
        for (String message : core.close()) lines.offer(message);
    }

    /**
     * Обрабатывает исключение failure из любого рабочего потока. Сначала закрывает ядро,
     * затем сообщает причину в stderr и при необходимости завершает процесс с кодом 1.
     */
    private void fail(Exception failure) {
        // Запоминаем, началось ли завершение до сбоя, чтобы не вызывать System.exit повторно.
        boolean terminating;
        synchronized (this) {
            terminating = closing;
            failed = true;
            shutdown();
        }
        System.err.println("CONSOLE ERROR: " + failure.getMessage());
        if (!terminating) System.exit(1);
    }

    /**
     * После закрытия даёт writer до секунды на печать накопленных строк.
     * Ожидаем вне монитора, чтобы поток вывода мог сообщить о собственном сбое.
     */
    private void finish() {
        shutdown();
        try {
            writer.join(1000);
        } catch (InterruptedException interruption) {
            // interruption означает, что ожидание прервали. Возвращаем потоку признак прерывания.
            Thread.currentThread().interrupt();
            LOG.log(System.Logger.Level.DEBUG, "Output wait interrupted", interruption);
        }
    }

    /**
     * Запускает вывод, обработчик завершения JVM и таймер с периодом tickMs в миллисекундах.
     * Главный поток обрабатывает строки до exit или конца ввода. Блок finally вызывает finish.
     */
    private void run(long tickMs) {
        writer.start();
        Runtime.getRuntime().addShutdownHook(new Thread(this::finish));
        try {
            emit("READY console-only");
            timer.scheduleAtFixedRate(this::tick, 0, tickMs, TimeUnit.MILLISECONDS);
            // consoleReader читает стандартный ввод построчно. Только этот поток ждёт Enter.
            BufferedReader consoleReader = new BufferedReader(new InputStreamReader(System.in));
            // line хранит текущую строку или null при конце ввода.
            // Четвёртое поле после split позволяет обнаружить лишние аргументы команды drive.
            String line;
            while ((line = consoleReader.readLine()) != null && handle(line.strip().split("\\s+", 4))) {
                // Команду обработал handle в условии цикла. Теперь ждём следующую строку.
            }
        } catch (IOException | RuntimeException failure) {
            // failure охватывает ошибки ввода, запуска планировщика и обработки команд.
            fail(failure);
        } finally {
            finish();
        }
        if (writer.isAlive()) {
            System.err.println("CONSOLE ERROR: output did not drain");
            System.exit(1);
        }
        if (failed) System.exit(1);
    }

    /**
     * Точка входа. Первый элемент args задаёт путь к настройкам. Без аргументов берём
     * robot.properties из рабочей папки. Ошибка конфигурации завершает процесс до READY.
     */
    public static void main(String[] args) {
        // Проверенные настройки config используются и ядром, и планировщиком.
        RobotConfig config;
        try {
            config = RobotConfig.load(Path.of(args.length == 0 ? "robot.properties" : args[0]));
        } catch (IOException | IllegalArgumentException failure) {
            // failure содержит причину отказа чтения файла или проверки параметров.
            System.err.println("CONFIG ERROR: " + failure.getMessage());
            System.exit(2);
            return;
        }
        new JetsonApp(config).run(config.tickMs());
    }
}
