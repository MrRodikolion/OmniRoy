# OmniRoy console lab

This standalone Java exercise simulates drive commands in a console. It has no board connection or telemetry. The five files under `src/` are the corrected IntelliJ IDEA decompilation from the December 18 package, with descriptive local variable names restored. The sixth Java file, `tests/ConsoleTest.java`, exercises the core and launches the packaged application in child processes.

From this directory, use Bash (Git Bash on Windows) with a JDK 17 or newer on PATH. Run `bash test.sh` to compile, package and run all checks. The Java tests cover core behavior, process I/O, invalid configuration and blocked output. The final shell scenario checks the console responses, including the automatic stop.

For an interactive session after building, run `java -jar omniroy-console.jar robot.properties`. Enter `drive 90 3`, wait for `STOP timeout`, then enter `status`, `stop` and `exit` on separate lines. The supplied configuration sets a 300 ms timeout, a 20 ms tick and a maximum speed of 8.
