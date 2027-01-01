#!/usr/bin/env python3
"""Puts the Windows app folder together on any system, in the shape jpackage gives it.
Usage: winapp.py <jpackageapplauncherw.exe> <jre folder> <input folder with the jars> <icon.ico> <name> <version> <out folder>
Needs lief, and windres and gcc of mingw-w64 for the icon and the details of the program file."""
import glob, lief, os, shutil, subprocess, sys, tempfile
launcher, jre, jars, icon, name, version, out = sys.argv[1:]
top = os.path.join(out, name); shutil.rmtree(top, ignore_errors=True); app = os.path.join(top, "app"); shutil.copytree(jars, app); shutil.copytree(jre, os.path.join(top, "runtime"))
shutil.copy(icon, os.path.join(top, name + ".ico"))
# the program file: the launcher of the JDK, with the icon and the name of the app
pe = lief.PE.parse(launcher); t = tempfile.mkdtemp(); v = ",".join((version.split(".") + ["0"] * 4)[:4])
manifest = next(c for c in pe.resources.childs if c.id == 24).childs[0].childs[0].content; open(t + "/m.xml", "wb").write(bytes(manifest)); shutil.copy(icon, t + "/i.ico")
open(t + "/a.rc", "w").write(f'''1 ICON "i.ico"
1 24 "m.xml"
1 VERSIONINFO
FILEVERSION {v}
PRODUCTVERSION {v}
BEGIN
 BLOCK "StringFileInfo" BEGIN BLOCK "040904B0" BEGIN
  VALUE "CompanyName", "{name}"
  VALUE "FileDescription", "{name}"
  VALUE "FileVersion", "{version}"
  VALUE "InternalName", "{name}"
  VALUE "LegalCopyright", "GPL-3.0"
  VALUE "OriginalFilename", "{name}.exe"
  VALUE "ProductName", "{name}"
  VALUE "ProductVersion", "{version}"
 END END
 BLOCK "VarFileInfo" BEGIN VALUE "Translation", 0x409, 1200 END
END
''')
open(t + "/a.c", "w").write("int main(){return 0;}"); run = lambda *a: subprocess.run(a, cwd=t, check=True)
run("x86_64-w64-mingw32-windres", "a.rc", "a.o"); run("x86_64-w64-mingw32-gcc", "a.c", "a.o", "-o", "a.exe")
pe.set_resources(lief.PE.parse(t + "/a.exe").resources)
c = lief.PE.Builder.config_t(); c.resources = True; pe.write(os.path.join(top, name + ".exe"), c); shutil.rmtree(t)
main = "imperial.jar"; rest = sorted(os.path.basename(f) for f in glob.glob(app + "/*.jar") if not f.endswith(main))
options = ["-Djpackage.app-version=" + version, "-Dbbmplay.parts=$APPDIR\\parts", "-Dbbmplay.version=" + version, "-Xms96m", "-Xmx900m", "-XX:+UseG1GC", "-XX:G1PeriodicGCInterval=15000", "-XX:ErrorFile=$APPDIR\\..\\crash-%p.txt", "--enable-native-access=ALL-UNNAMED"]
open(os.path.join(app, name + ".cfg"), "w", newline="\r\n").write("[Application]\n" + "".join(f"app.classpath=$APPDIR\\{j}\n" for j in [main] + rest) + "app.mainclass=app.bbmplay.MainKt\n\n[JavaOptions]\n" + "".join(f"java-options={o}\n" for o in options))
open(os.path.join(app, ".jpackage.xml"), "w").write(f'<?xml version="1.0" ?>\n<jpackage-state version="{version}" platform="windows"><app-version>{version}</app-version><main-launcher>{name}</main-launcher><main-class>app.bbmplay.MainKt</main-class></jpackage-state>\n')
