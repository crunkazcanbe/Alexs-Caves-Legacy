package com.pride.alexscaves.tech;

import com.pride.alexscaves.registry.ACItems;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;

public final class TechItems {
    private TechItems() {}

    public static final Item QUARRY_SMASHER = ACItems.reg("quarry_smasher", new QuarrySmasherItem());
    public static final Item HOLOCODER = ACItems.reg("holocoder", new Holocoder());
    public static final Item POLARITY_ARMOR_TRIM_SMITHING_TEMPLATE = ACItems.reg("polarity_armor_trim_smithing_template", new Template());
    public static final Item FLOATER = ACItems.reg("floater", new Floater());

    static void load() {}

    /** QuarrySmasherItem: places an inactive smasher where you look. */
    public static class QuarrySmasherItem extends Item {
        public QuarrySmasherItem() { setMaxStackSize(1); }
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            RayTraceResult hit = rayTrace(w, p, true);
            if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return new ActionResult<>(EnumActionResult.PASS, s);
            Vec3d v = hit.hitVec;
            QuarrySmasherEntity e = new QuarrySmasherEntity(w);
            e.setPosition(v.x, v.y, v.z);
            e.rotationYaw = p.rotationYaw;
            e.setInactive(true);
            if (!w.getCollisionBoxes(e, e.getEntityBoundingBox()).isEmpty()) return new ActionResult<>(EnumActionResult.FAIL, s);
            if (!w.isRemote) { w.spawnEntity(e); if (!p.capabilities.isCreativeMode) s.shrink(1); }
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    /** HolocoderItem: right-click a mob to record it (CommonEvents.playerEntityInteract); feed it to a hologram projector. */
    public static class Holocoder extends Item {
        public Holocoder() {
            setMaxStackSize(1);
            addPropertyOverride(new ResourceLocation("alexscaves", "bound"), (s, w, e) -> s.hasTagCompound() && s.getTagCompound().hasKey("BoundEntityTag") ? 1F : 0F);
        }
        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            if (s.hasTagCompound() && s.getTagCompound().hasKey("BoundEntityTag")) {
                String id = s.getTagCompound().getCompoundTag("BoundEntityTag").getString("id");
                String name = "minecraft:player".equals(id) ? s.getTagCompound().getCompoundTag("BoundEntityTag").getString("Name") : net.minecraft.util.text.translation.I18n.translateToLocal("entity." + EntityList.getTranslationName(new ResourceLocation(id)) + ".name");
                tip.add(TextFormatting.GRAY + name);
            }
        }
    }

    /** Smithing template: 1.12 has no smithing table, so trim = crafting grid (armor + template + trim material), see TrimRecipe. */
    public static class Template extends Item {
        @Override public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + net.minecraft.util.text.translation.I18n.translateToLocal("item.alexscaves.polarity_armor_trim_smithing_template.desc"));
        }
    }

    /** FloaterItem: in water, spawns a floater and puts you (and your mount) on it. */
    public static class Floater extends Item {
        @Override public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            if (!p.isInWater() || p.isSneaking()) return new ActionResult<>(EnumActionResult.PASS, s);
            FloaterEntity f = new FloaterEntity(w);
            f.setLocationAndAngles(p.posX, p.posY, p.posZ, p.rotationYaw, 0);
            if (!w.isRemote) { w.spawnEntity(f); p.getLowestRidingEntity().startRiding(f); }
            if (!p.capabilities.isCreativeMode) s.shrink(1);
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }
    }

    static boolean bindHolocoder(EntityPlayer p, EnumHand hand, Entity target) {
        ItemStack s = p.getHeldItem(hand);
        if (s.getItem() != HOLOCODER || !(target instanceof net.minecraft.entity.EntityLivingBase) || target instanceof net.minecraft.entity.item.EntityArmorStand || !target.isEntityAlive()) return false;
        if (p.world.isRemote) return true;
        net.minecraft.nbt.NBTTagCompound tag = s.hasTagCompound() ? s.getTagCompound() : new net.minecraft.nbt.NBTTagCompound();
        tag.setUniqueId("BoundEntityUUID", target.getUniqueID());
        net.minecraft.nbt.NBTTagCompound et;
        if (target instanceof EntityPlayer) {
            et = new net.minecraft.nbt.NBTTagCompound();
            et.setString("id", "minecraft:player");
            et.setUniqueId("UUID", target.getUniqueID());
            et.setString("Name", target.getName());
        } else {
            et = new net.minecraft.nbt.NBTTagCompound();
            target.writeToNBTOptional(et);
            et.removeTag("Passengers");
        }
        tag.setTag("BoundEntityTag", et);
        ItemStack out = new ItemStack(HOLOCODER);
        out.setTagCompound(tag);
        s.shrink(1);
        p.swingArm(hand);
        if (!p.inventory.addItemStackToInventory(out)) p.dropItem(out, false);
        return true;
    }

}
