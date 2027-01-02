"""Stage only the CPU JNI dependencies from the checked Android runtime."""
import hashlib
from pathlib import Path
import re
import subprocess
import sys
from urllib.request import urlopen
import xml.etree.ElementTree as ET
from zipfile import ZipFile
from io import BytesIO

GROUP = 'com.google.ai.edge.litert'
BASE = 'https://dl.google.com/dl/android/maven2/com/google/ai/edge/'
# From the installed-control V9b.3 APK. Do not substitute another CPU runtime.
PINS = {'libLiteRt.so': '266fee9eb93ff340dd92eda0c8f032683653bef89a8c6c47b22b17711ba67e52',
        'liblitertlm_jni.so': '4180e9a025a2e527d0fa4e3f81a43127e6b3645e4e3f2bd591e0c2efc368d189'}


def load(url):
    with urlopen(url, timeout=90) as response:
        return response.read()


def extract(aar, dest, name):
    with ZipFile(BytesIO(aar)) as z:
        path = 'jni/arm64-v8a/' + name
        if path not in z.namelist():
            return False
        data = z.read(path)
    if hashlib.sha256(data).hexdigest() != PINS[name]:
        raise ValueError('unexpected ARM64 library ' + name)
    (dest/name).write_bytes(data)
    return True


def stage(dest, stock):
    dest.mkdir(parents=True, exist_ok=True)
    prefix = BASE + 'litertlm/litertlm-android/0.21.0/litertlm-android-0.21.0'
    dep = 'libLiteRt.so'
    jni = 'liblitertlm_jni.so'
    if stock:
        data = load(prefix+'.aar')
        if not extract(data, dest, jni):
            raise ValueError('missing JNI')
        if extract(data, dest, dep):
            return
    elif dep not in subprocess.check_output(['readelf', '-d', dest/jni], text=True):
        return
    pom = ET.fromstring(load(prefix+'.pom'))
    for dependency in pom.findall('./{*}dependencies/{*}dependency'):
        if dependency.findtext('{*}groupId') != GROUP or dependency.findtext('{*}artifactId') != 'litert':
            continue
        version = dependency.findtext('{*}version', '').strip('[]')
        if not re.fullmatch(r'[0-9][0-9a-zA-Z.-]*', version):
            raise ValueError('missing pinned LiteRT version')
        if extract(load(BASE+f'litert/litert/{version}/litert-{version}.aar'),dest,dep):
            return
    raise ValueError('required ARM64 LiteRT missing')


if __name__ == '__main__':
    if len(sys.argv) != 3 or sys.argv[2] not in ('stock','v2'):
        raise SystemExit('runtime_libs.py DEST stock|v2')
    stage(Path(sys.argv[1]),sys.argv[2]=='stock')
