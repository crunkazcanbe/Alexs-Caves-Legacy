package com.pride.alexscaves;

import net.minecraft.entity.player.EntityPlayer;

public class CommonProxy {
    public void preInit() {}
    public void init() {}
    public EntityPlayer clientPlayer() { return null; }
    /** Singleplayer play-testing: the client's frame rate / particle count, or "" on a dedicated server. */
    public String fpsInfo() { return ""; }
    /** Client only: Subterranodon/Tremorsaurus riders' jump key etc. */
    public boolean isKeyDown(int key) { return false; }
    /** 0/1 scarlet/azure magnetic flow, 2/3 scarlet/azure spark, 4 galena debris, 5 stun star, 6/7 scarlet/azure lightning bolt from xyz to abc. */
    public void particle(int type, double x, double y, double z, double a, double b, double c) {}
}
