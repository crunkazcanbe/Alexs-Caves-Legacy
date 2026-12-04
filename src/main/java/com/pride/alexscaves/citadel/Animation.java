package com.pride.alexscaves.citadel;

/** Port of Citadel's Animation (AlexModGuy/Citadel, LGPL-3.0). */
public class Animation {
    private final int duration;
    private Animation(int duration) { this.duration = duration; }
    public static Animation create(int duration) { return new Animation(duration); }
    public int getDuration() { return duration; }
}
