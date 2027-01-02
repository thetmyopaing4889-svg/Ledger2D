"""Check native binaries from Gradle's Android runtime graph before staging."""
import hashlib
from pathlib import Path
import subprocess
import sys
from zipfile import ZipFile

# Installed-control V9b.3 APK. Do not substitute another CPU runtime.
PINS = {'libLiteRt.so': '266fee9eb93ff340dd92eda0c8f032683653bef89a8c6c47b22b17711ba67e52',
        'liblitertlm_jni.so': '4180e9a025a2e527d0fa4e3f81a43127e6b3645e4e3f2bd591e0c2efc368d189'}


def stage(dest, stock, packages):
    dest.mkdir(parents=True, exist_ok=True)
    dep = 'libLiteRt.so'
    jni = 'liblitertlm_jni.so'
    needed = {dep, jni} if stock else {dep}
    if not stock and dep not in subprocess.check_output(['readelf', '-d', dest/jni], text=True):
        return
    found = set()
    for package in packages:
        with ZipFile(package) as archive:
            for name in needed:
                path = 'jni/arm64-v8a/' + name
                if path not in archive.namelist():
                    continue
                data = archive.read(path)
                if hashlib.sha256(data).hexdigest() != PINS[name]:
                    raise ValueError('unexpected ARM64 library ' + name)
                (dest/name).write_bytes(data)
                print('Pinned',name,Path(package).name)
                found.add(name)
    if needed != found:
        raise ValueError('required ARM64 libraries missing ' + str(needed-found))


if __name__ == '__main__':
    if len(sys.argv) != 4 or sys.argv[2] not in ('stock','v2'):
        raise SystemExit('runtime_libs.py DEST stock|v2 package-list')
    stage(Path(sys.argv[1]),sys.argv[2]=='stock',Path(sys.argv[3]).read_text().splitlines())
