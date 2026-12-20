package com.omniroy.app;

import com.omniroy.config.RobotConfig;
import com.omniroy.core.DriveCommand;
import com.omniroy.core.RobotCore;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.System.Logger.Level;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class JetsonApp {
   private static final System.Logger LOG = System.getLogger(JetsonApp.class.getName());
   private final RobotCore core;
   private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
   private final BlockingQueue<String> lines = new ArrayBlockingQueue<>(1025);
   private final Thread writer = new Thread(this::writeLines, "console-output");
   private boolean closing;
   private volatile boolean failed;

   private JetsonApp(RobotConfig config) {
      this.core = new RobotCore(config, System::nanoTime);
      this.writer.setDaemon(true);
   }

   private void emit(String line) {
      if (this.lines.remainingCapacity() <= 1 || !this.lines.offer(line)) {
         throw new IllegalStateException("console output queue full");
      }
   }

   private void writeLines() {
      try {
         String line;
         do {
            line = this.lines.take();
            System.out.println(line);
            if (System.out.checkError()) {
               throw new IOException("stdout failed");
            }
         } while(!line.equals("STOP shutdown"));

      } catch (InterruptedException | IOException failure) {
         this.fail(failure);
      }
   }

   private synchronized boolean handle(String[] fields) {
      if (this.closing) {
         return false;
      } else {
         if (fields.length == 1) {
            switch (fields[0].toLowerCase(Locale.ROOT)) {
               case "stop":
                  this.core.stop().forEach(this::emit);
                  return true;
               case "status":
                  this.core.tick().forEach(this::emit);
                  this.emit(this.core.snapshot().toString());
                  return true;
               case "exit":
                  return false;
            }
         }

         if (fields.length == 3 && fields[0].equalsIgnoreCase("drive")) {
            try {
               this.core.drive(new DriveCommand(Integer.parseInt(fields[1]), Double.parseDouble(fields[2]))).forEach(this::emit);
               return true;
            } catch (NumberFormatException invalidNumber) {
               LOG.log(Level.DEBUG, "Invalid drive arguments", invalidNumber);
               this.emit("ERROR syntax");
               return true;
            }
         } else {
            this.emit("ERROR syntax");
            return true;
         }
      }
   }

   private void tick() {
      try {
         synchronized(this) {
            if (!this.closing) {
               this.core.tick().forEach(this::emit);
            }
         }
      } catch (RuntimeException failure) {
         this.fail(failure);
      }

   }

   private synchronized void shutdown() {
      if (!this.closing) {
         this.closing = true;
         this.timer.shutdownNow();

         for(String message : this.core.close()) {
            this.lines.offer(message);
         }

      }
   }

   private void fail(Exception failure) {
      boolean terminating;
      synchronized(this) {
         terminating = this.closing;
         this.failed = true;
         this.shutdown();
      }

      System.err.println("CONSOLE ERROR: " + failure.getMessage());
      if (!terminating) {
         System.exit(1);
      }

   }

   private void finish() {
      this.shutdown();

      try {
         this.writer.join(1000L);
      } catch (InterruptedException interruption) {
         Thread.currentThread().interrupt();
         LOG.log(Level.DEBUG, "Output wait interrupted", interruption);
      }

   }

   private void run(long tickMs) {
      this.writer.start();
      Runtime.getRuntime().addShutdownHook(new Thread(this::finish));

      try {
         this.emit("READY console-only");
         this.timer.scheduleAtFixedRate(this::tick, 0L, tickMs, TimeUnit.MILLISECONDS);
         BufferedReader consoleReader = new BufferedReader(new InputStreamReader(System.in));

         String line;
         while((line = consoleReader.readLine()) != null && this.handle(line.strip().split("\\s+", 4))) {
         }
      } catch (RuntimeException | IOException failure) {
         this.fail(failure);
      } finally {
         this.finish();
      }

      if (this.writer.isAlive()) {
         System.err.println("CONSOLE ERROR: output did not drain");
         System.exit(1);
      }

      if (this.failed) {
         System.exit(1);
      }

   }

   public static void main(String[] args) {
      RobotConfig config;
      try {
         config = RobotConfig.load(Path.of(args.length == 0 ? "robot.properties" : args[0]));
      } catch (IllegalArgumentException | IOException failure) {
         System.err.println("CONFIG ERROR: " + failure.getMessage());
         System.exit(2);
         return;
      }

      (new JetsonApp(config)).run(config.tickMs());
   }
}


