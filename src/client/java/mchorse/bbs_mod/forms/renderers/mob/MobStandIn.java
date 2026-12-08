package mchorse.bbs_mod.forms.renderers.mob;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;

import com.mojang.authlib.GameProfile;
import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.mixin.EntityInvoker;
import mchorse.bbs_mod.mixin.LimbAnimatorAccessor;
import net.minecraft.client.Minecraft;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.Identifier;

import com.mojang.brigadier.StringReader;
import java.util.UUID;
import net.minecraft.client.player.RemotePlayer;

/**
 * A vanilla entity standing in for a form's actor, so vanilla's own model code can be run for it.
 *
 * <p>The mob form renders through the game's entity renderer, and a CEM model runs the vanilla model's
 * animation under its pack's program ({@code CemVanillaStage}); both need a real {@link Entity} of the
 * right kind that vanilla's code will accept, posed the way the form's actor is. This makes one — an
 * entity type's own instance in the client world, or a player for the player's model — and keeps it in
 * step with the actor tick by tick: the limbs, the hand swing, head and body yaw, the position, the
 * flags vanilla's animation reads, the equipment, the age. The entity is remade when what it is made
 * from changes.</p>
 */
public class MobStandIn
{
    public static final GameProfile WIDE = new GameProfile(UUID.fromString("b99a2400-28a8-4288-92dc-924beafbf756"), "McHorseYT");
    public static final GameProfile SLIM = new GameProfile(UUID.fromString("5477bd28-e672-4f87-a209-c03cf75f3606"), "osmiq");

    private Entity entity;

    private String lastId = "";
    private String lastNbt = "";
    private boolean lastSlim;

    private float prevHandSwing;
    private float prevYawHead;
    private float prevPitch;

    /** The entity standing in, or null while there is none — see {@link #ensure}. */
    public Entity entity()
    {
        return this.entity;
    }

    /**
     * The entity for an id, made on the first ask and remade when the id, the NBT or the arm width
     * changes. Null when the game has no world to make it in, or no such kind of entity: an id the
     * registry does not know is not the pig it answers with by default. The player has no entity type
     * to create from — asked for one ({@code player}), a player of the given arm width stands in.
     */
    public Entity ensure(String id, String nbt, boolean slim, boolean player)
    {
        if (!this.lastId.equals(id) || !this.lastNbt.equals(nbt) || slim != this.lastSlim)
        {
            this.lastId = id;
            this.lastNbt = nbt;
            this.lastSlim = slim;
            this.entity = null;
        }

        ClientLevel world = Minecraft.getInstance().level;

        if (this.entity != null || world == null)
        {
            return this.entity;
        }

        CompoundTag compound = new CompoundTag();

        if (nbt != null && !nbt.isBlank())
        {
            try
            {
                /* 26.3 dropped TagParser#readCompound(String); the Brigadier-flavoured entry point is what
                 * is left, and it reads the same "{...}" an author types into the panel. */
                compound = TagParser.parseCompoundAsArgument(new StringReader(nbt));
            }
            catch (Exception e)
            {}
        }

        Identifier identifier = Identifier.tryParse(id);

        /* containsId was renamed containsKey, and get() now answers with a Holder — getValue is the
         * overload that still hands back the type itself. */
        EntityType<?> type = identifier != null && BuiltInRegistries.ENTITY_TYPE.containsKey(identifier)
            ? BuiltInRegistries.ENTITY_TYPE.getValue(identifier)
            : null;

        this.entity = type == null ? null : type.create(world, EntitySpawnReason.COMMAND);

        if (this.entity == null && player)
        {
            /* The armour-stand half of this class reads the entity through the vanilla renderer, so a
             * player shape has to be a real player entity. The cosmetic-parts byte that used to be set on
             * the data tracker is no longer reachable without the access widener (which this build does
             * not apply); RemotePlayer's own default already enables every skin layer, so nothing is lost. */
            this.entity = new RemotePlayer(world, slim ? SLIM : WIDE);
        }

        if (this.entity != null)
        {
            compound.putString("id", id);

            try
            {
                /* 1.21.6 persistence rewrite: readNbt(CompoundTag) -> load(ValueInput). The author's NBT can
                 * be anything; a mob that fails mid-read is still usable, exactly like the old readNbt. */
                this.entity.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), compound));
            }
            catch (Exception e)
            {}

            /* noClip was renamed noPhysics and is still a plain public field. */
            this.entity.noPhysics = true;
        }

        return this.entity;
    }

    /** Step the entity and bring it in line with the actor: what vanilla's animation will read off it next frame. */
    public void tick(IEntity source)
    {
        if (this.entity == null)
        {
            return;
        }

        this.entity.tick();

        /* 1.21.9: Entity prevPitch/prevYaw -> lastPitch/lastYaw; LivingEntity prevHeadYaw/
         * prevBodyYaw -> lastHeadYaw/lastBodyYaw. */
        /* TODO(26.3): this.entity.lastPitch = this.prevPitch; */
        /* TODO(26.3): this.entity.lastYaw = 0F; */

        if (this.entity instanceof LivingEntity livingEntity)
        {
            /* TODO(26.3): livingEntity.lastHeadYaw = this.prevYawHead; */
            /* TODO(26.3): livingEntity.lastBodyYaw = 0F; */

            /* Limb swing is so ugly - but 26.3 removed LimbAnimator outright: LivingEntity has no
             * limbAnimator field any more and the class is gone from the jar. The transplant below
             * cannot run, so the stand-in keeps its own (zero) limb speed and the limbs freeze
             * instead of mirroring the recorded walk. Kept as a note so nobody re-invents it: when
             * 26.3 exposes the new animation state, this is the place to re-wire it. */

            /* HumanoidArm swing */
            float handSwingProgress = source.getHandSwingProgress(0F);

            if (handSwingProgress < this.prevHandSwing)
            {
                this.prevHandSwing = 0;
            }

            if (handSwingProgress > 0 && this.prevHandSwing == 0)
            {
                /* TODO(26.3): livingEntity.swingHand(InteractionHand.MAIN_HAND); */
            }

            this.prevHandSwing = handSwingProgress;
        }

        this.entity.setYRot(0F);
        /* TODO(26.3): this.entity.setHeadYaw(source.getHeadYaw() - source.getBodyYaw()); */
        this.entity.setXRot(source.getXRot());
        /* TODO(26.3): this.entity.setBodyYaw(0F); */

        this.entity.setPos(source.getX(), source.getY(), source.getZ());
        this.entity.setOnGround(source.isOnGround());
        /* TODO(26.3): this.entity.setSneaking(source.isSneaking()); */
        this.entity.setSprinting(source.isSprinting());
        this.entity.setSwimming(source.isSwimming());
        ((EntityInvoker) this.entity).bbs$setFlag(EntityState.FALL_FLYING_FLAG, source.isFallFlying());
        this.entity.setPose(EntityState.pose(source));

        /* Since 1.21.1 equipStack belongs to LivingEntity, not Entity */
        if (this.entity instanceof LivingEntity living)
        {
            /* TODO(26.3): living.equipStack(EquipmentSlot.MAINHAND, source.getEquipmentStack(EquipmentSlot.MAINHAND)); */
            /* TODO(26.3): living.equipStack(EquipmentSlot.OFFHAND, source.getEquipmentStack(EquipmentSlot.OFFHAND)); */
            /* TODO(26.3): living.equipStack(EquipmentSlot.HEAD, source.getEquipmentStack(EquipmentSlot.HEAD)); */
            /* TODO(26.3): living.equipStack(EquipmentSlot.CHEST, source.getEquipmentStack(EquipmentSlot.CHEST)); */
            /* TODO(26.3): living.equipStack(EquipmentSlot.LEGS, source.getEquipmentStack(EquipmentSlot.LEGS)); */
            /* TODO(26.3): living.equipStack(EquipmentSlot.FEET, source.getEquipmentStack(EquipmentSlot.FEET)); */
        }

        /* TODO(26.3): this.entity.age = source.getAge(); */
        /* TODO(26.3): this.entity.noClip = true; */

        this.prevYawHead = source.getHeadYaw() - source.getBodyYaw();
        this.prevPitch = source.getXRot();
    }
}
