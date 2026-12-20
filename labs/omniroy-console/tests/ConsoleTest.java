import com.omniroy.config.RobotConfig;
import com.omniroy.core.*;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.nio.file.*;

/**
 * Проверяет ядро с ручными часами и реальный процесс с подключёнными каналами ввода и вывода.
 */
class ConsoleTest {
    /**
     * Текущее тестовое время в наносекундах. Изменяем его без задержек операционной системы.
     */
    static long now;
    /**
     * Если проверяемое условие ok ложно, прерывает сценарий даже без ключа JVM -ea.
     */
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    /**
     * Запускает архив jar с файлом config в отдельной JVM той же установки Java.
     */
    static Process launch(String jar, String config) throws Exception {
        return new ProcessBuilder(System.getProperty("java.home") + "/bin/java",
                "-jar", jar, config).start();
    }
    /**
     * Выполняет четыре сценария подряд. Первый аргумент args позволяет выбрать проверяемый JAR.
     */
    public static void main(String[] args) throws Exception {
        // Путь jar по умолчанию указывает на сборку в рабочем каталоге.
        String jar = args.length == 0 ? "omniroy-console.jar" : args[0];
        // Тестовое ядро core получает отсчёт now при каждом обращении к часам.
        RobotCore core = new RobotCore(new RobotConfig(300,20,8), () -> now);
        // Команда command использует обе допустимые верхние границы.
        DriveCommand command = new DriveCommand(359,8);
        check(core.drive(command).equals(List.of("DRIVE 359 8.0")));
        // За наносекунду до границы ошибочная скорость не должна снять или продлить цель.
        now = 299999999;
        check(core.drive(new DriveCommand(0,Double.NaN)).equals(List.of("ERROR range")));
        check(core.tick().isEmpty() && core.snapshot().target() == command);
        // На самой границе ожидаем ровно одну остановку за два вызова.
        now++;
        check(core.tick().equals(List.of("STOP timeout")) && core.tick().isEmpty());
        core.drive(command);
        // Проверяем порядок ответов при замене просроченной цели до следующего такта.
        now += 300000000;
        check(core.drive(command).equals(List.of("STOP timeout","DRIVE 359 8.0")));
        check(core.snapshot().target() == command);
        check(core.close().equals(List.of("STOP shutdown")) && core.close().isEmpty());
        check(core.drive(command).isEmpty() && core.snapshot().mode() == RobotState.Mode.CLOSED);
        try { new RobotState(RobotState.Mode.IDLE,command); throw new AssertionError(); }
        // Исключение expected подтверждает запрет цели в режиме IDLE.
        catch (IllegalArgumentException expected) {}
        System.out.println("PASS core");

        // process обозначает текущий дочерний процесс. Каждый сценарий освобождает его в finally.
        Process process = launch(jar,"robot.properties");
        try {
            // responseReader читает ответы из stdout дочерней программы.
            java.io.BufferedReader responseReader = process.inputReader();
            // commandWriter передаёт команды в stdin. После flush программа получает их сразу.
            java.io.BufferedWriter commandWriter = process.outputWriter();
            check(responseReader.readLine().equals("READY console-only"));
            commandWriter.write("drive 90 3\nstatus\n"); commandWriter.flush();
            check(responseReader.readLine().equals("DRIVE 90 3.0"));
            check(responseReader.readLine().equals("STATUS DRIVING board=DISABLED telemetry=NA target=90,3.0"));
            check(responseReader.readLine().equals("STOP timeout"));
            commandWriter.write("status\ndrive 360 1\nstop\nexit\n"); commandWriter.flush();
            check(process.waitFor(4,TimeUnit.SECONDS) && process.exitValue()==0);
            check(responseReader.lines().toList().equals(List.of("STATUS IDLE board=DISABLED telemetry=NA target=none",
                    "ERROR range","STOP manual","STOP shutdown")));
        } finally { process.destroyForcibly(); }
        System.out.println("PASS process");

        // Временный файл file задаёт недопустимый период, равный сроку цели. Ждём код 2 до READY.
        Path file = Files.createTempFile("omni-test",".properties");
        try {
            Files.writeString(file,"timeoutMs=300\ntickMs=300\nmaxSpeed=8\n");
            process = launch(jar,file.toString());
            try {
                check(process.waitFor(4,TimeUnit.SECONDS) && process.exitValue()==2);
                check(process.inputReader().readLine()==null && process.errorReader().readLine().contains("tickMs"));
            } finally { process.destroyForcibly(); }
        } finally { Files.delete(file); }
        System.out.println("PASS config");

        process = launch(jar,"robot.properties");
        try {
            // Поток stdin ведёт к вводу дочерней программы. Её stdout намеренно не читаем.
            java.io.OutputStream stdin = process.getOutputStream();
            // Поток flood заполняет очередь запросами status, пока основной тест ждёт аварийный выход.
            Thread flood = new Thread(() -> {
                try { stdin.write("status\n".repeat(100000).getBytes()); stdin.flush(); }
                // Исключение expected допустимо, если процесс закрыл канал до окончания записи.
                catch (java.io.IOException expected) {}
            });
            flood.setDaemon(true);
            flood.start();
            check(process.waitFor(6,TimeUnit.SECONDS) && process.exitValue()==1);
            check(process.errorReader().readLine().contains("queue full"));
        } finally { process.destroyForcibly(); }
        System.out.println("PASS blocked stdout");
    }
}
