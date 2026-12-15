package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.film.capture.PlayerAppearance;
import mchorse.bbs_mod.forms.entities.IEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Legt die Hand-Posen des verfolgten Akteurs auf den echten Spieler, solange der Tracker zeichnet.
 *
 * <p>BBS2 (2.4.4) hat dafuer zusaetzlich in die private Hand-Cache von
 * {@code net.minecraft.client.player.FirstPersonHandsAndItems} hineingeschrieben (Felder
 * {@code mainHandItem}/{@code offHandItem}/{@code mainHandHeight}/{@code oMainHandHeight}/
 * {@code offHandHeight}/{@code oOffHandHeight}) und bei {@code close()} alles zurueckgesetzt.
 * 26.3 hat diese Klasse durch {@code FirstPersonHandsAndItemsRenderState} ersetzt: die Handoehen
 * stehen inzwischen im Render-State, den {@link TrackerClientClip#applyExtractedHandState} bei
 * jedem Bild setzt. Der Reflexionsteil ist damit gegenstandslos und hier bewusst weggelassen —
 * uebrig bleibt genau die Huelle: was am Spieler veraendert wird, wird beim Schliessen
 * zurueckgesetzt.</p>
 */
public final class TrackedHandExtraction implements AutoCloseable
{
    private final LocalPlayer player;
    private final int slot;
    private final int selected;
    private final int hurtTime;
    private final HumanoidArm mainArm;
    private final ItemStack originalMain;
    private final ItemStack originalOff;
    private boolean closed;
    private TrackedItemUseScope use;

    public static TrackedHandExtraction open(IEntity source)
    {
        TrackedHandExtraction scope = new TrackedHandExtraction(source.getSelectedSlot());

        try
        {
            ItemStack main = source.getHotbarItem(scope.slot);
            ItemStack off = source.getEquipmentStack(EquipmentSlot.OFFHAND);
            main = main == null ? ItemStack.EMPTY : main.copy();
            off = off == null ? ItemStack.EMPTY : off.copy();
            scope.player.getInventory().setSelectedSlot(scope.slot);
            scope.player.getInventory().setItem(scope.slot, main);
            scope.player.getInventory().setItem(Inventory.SLOT_OFFHAND, off);
            scope.player.hurtTime = source.getHurtTimer();
            scope.player.setMainArm(PlayerAppearance.mainArm(source, scope.mainArm));
            scope.use = new TrackedItemUseScope(scope.player, source);

            return scope;
        }
        catch (RuntimeException error)
        {
            try
            {
                scope.close();
            }
            catch (RuntimeException restoreError)
            {
                error.addSuppressed(restoreError);
            }

            throw new IllegalStateException("Cannot prepare tracked native hand items", error);
        }
    }

    private TrackedHandExtraction(int slot)
    {
        this.player = Minecraft.getInstance().player;

        if (this.player == null || slot < 0 || slot >= 9)
        {
            throw new IllegalStateException("Tracked hand extraction needs a player and valid hotbar slot: " + slot);
        }

        this.slot = slot;
        this.selected = this.player.getInventory().getSelectedSlot();
        this.hurtTime = this.player.hurtTime;
        this.mainArm = this.player.getMainArm();
        this.originalMain = this.player.getInventory().getItem(slot).copy();
        this.originalOff = this.player.getInventory().getItem(Inventory.SLOT_OFFHAND).copy();
    }

    @Override
    public void close()
    {
        if (this.closed)
        {
            return;
        }

        this.closed = true;

        this.player.getInventory().setItem(this.slot, this.originalMain);
        this.player.getInventory().setItem(Inventory.SLOT_OFFHAND, this.originalOff);
        this.player.getInventory().setSelectedSlot(this.selected);
        this.player.hurtTime = this.hurtTime;
        this.player.setMainArm(this.mainArm);

        if (this.use != null)
        {
            this.use.close();
        }
    }
}
