package com.pride.alexscaves.item;

import com.pride.alexscaves.entity.SeekingArrowEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public class SeekingArrowItem extends ItemArrow {
    @Override public EntityArrow createArrow(World w, ItemStack s, EntityLivingBase shooter) { return new SeekingArrowEntity(w, shooter); }
}
