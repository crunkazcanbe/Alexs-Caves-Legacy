package com.pride.alexscaves.entity;

/** prev/current progress counter used for smooth model blends (Alex's Caves' xxxProgress fields). */
public final class Progress {
    public float prev, cur;
    private final float max;

    public Progress(float max) { this.max = max; }

    public void tick(boolean up) { tick(up, 1F); }

    public void tick(boolean up, float step) {
        prev = cur;
        if (up && cur < max) cur = Math.min(max, cur + step);
        else if (!up && cur > 0) cur = Math.max(0, cur - step);
    }

    /** 0..1 */
    public float get(float partial) { return (prev + (cur - prev) * partial) / max; }
}
