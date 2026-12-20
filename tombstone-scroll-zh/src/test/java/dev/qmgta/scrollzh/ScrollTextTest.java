package dev.qmgta.scrollzh;

import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.zip.ZipFile;

/** 用旧版和规整后的真实资源包检查卷轴解析，测试数据不进入客户端模组。 */
public final class ScrollTextTest {
    private static final String ROOT = "/assets/tombstone/text/";
    private static final String FIRST = ROOT + "rite_of_silent_bond_1_zh_cn.txt";

    private static ResourceProvider pack(ZipFile zip) {
        return id -> Optional.ofNullable(zip.getEntry("assets/" + id.getNamespace() + "/" + id.getPath()))
                .map(entry -> new Resource(null, () -> zip.getInputStream(entry)));
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void verifyPages(ZipFile zip, ZipFile tomb, boolean legacy) throws Exception {
        ResourceProvider resources = pack(zip);
        int translated = 0, fallback = 0;
        for (var file : tomb.stream().filter(e -> e.getName().startsWith("assets/tombstone/text/")
                && e.getName().endsWith("_en_us.txt")).toList()) {
            String path = "/" + file.getName().replace("_en_us.txt", "_zh_cn.txt");
            try (InputStream data = ScrollText.open(resources, path)) {
                if (legacy && path.startsWith(ROOT + "nights_of_nour_")) {
                    check(data == null, path);
                    fallback++;
                    continue;
                }
                String name = path.substring(1);
                if (legacy) name = name.replace("_zh_cn.txt", "_en_us-zh_cn.txt");
                try (var expected = zip.getInputStream(zip.getEntry(name))) {
                    check(data != null && Arrays.equals(expected.readAllBytes(), data.readAllBytes()), name);
                }
                translated++;
            }
        }
        int expectedFallback = legacy ? 4 : 0;
        check(translated == 20 - expectedFallback && fallback == expectedFallback, "unexpected coverage");
        System.out.println("PASS " + (legacy ? "legacy" : "normalized")
                + " " + translated + " translated, " + fallback + " fallback");
    }

    public static void main(String[] args) throws Exception {
        try (ZipFile tomb = new ZipFile(Path.of(args[0]).toFile());
             ZipFile legacy = new ZipFile(Path.of(args[1]).toFile());
             ZipFile current = new ZipFile(Path.of(args[2]).toFile())) {
            verifyPages(legacy, tomb, true);
            verifyPages(current, tomb, false);
        }
        ResourceProvider reject = id -> { throw new AssertionError("unexpected lookup: " + id); };
        for (String path : new String[]{FIRST.replace("zh_cn", "en_us"), FIRST.replace("zh_cn", "fr_fr"),
                FIRST.replace("zh_cn","zh_zh"), FIRST.replace("tombstone","other"), ROOT+"../a_1_zh_cn.txt"}) {
            check(ScrollText.open(reject,path) == null, path);
        }
        ResourceProvider both = id -> Optional.of(new Resource(null, () -> new ByteArrayInputStream(
                (id.getPath().endsWith("_zh_cn.txt") ? "\ufeff新" : "旧").getBytes(StandardCharsets.UTF_8))));
        try (var stream = ScrollText.open(both, FIRST)) {
            check(new String(stream.readAllBytes(), StandardCharsets.UTF_8).equals("新"), "priority or BOM");
        }
        for (byte[] bad : new byte[][]{{}, {32,10}, {(byte)0xc0, (byte)0xff}}) {
            ResourceProvider broken = id -> Optional.of(new Resource(null, () -> new ByteArrayInputStream(bad)));
            check(ScrollText.open(broken, FIRST) == null, "invalid input");
        }
        ResourceProvider failed = id -> Optional.of(new Resource(null, () -> { throw new IOException("test"); }));
        check(ScrollText.open(failed, FIRST) == null, "I/O failure");
        check(ScrollText.open(id -> Optional.empty(), FIRST) == null, "reload must not cache");
        System.out.println("PASS language, path, pack priority, BOM, malformed and missing files");
    }
}
