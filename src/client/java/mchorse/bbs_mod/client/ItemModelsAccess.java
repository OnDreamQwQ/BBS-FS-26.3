package mchorse.bbs_mod.client;

import java.lang.reflect.Field;

import com.mojang.serialization.MapCodec;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * 26.3 删掉了 {@code SpecialModelTypes}（jar 里 9 个 SpecialModel* 类中无此类）；
 * 它的 {@code ID_MAPPER} 现在叫 {@code ItemModels.ID_MAPPER}
 * （{@code private static final ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends ItemModel$Unbaked>>}）。
 *
 * <p>{@code LateBoundIdMapper.put} 本身是 public，只有那个字段是 private，
 * 所以这里只需要反射取字段——不碰任何行为。</p>
 */
public final class ItemModelsAccess
{
    @SuppressWarnings("unchecked")
    private static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends ItemModel.Unbaked>> mapper()
    {
        try
        {
            Field f = ItemModels.class.getDeclaredField("ID_MAPPER");

            f.setAccessible(true);

            return (ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends ItemModel.Unbaked>>) f.get(null);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("BBS: 26.3 moved or renamed ItemModels.ID_MAPPER — ItemModelsAccess needs updating", e);
        }
    }

    private static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends ItemModel.Unbaked>> MAPPER;

    /** 注册一个 BBS 自带 id 的 special item model（对应 26.3 前的 {@code SpecialModelTypes.ID_MAPPER.put}）。 */
    public static void register(Identifier id, MapCodec<? extends ItemModel.Unbaked> codec)
    {
        if (MAPPER == null)
        {
            MAPPER = mapper();
        }

        MAPPER.put(id, codec);
    }

    private ItemModelsAccess()
    {}
}
