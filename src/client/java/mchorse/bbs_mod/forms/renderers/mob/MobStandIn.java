package mchorse.bbs_mod.forms.renderers.mob;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;

import com.mojang.authlib.GameProfile;
import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.renderers.AnzeigeEntity;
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
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.ItemStack;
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

        /* One made in a world the game has since left is dropped: ticking it would reach for that
         * world's connection (ref MobStandIn:69). Ours only re-made the stand-in when the id/NBT/
         * arm width changed, so after a world switch or a dimension change every form kept a body
         * bound to the dead level. */
        if (this.entity != null && this.entity.level() != world)
        {
            this.entity = null;
        }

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

        /* 26.2: ohne Kennung stirbt der Zeichenweg mit "Tried to access entity ID before
         * ID assignment" -- siehe AnzeigeEntity (ref MobStandIn.java:114-116). */
        AnzeigeEntity.kennungGeben(this.entity);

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

        /* 26.3 spells the previous-angle fields with the O suffix: yRotO/xRotO on Entity,
         * yHeadRotO/yBodyRotO on LivingEntity. */
        this.entity.xRotO = this.prevPitch;
        this.entity.yRotO = 0F;

        if (this.entity instanceof LivingEntity livingEntity)
        {
            livingEntity.yHeadRotO = this.prevYawHead;
            livingEntity.yBodyRotO = 0F;

            /* The stand-in is not added to a level, so its old position never advances and
             * LivingEntity.tick keeps feeding a fake movement distance into its walk animation.
             * Copy the source's walk state (as the reference version does) so idle stays idle and
             * walking keeps the recorded phase instead of freezing the limbs. */
            if (livingEntity.walkAnimation instanceof LimbAnimatorAccessor dst
                && source.getLimbAnimator() instanceof LimbAnimatorAccessor src)
            {
                dst.setPrevSpeed(src.getPrevSpeed());
                dst.setSpeed(src.getSpeed());
                dst.setPos(src.getPos());
            }
            else
            {
                livingEntity.walkAnimation.stop();
            }

            /* HumanoidArm swing */
            float handSwingProgress = source.getHandSwingProgress(0F);

            if (handSwingProgress < this.prevHandSwing)
            {
                this.prevHandSwing = 0;
            }

            if (handSwingProgress > 0 && this.prevHandSwing == 0
                && mchorse.bbs_mod.actions.types.PlayerActionState.swing(source, 0F) == null)
            {
                livingEntity.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            }

            this.prevHandSwing = handSwingProgress;
        }

        this.entity.setYRot(0F);
        this.entity.setYHeadRot(source.getHeadYaw() - source.getBodyYaw());
        this.entity.setXRot(source.getXRot());
        this.entity.setYBodyRot(0F);

        this.entity.setPos(source.getX(), source.getY(), source.getZ());
        this.entity.setDeltaMovement(source.getVelocity());
        this.entity.setOnGround(source.isOnGround());
        this.entity.setShiftKeyDown(source.isSneaking());
        this.entity.setSprinting(source.isSprinting());
        this.entity.setSwimming(source.isSwimming());
        ((EntityInvoker) this.entity).bbs$setFlag(EntityState.FALL_FLYING_FLAG, source.isFallFlying());
        this.entity.setPose(EntityState.pose(source));

        if (this.entity instanceof LivingEntity body)
        {
            mchorse.bbs_mod.film.replays.ReplayZustaende.koerper(body, source.getLeaningPitch(1F), source.getRoll());
        }

        /* Since 1.21.1 equipStack belongs to LivingEntity, not Entity */
        if (this.entity instanceof LivingEntity living)
        {
            /* equipStack is setItemSlot now; the ItemStack comes from the actor, so the morph carries
             * whatever the recorded entity was holding. */
            for (EquipmentSlot slot : EquipmentSlot.values())
            {
                ItemStack stack = source.getEquipmentStack(slot);

                /* BBS only knows the six worn slots; anything else stays empty rather than null. */
                living.setItemSlot(slot, stack == null ? ItemStack.EMPTY : stack);
            }
        }

        this.entity.tickCount = source.getAge();
        this.entity.noPhysics = true;

        this.prevYawHead = source.getHeadYaw() - source.getBodyYaw();
        this.prevPitch = source.getXRot();
    }
}
