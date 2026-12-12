package mchorse.bbs_mod.ui.film.utils.undo;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.undo.IUndo;

/** Undo a newly authored FormProperties track without replacing unrelated animation channels. */
public final class AnimationChannelPresenceUndo extends FilmEditorUndo
{
    private final String replayUuid;
    private final String channel;
    private final MapType after;

    public AnimationChannelPresenceUndo(Replay replay, KeyframeChannel<?> channel)
    {
        this(replay.uuid.get(), channel.getId(), channel.toData().copy().asMap());
    }

    private AnimationChannelPresenceUndo(String replayUuid, String channel, MapType after)
    {
        if (replayUuid.isBlank() || channel.isBlank() || !after.has("keyframes") || !after.get("keyframes").isList())
            throw new IllegalArgumentException("Animation track checkpoint requires an actor, channel and native keyframes");
        this.replayUuid = replayUuid;
        this.channel = channel;
        this.after = after.copy().asMap();
        this.factory();
    }

    private IKeyframeFactory<?> factory()
    {
        IKeyframeFactory<?> factory = KeyframeFactories.FACTORIES.get(this.after.getString("type"));
        if (factory == null) throw new IllegalStateException("Animation track checkpoint has an unknown value factory");
        return factory;
    }

    private Replay replay(Film film)
    {
        return film.replays.getList().stream().filter(replay -> replay.uuid.get().equals(this.replayUuid))
            .findFirst().orElseThrow(() -> new IllegalStateException("Track actor no longer exists: " + this.replayUuid));
    }

    /* Our FormProperties is keyed by TrackId (the fork's track model), the reference's by the
     * raw string key. TrackId.parse is the exact inverse of toKey(), and both are null-safe here
     * because an absent channel means "no such track" in both models. */
    private TrackId track()
    {
        return this.channel == null ? null : TrackId.parse(this.channel);
    }

    public void preflight(Film film)
    {
        Replay replay = this.replay(film);

        if (this.track() == null)
        {
            return;
        }

        KeyframeChannel<?> existing = replay.properties.get(this.track());
        if (existing != null && existing.getFactory() != this.factory())
            throw new IllegalStateException("Track value factory changed: " + this.channel);
        /* The native edit guard also protects leased bone tracks that are currently absent. */
        KeyframeChannel<?> target = existing == null ? replay.properties.register(this.track(), this.factory()) : existing;
        try
        {
            if (Film.editGuard != null) Film.editGuard.accept(film, target);
        }
        finally
        {
            if (existing == null) remove(replay, this.channel);
        }
    }

    private static void remove(Replay replay, String name)
    {
        TrackId track = name == null ? null : TrackId.parse(name);

        if (track != null)
        {
            replay.properties.remove(track);
        }
    }

    @Override
    public void undo(ValueGroup context)
    {
        remove(this.replay((Film) context), this.channel);
    }

    @Override
    public void redo(ValueGroup context)
    {
        if (this.track() == null)
        {
            return;
        }

        this.replay((Film) context).properties.register(this.track(), this.factory()).fromData(this.after.copy());
    }

    public MapType toData()
    {
        MapType data = new MapType();
        data.putString("replay_uuid", this.replayUuid);
        data.putString("channel", this.channel);
        data.put("after", this.after.copy());
        return data;
    }

    public static AnimationChannelPresenceUndo fromData(MapType data)
    {
        for (String key : data.keys())
            if (!java.util.Set.of("t", "replay_uuid", "channel", "after").contains(key))
                throw new IllegalArgumentException("Unknown animation track checkpoint field: " + key);
        BaseType after = data.get("after");
        if (after == null || !after.isMap()) throw new IllegalArgumentException("Missing native animation track data");
        return new AnimationChannelPresenceUndo(data.getString("replay_uuid"), data.getString("channel"), after.asMap());
    }

    @Override
    public IUndo<ValueGroup> noMerging() { return this; }

    @Override
    public boolean isMergeable(IUndo<ValueGroup> undo) { return false; }

    @Override
    public void merge(IUndo<ValueGroup> undo) { throw new IllegalStateException("Track creation cannot merge"); }
}
