package dev.qmgta.scrollzh;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

public final class ScrollText {
    private static final Pattern CHINESE_SCROLL =
            Pattern.compile("/assets/tombstone/(text/[a-z0-9_]+_[0-9]+)_zh_cn\\.txt");
    private static final System.Logger LOG = System.getLogger("tombstone_scroll_zh");

    private ScrollText() {}

    /** 每次打开都按当前资源包顺序查找，返回 null 时继续走墓碑模组的读取逻辑。 */
    public static InputStream open(ResourceProvider resources, String path) {
        var match = CHINESE_SCROLL.matcher(path);
        if (!match.matches()) return null;

        String stem = match.group(1);
        InputStream current = read(resources, stem + "_zh_cn.txt");
        return current != null ? current : read(resources, stem + "_en_us-zh_cn.txt");
    }

    private static InputStream read(ResourceProvider resources, String file) {
        var id = ResourceLocation.fromNamespaceAndPath("tombstone", file);
        try {
            var resource = resources.getResource(id);
            if (resource.isEmpty()) return null;

            // 在原模组的异步读取线程中取完整正文，避免资源重载后继续持有旧 ZIP 的流。
            byte[] bytes;
            try (var stream = resource.get().open()) {
                bytes = stream.readAllBytes();
            }
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            int skip = text.startsWith("\uFEFF") ? 3 : 0;
            if ((skip == 0 ? text : text.substring(1)).isBlank()) return null;
            LOG.log(System.Logger.Level.DEBUG, "Loaded scroll " + id);
            return new ByteArrayInputStream(bytes, skip, bytes.length - skip);
        } catch (IOException | IllegalStateException ex) {
            LOG.log(System.Logger.Level.WARNING, "Cannot read scroll " + id, ex);
            return null;
        }
    }
}
