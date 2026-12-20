"""用 JDK 21 编译客户端补丁，只打包自有类和 NeoForge 元数据。"""
from pathlib import Path
import os
import subprocess
import sys
import zipfile

SOURCE = Path(__file__).resolve().parent / 'src/main'
NAME = 'tombstone-scroll-zh-1.21.1-0.1.0.jar'


def build(deps, tombstone, dest):
    classes = dest.parent / 'classes'
    classes.mkdir(exist_ok=True, parents=True)
    files = sorted((SOURCE / 'java').rglob('*.java'))
    classpath = os.pathsep.join(map(str, [deps / '*', tombstone]))
    subprocess.run(['javac', '-J-XX:-UsePerfData', '-proc:none', '-encoding', 'UTF-8',
                    '--release', '21', '-classpath', classpath, '-d', str(classes),
                    *map(str, files)], check=True)

    target = dest / 'mods' / NAME
    target.parent.mkdir(parents=True, exist_ok=True)
    entries = {'META-INF/MANIFEST.MF': b'Manifest-Version: 1.0\r\nFMLModType: MOD\r\n\r\n'}
    for file in files:
        name = file.relative_to(SOURCE / 'java').with_suffix('.class').as_posix()
        entries[name] = (classes / name).read_bytes()
    for resource in ['META-INF/neoforge.mods.toml', 'tombstone_scroll_zh.mixins.json']:
        entries[resource] = (SOURCE / 'resources' / resource).read_bytes()
    with zipfile.ZipFile(target, 'w') as jar:
        for path, body in entries.items():
            jar.writestr(zipfile.ZipInfo(path), body, compress_type=zipfile.ZIP_DEFLATED)
    print(target)


if __name__ == '__main__':
    if len(sys.argv) != 4:
        raise SystemExit('build.py <编译库目录> <Tombstone 9.5.6 JAR> <实测输出目录>')
    build(*map(Path, sys.argv[1:]))
