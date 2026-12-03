import zipfile
d=zipfile.ZipFile(r"D:/lightread/LightRead-1.0.apk").read("classes.dex")
for s in ["点这里打开","defaultUa"]:
    print(s, s.encode() in d)