package com.pride.alexscaves.citadel;

/** Models that can hold an item: moves the GL matrix to the hand (the original models' translateToHand). */
public interface HandModel {
    void translateToHand(boolean right, float scale);
}
