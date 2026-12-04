package com.pride.alexscaves.citadel;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/** 1.12 port of Citadel's LegSolver (paul101 / JurassiCraft, via Citadel LGPL-3.0): per-leg ground height. */
public class LegSolver {
    public final Leg[] legs;

    public LegSolver(Leg... legs) { this.legs = legs; }

    public final void update(EntityLivingBase entity, float scale) { update(entity, entity.renderYawOffset, scale); }

    public final void update(EntityLivingBase entity, float yaw, float scale) {
        double sideTheta = yaw / (180 / Math.PI);
        double sideX = Math.cos(sideTheta) * scale, sideZ = Math.sin(sideTheta) * scale;
        double forwardTheta = sideTheta + Math.PI / 2;
        double forwardX = Math.cos(forwardTheta) * scale, forwardZ = Math.sin(forwardTheta) * scale;
        for (Leg leg : legs) leg.update(entity, sideX, sideZ, forwardX, forwardZ, scale);
    }

    public static final class Leg {
        public final float forward, side;
        private final float range;
        private float height, prevHeight;
        private final boolean isWing;

        public Leg(float forward, float side, float range, boolean isWing) { this.forward = forward; this.side = side; this.range = range; this.isWing = isWing; }

        public float getHeight(float delta) { return prevHeight + (height - prevHeight) * delta; }

        public void update(EntityLivingBase e, double sideX, double sideZ, double forwardX, double forwardZ, float scale) {
            prevHeight = height;
            double posY = e.posY;
            float settled = settle(e, e.posX + sideX * side + forwardX * forward, posY, e.posZ + sideZ * side + forwardZ * forward, height);
            height = MathHelper.clamp(settled, -range * scale, range * scale);
        }

        private float settle(EntityLivingBase e, double x, double y, double z, float h) {
            BlockPos pos = new BlockPos(MathHelper.floor(x), MathHelper.floor(y + 1e-3), MathHelper.floor(z));
            float dist = getDistance(e.world, pos);
            if ((double) (1.0F - dist) < 0.001D) dist = getDistance(e.world, pos.down()) + (float) y % 1;
            else dist = (float) ((double) dist - (1.0D - y % 1.0D));
            if (e.onGround && h <= dist) return h == dist ? h : Math.min(h + 0.25F, dist);
            else if (h > 0) return h == dist ? h : Math.max(h - 0.25F, dist);
            return h;
        }

        private float getDistance(World w, BlockPos pos) {
            IBlockState s = w.getBlockState(pos);
            AxisAlignedBB box = s.getCollisionBoundingBox(w, pos);
            if (box == null || box == net.minecraft.block.Block.NULL_AABB) return 1.0F;
            return 1.0F - (float) box.maxY;
        }
    }

    public static final class Quadruped extends LegSolver {
        public final Leg backLeft, backRight, frontLeft, frontRight;
        public Quadruped(float forward, float side) { this(0, forward, side, side, 1.0F); }
        public Quadruped(float forwardCenter, float forward, float sideBack, float sideFront, float range) {
            super(new Leg(forwardCenter - forward, sideBack, range, false), new Leg(forwardCenter - forward, -sideBack, range, false),
                    new Leg(forwardCenter + forward, sideFront, range, true), new Leg(forwardCenter + forward, -sideFront, range, true));
            backLeft = legs[0]; backRight = legs[1]; frontLeft = legs[2]; frontRight = legs[3];
        }
    }
}
