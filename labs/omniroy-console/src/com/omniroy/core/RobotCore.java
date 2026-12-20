package com.omniroy.core;

import com.omniroy.config.RobotConfig;
import java.util.List;
import java.util.function.LongSupplier;

public final class RobotCore {
   private final RobotConfig config;
   private final LongSupplier clock;
   private DriveCommand target;
   private long sinceNs;
   private boolean closed;

   public RobotCore(RobotConfig config, LongSupplier clock) {
      this.config = config;
      this.clock = clock;
   }

   private boolean expired(long nowNs) {
      return this.target != null && nowNs - this.sinceNs >= this.config.timeoutMs() * 1000000L;
   }

   private List<String> clear(String reason) {
      this.target = null;
      this.sinceNs = 0L;
      return List.of("STOP " + reason);
   }

   public synchronized List<String> drive(DriveCommand command) {
      if (this.closed) {
         return List.of();
      } else {
         long nowNs = this.clock.getAsLong();
         boolean previousExpired = this.expired(nowNs);
         if (previousExpired) {
            this.target = null;
         }

         String reply = "ERROR range";
         if (command != null && command.validFor(this.config.maxSpeed())) {
            this.sinceNs = nowNs;
            this.target = command;
            int angleDeg = command.angleDeg();
            double speed = command.speed();
            reply = "DRIVE " + angleDeg + " " + speed;
         }

         return previousExpired ? List.of("STOP timeout", reply) : List.of(reply);
      }
   }

   public synchronized List<String> tick() {
      return this.expired(this.clock.getAsLong()) ? this.clear("timeout") : List.of();
   }

   public synchronized List<String> stop() {
      return this.closed ? List.of() : this.clear("manual");
   }

   public synchronized RobotState snapshot() {
      return new RobotState(this.closed ? RobotState.Mode.CLOSED : (this.target == null ? RobotState.Mode.IDLE : RobotState.Mode.DRIVING), this.target);
   }

   public synchronized List<String> close() {
      if (this.closed) {
         return List.of();
      } else {
         this.closed = true;
         return this.clear("shutdown");
      }
   }
}
