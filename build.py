"""Build the Helium Textures Fabric client mod with JDK 21 and a local game installation."""
from pathlib import Path
import json, os, subprocess, tempfile, zipfile, urllib.request
os.chdir(Path(__file__).resolve().parent)
mc=Path(os.environ.get("MC_DIR",Path(os.environ.get("APPDATA",Path.home()))/".minecraft"))
game="1.21.11"
loader="0.18.4"
profile=f"fabric-loader-{loader}-{game}"
inter=mc/".fabric"/"remappedJars"/f"minecraft-{game}-{loader}"/"client-intermediary.jar"
if not inter.is_file():
    raise SystemExit(f"Launch Fabric {loader} for {game} once first. Missing {inter}")
cp=[]
for v in [profile,game]:
    for lib in json.loads((mc/"versions"/v/(v+".json")).read_text(encoding="utf-8"))["libraries"]:
        n=lib["name"].split(":")
        if len(n)>3:continue
        p=mc/"libraries"/n[0].replace(".","/")/n[1]/n[2]/("-".join(n[1:])+".jar")
        if p.is_file():cp.append(str(p))
tools=Path("build/tools")
tools.mkdir(parents=True,exist_ok=True)
def tool(group,name,ver):
    filename=f"{name}-{ver}.jar"
    cache=Path.home()/".gradle/caches/modules-2/files-2.1"/group/name/ver
    local=next(cache.glob("*/"+filename),tools/filename)
    if not local.is_file():
        repo="https://maven.fabricmc.net" if group=="net.fabricmc" else "https://repo.maven.apache.org/maven2"
        url=f"{repo}/{group.replace('.','/')}/{name}/{ver}/{filename}"
        print(f"Downloading {name} {ver}")
        with urllib.request.urlopen(url,timeout=60) as response:
            data=response.read()
        local.write_bytes(data)
    return str(local)
tr=[tool("net.fabricmc","tiny-remapper","0.15.0"),tool("net.fabricmc","mapping-io","0.8.0")]
tr.extend(tool("org.ow2.asm",a,"9.10.1") for a in ["asm","asm-tree","asm-util","asm-analysis","asm-commons"])
def remap(inp,out,source,dest,*deps):
    subprocess.run(["java","-cp",os.pathsep.join(tr),"net.fabricmc.tinyremapper.Main",str(inp),str(out),
                    "mappings/mappings.tiny",source,dest,*map(str,deps),"--ignoreConflicts"],check=True)
with tempfile.TemporaryDirectory(dir="build") as tmp:
    base=Path(tmp)
    named=base/"named"
    remap(inter,named,"intermediary","named")
    classes=base/"classes"
    subprocess.run(["javac","--release","21","-encoding","UTF-8","-proc:none","-cp",os.pathsep.join([str(named)]+cp),
                    "-d",str(classes),*map(str,sorted(Path("src").rglob("*.java")))],check=True)
    dist=base/"dist"
    remap(classes,dist,"named","intermediary",named)
    version=json.loads(Path("meta/fabric.mod.json").read_bytes())["version"]
    jar=Path(f"build/Helium-Textures-{version}-fabric-1.21.11.jar")
    with zipfile.ZipFile(jar,"w",zipfile.ZIP_DEFLATED) as z:
        for folder in [dist,Path("meta")]:
            for f in sorted(folder.rglob("*")):
                if f.is_file():z.write(f,f.relative_to(folder).as_posix())
    print(jar)

