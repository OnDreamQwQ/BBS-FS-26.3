package mchorse.bbs_mod.cubic.jem;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.math.molang.MolangParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

/**
 * .jem（OptiFine 自定义实体模型）文件加载器。
 *
 * <p>26.3 移植新增：把磁盘上的 .jem 读成 {@link JemModelParser.Result}，并支持把扩展层
 * 叠加（graft）到已有基础模型上。同目录下的 .jpm（部件动画）由 {@link DirJpmResolver} 按需读取。</p>
 */
public final class CemLoader
{
    private CemLoader() {}

    /** 读取并解析单个 .jem 文件；同目录下的 .jpm 由 resolver 自动加载。 */
    public static JemModelParser.Result load(Path jemFile, MolangParser parser) throws IOException
    {
        JsonObject root = readJson(jemFile);

        return JemModelParser.parse(root, new DirJpmResolver(jemFile.getParent()), parser);
    }

    /** 把一个 .jem 扩展层叠到基础模型上（等效 OptiFine 的层叠加），返回解析过程中的警告。 */
    public static Collection<String> graft(Model base, Path jemFile, MolangParser parser, String material) throws IOException
    {
        JemModelParser.Result baseResult = new JemModelParser.Result(base, null, List.of());
        JemModelParser.Result layer = load(jemFile, parser);

        Collection<String> warnings = JemModelParser.graft(baseResult, layer, material);

        if (layer.animation() != null && !layer.animation().isEmpty())
        {
            /* 动画对象挂在层上，钩子留给调用方（模型管理器）择机绑定 */
        }

        return warnings;
    }

    private static JsonObject readJson(Path file) throws IOException
    {
        String text = Files.readString(file, StandardCharsets.UTF_8);

        return JsonParser.parseString(text).getAsJsonObject();
    }

    /** 以 .jem 所在目录为根解析 .jpm 引用。 */
    public static final class DirJpmResolver implements JemModelParser.JpmResolver
    {
        private final Path dir;

        public DirJpmResolver(Path dir)
        {
            this.dir = dir;
        }

        @Override
        public JsonObject apply(String name)
        {
            if (name == null || this.dir == null)
            {
                return null;
            }

            String file = name.endsWith(".jpm") ? name : name + ".jpm";
            Path path = this.dir.resolve(file);

            if (!Files.isReadable(path))
            {
                return null;
            }

            try
            {
                return readJson(path);
            }
            catch (Exception e)
            {
                return null;
            }
        }
    }

    /** 扫描目录下所有 .jem，按文件名（不含扩展名）建索引；坏文件跳过并记录在返回值里。 */
    public static java.util.Map<String, JemModelParser.Result> scan(Path dir, MolangParser parser, java.util.List<String> errors)
    {
        java.util.Map<String, JemModelParser.Result> out = new java.util.LinkedHashMap<>();

        if (dir == null || !Files.isDirectory(dir))
        {
            return out;
        }

        try (java.util.stream.Stream<Path> files = Files.list(dir))
        {
            files.filter((p) -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jem"))
                 .sorted()
                 .forEach((p) ->
                 {
                     String name = p.getFileName().toString();
                     name = name.substring(0, name.length() - 4);

                     try
                     {
                         out.put(name, load(p, parser));
                     }
                     catch (Exception e)
                     {
                         if (errors != null)
                         {
                             errors.add(name + ": " + e.getMessage());
                         }
                     }
                 });
        }
        catch (Exception e)
        {
            if (errors != null)
            {
                errors.add(dir + ": " + e.getMessage());
            }
        }

        return out;
    }
}
