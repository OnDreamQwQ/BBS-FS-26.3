package mchorse.bbs_mod.client;

import java.lang.reflect.Field;

import com.mojang.serialization.MapCodec;

import mchorse.bbs_mod.BBSMod;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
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
            verweigert("ItemModels.ID_MAPPER", e);

            return null;
        }
    }

    private static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends ItemModel.Unbaked>> MAPPER;
    private static boolean eingeschraenkt;

    /**
     * Both ID_MAPPER tables are private static finals that only reflection can reach. Losing one
     * means BBS's own item models never load — a missing feature, not a crash, so warn once and
     * let registration become a no-op instead of aborting whatever is calling it.
     */
    private static void verweigert(String tabelle, ReflectiveOperationException e)
    {
        if (eingeschraenkt)
        {
            return;
        }

        eingeschraenkt = true;
        System.err.println("[BBS] 26.3 moved or renamed " + tabelle + " (" + e + "); BBS item models stay unregistered");
    }

    /**
 * 注册一个自定义的<b>普通</b> item model（进 {@code ItemModels.ID_MAPPER}）。
 *
 * <p><b>这不是 special model renderer 的表。</b> BBS 的 {@code gun} / {@code model_block} 属于
 * {@link SpecialModelRenderer.Unbaked}，必须用 {@link #registerSpecial}; 塞进这张表的表现是
 * "注册成功、put 不抛异常、日志零输出、模型永远加载不出来"。两张表的 key/value 类型都在
 * {@code docs/26.3-id-mappers.md} 里列着。
 *
 * <p>当前没有任何调用点，保留是为了将来真需要自定义 item model 时不至于又用错表。
 */
    public static void register(Identifier id, MapCodec<? extends ItemModel.Unbaked> codec)
    {
        if (MAPPER == null)
        {
            MAPPER = mapper();
        }

        if (MAPPER == null)
        {
            return;
        }

        MAPPER.put(id, codec);
    }

    private ItemModelsAccess()
    {}

    /* 26.3 把 special model renderer 从 item model 里拆出来了：两者各有一张 ID_MAPPER，
     * 都是 private static final —— 注册面只能反射进去，跟 ItemModels 那张同理。
     * Gun / ModelBlock 的 CODEC 是 SpecialModelRenderer.Unbaked，属于这张表，不属于 ItemModel.Unbaked。 */
    private static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> SPECIAL_MAPPER;

    private static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> specialMapper()
    {
        try
        {
            Field f = SpecialModelRenderers.class.getDeclaredField("ID_MAPPER");

            f.setAccessible(true);

            return (ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends SpecialModelRenderer.Unbaked<?>>>) f.get(null);
        }
        catch (ReflectiveOperationException e)
        {
            verweigert("SpecialModelRenderers.ID_MAPPER", e);

            return null;
        }
    }

    /** 注册一个 BBS 自带 id 的 special model renderer（26.3 前是 SpecialModelTypes.ID_MAPPER.put）。 */
    public static void registerSpecial(Identifier id, MapCodec<? extends SpecialModelRenderer.Unbaked<?>> codec)
    {
        if (SPECIAL_MAPPER == null)
        {
            SPECIAL_MAPPER = specialMapper();
        }

        if (SPECIAL_MAPPER == null)
        {
            return;
        }

        SPECIAL_MAPPER.put(id, codec);
    }

}
