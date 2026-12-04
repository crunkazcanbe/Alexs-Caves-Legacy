package com.pride.alexscaves.biome.toxic;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** Sneak-use on a nuclear bomb to link it; use anywhere (same dimension) to set it off. */
public class RemoteDetonatorItem extends Item {
    public RemoteDetonatorItem() { setMaxStackSize(1); }

    @Override
    public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand hand, EnumFacing f, float hx, float hy, float hz) {
        if (w.getBlockState(pos).getBlock() != ToxicBlocks.NUCLEAR_BOMB) return EnumActionResult.PASS;
        ItemStack s = p.getHeldItem(hand);
        NBTTagCompound t = s.hasTagCompound() ? s.getTagCompound() : new NBTTagCompound();
        t.setLong("BombPos", pos.toLong());
        t.setInteger("BombDimension", w.provider.getDimension());
        s.setTagCompound(t);
        w.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.PLAYERS, 1F, 1.5F);
        if (!w.isRemote) p.sendStatusMessage(new TextComponentTranslation("item.alexscaves.remote_detonator.desc", pos.getX(), pos.getY(), pos.getZ()), true);
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
        ItemStack s = p.getHeldItem(hand);
        NBTTagCompound t = s.getTagCompound();
        if (t == null || !t.hasKey("BombPos")) return new ActionResult<>(EnumActionResult.PASS, s);
        if (!w.isRemote && w instanceof WorldServer) {
            WorldServer dim = ((WorldServer) w).getMinecraftServer().getWorld(t.getInteger("BombDimension"));
            BlockPos pos = BlockPos.fromLong(t.getLong("BombPos"));
            dim.getChunkFromBlockCoords(pos);
            if (dim.getBlockState(pos).getBlock() == ToxicBlocks.NUCLEAR_BOMB) {
                dim.setBlockToAir(pos);
                ToxicBlockTypes.NuclearBomb.prime(dim, pos);
            }
            t.removeTag("BombPos");
            t.removeTag("BombDimension");
        }
        w.playSound(null, p.posX, p.posY, p.posZ, net.minecraft.init.SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.PLAYERS, 1F, 1F);
        return new ActionResult<>(EnumActionResult.SUCCESS, s);
    }

    @Override public boolean hasEffect(ItemStack s) { return s.hasTagCompound() && s.getTagCompound().hasKey("BombPos"); }
}
