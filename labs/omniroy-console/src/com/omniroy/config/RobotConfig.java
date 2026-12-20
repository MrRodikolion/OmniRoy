package com.omniroy.config;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.function.Function;

public record RobotConfig(long timeoutMs, long tickMs, double maxSpeed) {
   public RobotConfig(long timeoutMs, long tickMs, double maxSpeed) {
      if (timeoutMs > 0L && timeoutMs <= 9223372036854L) {
         if (tickMs > 0L && tickMs < timeoutMs) {
            if (Double.isFinite(maxSpeed) && !(maxSpeed <= (double)0.0F)) {
               this.timeoutMs = timeoutMs;
               this.tickMs = tickMs;
               this.maxSpeed = maxSpeed;
            } else {
               throw new IllegalArgumentException("maxSpeed must be finite and positive");
            }
         } else {
            throw new IllegalArgumentException("tickMs must be positive and less than timeoutMs=" + timeoutMs);
         }
      } else {
         throw new IllegalArgumentException("timeoutMs must be in 1..9223372036854");
      }
   }

   public static RobotConfig load(Path path) throws IOException {
      Properties properties = new Properties();
      String settings = Files.readString(path);
      properties.load(new StringReader(settings));
      return new RobotConfig(number(properties, "timeoutMs", Long::parseLong), number(properties, "tickMs", Long::parseLong), number(properties, "maxSpeed", Double::parseDouble));
   }

   private static <T> T number(Properties properties, String key, Function<String, T> parse) {
      String value = properties.getProperty(key);
      if (value == null) {
         throw new IllegalArgumentException("missing " + key);
      } else {
         try {
            return parse.apply(value.strip());
         } catch (NumberFormatException parseError) {
            throw new IllegalArgumentException("invalid " + key + "=" + value, parseError);
         }
      }
   }
}

