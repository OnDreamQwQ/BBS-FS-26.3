package mchorse.bbs_mod.forms;

import mchorse.bbs_mod.data.migration.FormStableIds;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.UnknownForm;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.factory.MapFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class FormArchitect extends MapFactory<Form, Void>
{
    /** Steps an addon added to the making of every form. See {@link #registerModifier}. */
    private static final List<Consumer<Form>> MODIFIERS = new ArrayList<>();

    @Override
    public String getTypeKey()
    {
        return "id";
    }

    /**
     * Points the stable-id migration at this factory once, so it can leave unknown types alone.
     */
    public FormArchitect()
    {
        FormStableIds.UNKNOWN = (part) -> !this.has(part);
    }

    /**
     * Every form read anywhere passes through here, so this is where form fragments living outside
     * the versioned documents — model blocks, morphs, items, old clipboards — get their body part
     * ids on first contact. Film documents arrive already converted (see {@code FilmStableIds});
     * for them this is a no-op walk.
     */
    @Override
    public Form fromData(MapType data)
    {
        if (data == null)
        {
            return null;
        }

        /* Two rules, both about not destroying what we were handed:
         *
         * 1. An unknown type is not migrated at all: the stand-in writes its payload back byte for
         *    byte, so an id stamped in here would survive as a change to data this build cannot
         *    interpret.
         * 2. Migration runs on a copy. The caller's map is an item stack's component or a chunk's
         *    NBT; rewriting it in place would alter data that was merely being read. Only the parsed
         *    form carries the migrated shape, and the next save writes that back. */
        if (!this.has(data))
        {
            return super.fromData(data);
        }

        MapType migrated = (MapType) data.copy();

        FormStableIds.ensure(migrated);

        return super.fromData(migrated);
    }

    /**
     * Adds a step that runs on every form BBS makes, so an addon can put values of its own on
     * forms it did not write.
     *
     * <p>Everything else follows from the value existing: it is saved and read like any other,
     * the timeline finds a track for it because the track catalogue walks a form's values
     * rather than a list of names, and its keyframes work because the value carries its own
     * factory. Give it your namespace, or it will be dropped from the data whenever your addon
     * is not loaded.</p>
     *
     * <p>The palette's forms are templates and are built directly, so they are not modified;
     * anything that lands in a scene is copied, and a copy is read through here.</p>
     */
    public static void registerModifier(Consumer<Form> modifier)
    {
        MODIFIERS.add(modifier);
    }

    @Override
    public Form create(Link type)
    {
        Form form = super.create(type);

        for (int i = 0; i < MODIFIERS.size(); i++)
        {
            MODIFIERS.get(i).accept(form);
        }

        return form;
    }

    /**
     * A stand-in is deliberately left alone: it hands its data back exactly as it was read, so
     * anything added to it would be dropped on save anyway.
     */
    @Override
    public Form createUnknown(Link type, MapType data)
    {
        return new UnknownForm(type);
    }

    public boolean has(MapType data)
    {
        if (data.has(this.getTypeKey()))
        {
            Link id = Link.create(data.getString(this.getTypeKey()));

            return this.factory.containsKey(id);
        }

        return false;
    }
}
