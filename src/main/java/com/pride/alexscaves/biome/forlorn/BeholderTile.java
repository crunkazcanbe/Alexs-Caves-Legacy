package com.pride.alexscaves.biome.forlorn;

import com.pride.alexscaves.registry.ACSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;

/** BeholderBlockEntity: the eye idly spins, or follows the look of whoever watches through it with an Occult Gem. */
public class BeholderTile extends TileEntity implements ITickable {
    int usingId = -1, prevUsingId = -1, age, soundCooldown = 40;
    float eyeX, prevEyeX, eyeY, prevEyeY;

    @Override
    public void update() {
        prevEyeX = eyeX; prevEyeY = eyeY; age++;
        Entity using = usingId < 0 ? null : world.getEntityByID(usingId);
        if (using == null) { eyeX = approach(eyeX, 0, 10); eyeY += 1F; }
        else { eyeX = approach(eyeX, using.rotationPitch, 10); eyeY = approach(eyeY, using.rotationYaw, 10); }
        if (soundCooldown-- <= 0) {
            soundCooldown = world.rand.nextInt(100) + 100;
            world.playSound(null, pos, ACSounds.get(usingId == -1 ? "beholder_idle" : "beholder_view_idle"), SoundCategory.BLOCKS, 1F, 1F);
        }
        if (!world.isRemote) {
            if (using == null && usingId != -1) usingId = -1;
            if (prevUsingId != usingId) { prevUsingId = usingId; world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 2); markDirty(); }
        }
    }

    private static float approach(float from, float to, float step) { return from < to ? Math.min(from + step, to) : Math.max(from - step, to); }

    public float eyeX(float pt) { return prevEyeX + (eyeX - prevEyeX) * pt; }
    public float eyeY(float pt) { return prevEyeY + (eyeY - prevEyeY) * pt; }
    public int age() { return age; }
    public Entity user() { return usingId < 0 ? null : world.getEntityByID(usingId); }

    public void startObserving(EntityPlayer p) {
        ForlornProjectiles.BeholderEye eye = new ForlornProjectiles.BeholderEye(world, pos, p);
        world.spawnEntity(eye);
        usingId = eye.getEntityId();
        p.sendStatusMessage(new TextComponentTranslation("item.alexscaves.occult_gem.start_observing"), true);
        world.playSound(null, pos, ACSounds.get("beholder_enter"), SoundCategory.BLOCKS, 1F, 1F);
        ForlornNetwork.sendBeholderView((net.minecraft.entity.player.EntityPlayerMP) p, eye.getEntityId());
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound t) { super.writeToNBT(t); t.setInteger("UsingEntityID", usingId); return t; }
    @Override public void readFromNBT(NBTTagCompound t) { super.readFromNBT(t); usingId = t.getInteger("UsingEntityID"); }
    @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
    @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }
    @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) { usingId = pkt.getNbtCompound().getInteger("UsingEntityID"); }
    @Override public double getMaxRenderDistanceSquared() { return 128 * 128; }
}
