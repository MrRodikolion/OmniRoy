package com.omniroy.core;

public record DriveCommand(int angleDeg, double speed) {
   public boolean validFor(double maxSpeed) {
      return this.angleDeg >= 0 && this.angleDeg < 360 && Double.isFinite(this.speed) && this.speed > (double)0.0F && this.speed <= maxSpeed;
   }
}
