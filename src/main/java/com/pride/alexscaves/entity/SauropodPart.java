package com.pride.alexscaves.entity;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Neck / tail segment of a sauropod (SauropodPartEntity), tracked client+server as a plain position chain. */
public class SauropodPart {
    public final SauropodBaseEntity parent;
    public final Object connectedTo;
    public final float width, height;
    public double x, y, z, prevX, prevY, prevZ;

    public SauropodPart(SauropodBaseEntity parent, Object connectedTo, float width, float height) {
        this.parent = parent; this.connectedTo = connectedTo; this.width = width; this.height = height;
    }

    public void setPosCenteredY(Vec3d c) {
        prevX = x; prevY = y; prevZ = z;
        x = c.x; y = c.y - height * 0.5F * parent.getScale(); z = c.z;
    }

    public Vec3d position(float pt) { return new Vec3d(prevX + (x - prevX) * pt, prevY + (y - prevY) * pt, prevZ + (z - prevZ) * pt); }
    public Vec3d centeredPosition() { return new Vec3d(x, y + height * 0.5F * parent.getScale(), z); }
    public Vec3d centeredPosition(float pt) { return position(pt).addVector(0, height * 0.5F * parent.getScale(), 0); }

    public float calculateAnimationAngle(float pt, boolean pitch) {
        Vec3d connection;
        if (connectedTo instanceof SauropodPart) connection = ((SauropodPart) connectedTo).centeredPosition(pt);
        else {
            SauropodBaseEntity p = parent;
            connection = new Vec3d(p.prevPosX + (p.posX - p.prevPosX) * pt, p.prevPosY + (p.posY - p.prevPosY) * pt, p.prevPosZ + (p.posZ - p.prevPosZ) * pt).addVector(0, p.height * 0.5F - p.getLegSolverBodyOffset(), 0);
        }
        if (this == parent.neckPart1) connection = connection.addVector(0, 2F * parent.getScale(), 0);
        float parentRot = -(parent.prevRenderYawOffset + (parent.renderYawOffset - parent.prevRenderYawOffset) * pt) - 90F;
        Vec3d center = centeredPosition(pt);
        Vec3d offset = connection.subtract(center).normalize();
        Vec3d back = center.add(offset.scale(-1 * width * parent.getScale()));
        double d0 = connection.x - back.x, d1 = connection.y - back.y, d2 = connection.z - back.z;
        if (pitch) {
            double d3 = MathHelper.sqrt(d0 * d0 + d2 * d2);
            return MathHelper.wrapDegrees((float) (-(MathHelper.atan2(d1, d3) * 180.0F / (float) Math.PI)));
        }
        return (float) (MathHelper.atan2(d2, d0) * 57.2957763671875D) + parentRot;
    }
}
