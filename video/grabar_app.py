"""
Graba los clips de la pantalla de la app para el video comercial.

Necesita:
  * El emulador de Android Studio encendido (o un teléfono con depuración USB).
  * El simulador del guante:  python tools/simulador_guante.py
  * La app instalada (Run ▶ en Android Studio).

Uso:  python video/grabar_app.py
Deja los clips en video/clips_app/. Con --solo-panel no graba la bienvenida.
"""

import os
import re
import subprocess
import sys
import time
import urllib.request

AQUI = os.path.dirname(os.path.abspath(__file__))
SALIDA = os.path.join(AQUI, "clips_app")
ADB = os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk", "platform-tools", "adb.exe")
if not os.path.exists(ADB):
    ADB = "adb"
PAQUETE = "com.example.smartfinger"
SIM = "http://localhost:8080/control?"
SOLO_PANEL = "--solo-panel" in sys.argv
ARGS = [a for a in sys.argv[1:] if not a.startswith("--")]
IP_SIMULADOR = ARGS[0] if ARGS else "10.0.2.2:8080"
# Pausa para que la app vuelva al reposo entre escenas (el emulador es lento).
PAUSA = 7

os.makedirs(SALIDA, exist_ok=True)


def adb(*args):
    return subprocess.run([ADB, *args], capture_output=True)


def sim(q):
    urllib.request.urlopen(SIM + q).read()


def tocar_texto(texto):
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("shell", "cat", "/sdcard/ui.xml").stdout.decode("utf-8", "ignore")
    m = re.search(r'text="' + re.escape(texto) + r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m:
        print("  (no encontré el botón:", texto + ")")
        return
    x1, y1, x2, y2 = map(int, m.groups())
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


def grabar(nombre, duracion, pasos=()):
    """Graba `duracion` s mientras ejecuta `pasos` = [(segundo, función), ...]."""
    remoto = f"/sdcard/{nombre}.mp4"
    proc = subprocess.Popen([ADB, "shell", "screenrecord", "--size", "720x1608",
                             "--bit-rate", "8000000", "--time-limit", str(duracion), remoto])
    inicio = time.time()
    for t, accion in pasos:
        espera = t - (time.time() - inicio)
        if espera > 0:
            time.sleep(espera)
        accion()
    proc.wait()
    time.sleep(1)
    adb("pull", remoto, os.path.join(SALIDA, nombre + ".mp4"))
    adb("shell", "rm", remoto)
    print("  grabado", nombre)


def configurar_app(onboarding_hecho):
    adb("shell", "am", "force-stop", PAQUETE)
    prefs = ('<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map>'
             f'<string name="glove_ip">{IP_SIMULADOR}</string>'
             f'<boolean name="onboarding_done" value="{str(onboarding_hecho).lower()}" /></map>')
    local = os.path.join(SALIDA, "prefs.xml")
    with open(local, "w", encoding="utf-8") as f:
        f.write(prefs)
    adb("push", local, "/data/local/tmp/prefs.xml")
    adb("shell", f"run-as {PAQUETE} sh -c 'mkdir -p shared_prefs && "
                 "cp /data/local/tmp/prefs.xml shared_prefs/smartfinger_settings.xml'")
    os.remove(local)
    adb("shell", "am", "start", "-n", f"{PAQUETE}/.MainActivity")
    time.sleep(9)


# ------------------------------------------------------------ Bienvenida y guía
if not SOLO_PANEL:
    print("Bienvenida y guía…")
    sim("reset=1")
    sim("desconectado=0")
    adb("shell", "pm", "clear", PAQUETE)
    configurar_app(onboarding_hecho=False)
    grabar("bienvenida", 6)
    tocar_texto("Comenzar")
    time.sleep(1.5)
    for i, seg in enumerate([5, 9, 9, 6], start=1):
        grabar(f"guia_{i}", seg)
        tocar_texto("Siguiente →")
        time.sleep(1.2)

# ------------------------------------------------------------ Panel principal
print("Panel principal…")
configurar_app(onboarding_hecho=True)

sim("desconectado=1")
time.sleep(4)
grabar("conexion", 9, [(2, lambda: sim("desconectado=0"))])

sim("reset=1")
time.sleep(PAUSA)
grabar("frases", 20, [(1, lambda: sim("combo=0010")), (10, lambda: sim("combo=0100"))])

sim("reset=1")
time.sleep(PAUSA)
grabar("alerta", 10, [(1, lambda: sim("combo=1100"))])

sim("reset=1")
time.sleep(PAUSA)
grabar("si_no", 18, [(1, lambda: sim("indice=45")), (9, lambda: sim("indice=90"))])

sim("reset=1")
time.sleep(PAUSA)
grabar("emergencia", 13, [(1, lambda: sim("pulgar=1")), (10, lambda: sim("pulgar=0"))])

sim("reset=1")
time.sleep(PAUSA)
grabar("bloqueo", 9, [(1, lambda: sim("angulo=65"))])

sim("angulo=0")
time.sleep(PAUSA)
grabar("brusco", 8, [(1, lambda: sim("brusco=1"))])

# Gráficas: bajar hasta el panel de sensores y mover los dedos.
sim("reset=1")
time.sleep(4)
adb("shell", "input", "swipe", "672", "2500", "672", "700", "500")
time.sleep(2)
grabar("graficas", 10, [
    (0.5, lambda: sim("indice=30")), (1.5, lambda: sim("indice=60")), (2.5, lambda: sim("indice=90")),
    (3.5, lambda: sim("medio=1")), (4.5, lambda: sim("anular=1")), (5.5, lambda: sim("indice=40")),
    (6.5, lambda: sim("angulo=25")), (7.5, lambda: sim("reset=1")),
])
adb("shell", "input", "swipe", "672", "700", "672", "2600", "300")
sim("reset=1")
print("Listo:", SALIDA)
