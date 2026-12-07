package mchorse.bbs_mod.graphics;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * 26.3 里 {@code RenderType} 没有任何 public 构造入口：{@code RenderTypes.*} 那批工厂全部以
 * {@code Identifier} 贴图为参数、pipeline 写死，无法表达 BBS 的自定义 pipeline（outline /
 * position-color / 粒子预览那几条）。真正能带自定义 {@code RenderSetup} 的入口只有两条——
 * {@code static create(String, RenderSetup)} 和 private 构造器——两者都不在外面能直接写的位置。
 *
 * <p>本仓此前能编译，只是因为 {@code .gradle/loom-cache} 里的 clientOnly jar 被人为放宽过；
 * clean 之后它会退回 package-private（access widener 那条线也已证实不可依赖：official 空壳 +
 * named 无法直接接）。所以这里用反射走「同一条真实路径」，编译期只依赖 public 的
 * {@code RenderType} / {@code RenderSetup} 类型，不再依赖被放宽过的 jar。</p>
 */
/*
 * <p><b>维护提醒</b>：{@code create} 是私有的静态工厂 + 私有构造器，不是公开 API 的一部分。
 * 若 26.4 改了这两个签名，这里会第一时间抛 {@link IllegalStateException}——届时要么改回
 * {@code RenderTypes.*} 那批公开工厂（前提是它开始接受自定义 {@code RenderSetup}），要么在本类内
 * 重写 setup 的构造路径。</p>
 *
 */
public final class RenderTypeFactory
{
    private static final Method CREATE = resolveCreate();
    private static final Constructor<RenderType> CTOR = resolveConstructor();

    private static Method resolveCreate()
    {
        try
        {
            Method method = RenderType.class.getDeclaredMethod("create", String.class, RenderSetup.class);

            method.setAccessible(true);

            return method;
        }
        catch (ReflectiveOperationException e)
        {
            return null;
        }
    }

    private static Constructor<RenderType> resolveConstructor()
    {
        try
        {
            Constructor<RenderType> constructor = RenderType.class.getDeclaredConstructor(String.class, RenderSetup.class);

            constructor.setAccessible(true);

            return constructor;
        }
        catch (ReflectiveOperationException e)
        {
            return null;
        }
    }

    /** Same semantics as vanilla's {@code RenderType.create(String, RenderSetup)}. */
    public static RenderType create(String name, RenderSetup setup)
    {
        try
        {
            if (CREATE != null)
            {
                return (RenderType) CREATE.invoke(null, name, setup);
            }

            if (CTOR != null)
            {
                return CTOR.newInstance(name, setup);
            }
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("Cannot build RenderType " + name, e);
        }

        throw new IllegalStateException("26.3 RenderType has no reachable factory for " + name);
    }

    private RenderTypeFactory()
    {}
}
