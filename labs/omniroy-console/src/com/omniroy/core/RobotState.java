package com.omniroy.core;

import java.util.Objects;

public record RobotState(Mode mode, DriveCommand target) {
   public RobotState {
      Objects.requireNonNull(mode);
      if (mode == RobotState.Mode.DRIVING != (target != null)) {
         throw new IllegalArgumentException("Only DRIVING must have a target");
      }
   }

   public String toString() {
      String targetText = this.target == null ? "none" : this.target.angleDeg() + "," + this.target.speed();
      return "STATUS " + this.mode + " board=DISABLED telemetry=NA target=" + targetText;
   }

   public static enum Mode {
      IDLE,
      DRIVING,
      CLOSED;
   }
}
