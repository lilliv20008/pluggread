#!/usr/bin/env python3
"""把 classes.dex 打进 base.apk，按 4 字节对齐写入（等价 zipalign 的作用）。"""
import sys, zipfile, struct, shutil, os

base, dex, out = sys.argv[1], sys.argv[2], sys.argv[3]
zin = zipfile.ZipFile(base)
zout = zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED)
names = zin.namelist()
# AndroidManifest 必须是第一个条目
order = [n for n in names if n == 'AndroidManifest.xml'] + [n for n in names if n != 'AndroidManifest.xml']

def aligned_extra(offset, base_extra, align=4):
    pad = (align - (offset % align)) % align
    if pad == 0:
        return base_extra
    if pad < 4:
        pad += align
    body = pad - 4
    return base_extra + b'\x99\x99' + struct.pack('<H', body) + b'\x00' * body

for n in order:
    info = zin.getinfo(n)
    name_b = n.encode('utf-8')
    # 当前写入位置 + 本地头 + 文件名 → 数据起始偏移
    offset = zout.fp.tell() + 30 + len(name_b) + len(info.extra)
    zi = zipfile.ZipInfo(n, date_time=info.date_time)
    zi.compress_type = zipfile.ZIP_STORED if n in ('resources.arsc',) else info.compress_type
    zi.external_attr = info.external_attr
    zi.internal_attr = info.internal_attr
    zi.create_system = info.create_system
    extra = aligned_extra(offset, info.extra or b'')
    zi.extra = extra
    data = zin.read(n)
    zout.writestr(zi, data)

# dex：解压存（便于对齐 mmap），数据前补 4 字节对齐
dexdata = open(dex, 'rb').read()
offset = zout.fp.tell() + 30 + len('classes.dex')
zi = zipfile.ZipInfo('classes.dex', date_time=(2024, 1, 1, 0, 0, 0))
zi.compress_type = zipfile.ZIP_STORED
zi.external_attr = 0o644 << 16
extra = aligned_extra(offset, b'')
zi.extra = extra
zout.writestr(zi, dexdata)
zout.close()
zin.close()
print('packed', out, os.path.getsize(out), 'bytes')
