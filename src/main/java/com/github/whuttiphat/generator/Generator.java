package com.github.whuttiphat.generator;

import org.bukkit.Location;

public class Generator {
    private final Location location;
    private boolean working;
    private double progress;

    public Generator(Location location, boolean working, double progress) {
        this.location = location;
        this.working = working;
        this.progress = progress;
    }

    public Location getLocation() {
        return location;
    }

    public boolean isWorking() {
        return working;
    }

    public void setWorking(boolean working) {
        this.working = working;
    }

    public double getProgress() {
        return progress;
    }

    public void setProgress(double progress) {
        this.progress = Math.max(0.0, Math.min(100.0, progress));
    }
}
