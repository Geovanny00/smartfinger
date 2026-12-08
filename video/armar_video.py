"""
Arma el video comercial de SmartFinger (16:9, 1920x1080, ~75 s).

    python video/armar_video.py

Usa:
  * video/clips_app/       clips de la app (los graba video/grabar_app.py)
  * video/material/        tomas del equipo: V1-...mp4 a V9-...mp4 y F1-...jpg a F8-...jpg
                           (si falta alguna, pone un marcador "Toma pendiente")
  * video/material/narracion.(mp3|m4a|wav)   opcional: la voz del equipo sobre todo el video
  * video/logo.jpg         logo de SmartFinger

Resultado: video/salida/smartfinger.mp4
Necesita FFmpeg (winget install Gyan.FFmpeg) y, en Windows, la voz «Helena» para
simular la voz de la app cuando todavía no hay tomas con sonido.
"""

import glob
import os
import shutil
import subprocess
import sys
import textwrap

# ------------------------------------------------------------------ Textos editables
EQUIPO = "Nombre 1 · Nombre 2 · Nombre 3"          # ← integrantes
INSTITUCION = "Universidad · Carrera · Materia"      # ← universidad, carrera y materia
LEMA = "Tu voz, en tus manos."

# Narración (también se muestra como subtítulo). Ver video/guion.md.
N1 = "Para muchas personas, pedir agua o avisar que sienten dolor es un reto de todos los días."
N2 = "Presentamos SmartFinger: un guante inteligente que convierte el movimiento de tus dedos en frases."
N3A = "Cada combinación de dedos es una frase, y el teléfono la dice en voz alta."
N3B = "El índice responde Sí o No, según cuánto lo dobles."
N3C = "Y el pulgar activa una alarma de emergencia."
N4 = "Así funciona en la práctica."
N5A = "En una emergencia, un solo gesto alerta a todos."
N5B = "Si la mano baja, los sensores se pausan para evitar errores."
N6A = "Sin Internet ni servidores: el guante crea su propia red Wi-Fi."
N6B = "Y la app muestra en vivo lo que mide cada sensor."
N7 = f"SmartFinger. {LEMA}"

# Qué toma del equipo va en cada lugar (código, descripción para el marcador).
TOMAS = {
    "V1": "Mano con el guante abriéndose y cerrándose",
    "V2": "Doblar el anular (mano y teléfono en la toma)",
    "V4": "Doblar índice y medio (mano y teléfono)",
    "V5": "Índice a media flexión y luego al máximo",
    "V6": "Mantener el pulgar doblado: alarma",
    "V7": "Bajar la mano: sensores bloqueados",
    "V8": "Teléfono conectándose a SmartFinger_Hub",
    "V9": "Persona usando el guante (toma emotiva)",
    "F1": "Foto del guante completo",
    "F2": "Foto del ESP32",
    "F6": "Foto del giroscopio MPU-6050",
}
# Segundos que se saltan al inicio de cada toma del equipo (dejaron 2 s quietos).
INICIO_TOMA = 1.5

# ------------------------------------------------------------------ Guion de tomas
# tipo: completo (toma a pantalla completa), logo, explica (texto + teléfono),
#       demo (toma del equipo + teléfono), cierre.
# app: (clip de video/clips_app, segundo de inicio)
# sonido: [(segundo, "decir", texto) | (segundo, "sirena", duración)]
TOMAS_VIDEO = [
    dict(dur=8.0, tipo="completo", material=["V9", "V1"], sub=N1),
    dict(dur=4.5, tipo="logo", sub=N2),
    dict(dur=5.5, tipo="completo", material=["V1", "F1"], sub=N2, etiqueta="El guante SmartFinger"),
    dict(dur=5.0, tipo="explica", app=("guia_2", 0.3), titulo="4 dedos, 16 frases",
         texto="Cada combinación es un mensaje\nque el teléfono dice en voz alta.", sub=N3A),
    dict(dur=5.0, tipo="explica", app=("guia_3", 0.3), titulo="El índice: Sí o No",
         texto="Un poco doblado: «Sí».\nDoblado del todo: «No».", sub=N3B),
    dict(dur=5.0, tipo="explica", app=("guia_4", 0.3), titulo="El pulgar: emergencia",
         texto="Suena una alarma fuerte y la\npantalla se pone roja.", sub=N3C),
    dict(dur=5.5, tipo="demo", material=["V2"], app=("frases", 7.5), etiqueta="Anular  →  «Tengo sed»",
         sonido=[(1.6, "decir", "Tengo sed, por favor dame agua.")], sub=N4),
    dict(dur=3.5, tipo="demo", material=["V4"], app=("alerta", 7.0), etiqueta="Índice + medio  →  «Siento dolor»",
         sonido=[(1.1, "sirena", 1.0), (1.2, "decir", "Siento dolor y molestia física.")], sub=N4),
    dict(dur=4.5, tipo="demo", material=["V5"], app=("si_no", 6.5), etiqueta="Índice a medias  →  «Sí»",
         sonido=[(1.6, "decir", "Sí, estoy de acuerdo.")], sub=N4),
    dict(dur=3.5, tipo="demo", material=["V5"], desfase=4.5, app=("si_no", 14.5), etiqueta="Índice completo  →  «No»",
         sonido=[(1.6, "decir", "No, no estoy de acuerdo.")], sub=N4),
    dict(dur=6.5, tipo="demo", material=["V6"], app=("emergencia", 3.5), etiqueta="Pulgar  →  alarma de emergencia",
         sonido=[(1.5, "sirena", 5.0), (1.7, "decir", "¡Alerta de emergencia! Necesito ayuda urgente.")], sub=N5A),
    dict(dur=3.5, tipo="demo", material=["V7"], app=("bloqueo", 2.5), etiqueta="Mano abajo  →  sensores en pausa", sub=N5B),
    dict(dur=5.0, tipo="demo", material=["V8", "F2"], app=("conexion", 0.0), etiqueta="Red Wi-Fi propia: SmartFinger_Hub", sub=N6A),
    dict(dur=5.0, tipo="demo", material=["F6", "F2"], app=("graficas", 4.0), etiqueta="Sensores en vivo", sub=N6B),
    dict(dur=5.0, tipo="cierre", sub=N7),
]

# ------------------------------------------------------------------ Rutas y herramientas
AQUI = os.path.dirname(os.path.abspath(__file__))
CLIPS = os.path.join(AQUI, "clips_app")
MATERIAL = os.path.join(AQUI, "material")
SALIDA = os.path.join(AQUI, "salida")
TMP = os.path.join(SALIDA, "tmp")
LOGO = os.path.join(AQUI, "logo.jpg")

W, H, FPS = 1920, 1080, 30
AZUL = "0x091A3A"
CELESTE = "0x38B6FF"
# Teléfono a la derecha y recuadro de la toma a la izquierda.
TEL_W, TEL_H, TEL_X, TEL_Y = 386, 862, 1420, 62
CAJA_W, CAJA_H, CAJA_X, CAJA_Y = 1120, 630, 120, 170


def buscar_ffmpeg():
    exe = shutil.which("ffmpeg")
    if exe:
        return exe
    patron = os.path.join(os.environ.get("LOCALAPPDATA", ""), "Microsoft", "WinGet", "Packages",
                          "Gyan.FFmpeg*", "*", "bin", "ffmpeg.exe")
    encontrados = glob.glob(patron)
    if not encontrados:
        sys.exit("No encontré FFmpeg. Instálalo con:  winget install Gyan.FFmpeg")
    return encontrados[0]


FFMPEG = buscar_ffmpeg()


def ff(*args):
    """Ejecuta FFmpeg dentro de TMP (así los textos y fuentes se nombran sin rutas)."""
    r = subprocess.run([FFMPEG, "-y", "-loglevel", "error", *args], cwd=TMP)
    if r.returncode != 0:
        sys.exit("FFmpeg falló con: " + " ".join(args)[:400])


def buscar_material(codigos):
    for codigo in codigos:
        for ruta in sorted(glob.glob(os.path.join(MATERIAL, codigo + "*"))):
            ext = os.path.splitext(ruta)[1].lower()
            if ext in (".mp4", ".mov", ".m4v", ".mkv", ".3gp"):
                return codigo, ruta, "video"
            if ext in (".jpg", ".jpeg", ".png", ".webp"):
                return codigo, ruta, "foto"
    return codigos[0], None, None


_n_txt = 0


def texto(contenido):
    """Guarda un texto en un archivo para drawtext (evita problemas con tildes y comillas)."""
    global _n_txt
    _n_txt += 1
    nombre = f"t{_n_txt}.txt"
    # Saltos de línea Unix: con los de Windows, drawtext deja una línea vacía de más.
    with open(os.path.join(TMP, nombre), "w", encoding="utf-8", newline="\n") as f:
        f.write(contenido)
    return nombre


def dt(contenido, x, y, size, color="white", fuente="bold.ttf", caja=None, alinear="C"):
    opciones = [f"fontfile={fuente}", f"textfile={texto(contenido)}", f"x={x}", f"y={y}",
                f"fontsize={size}", f"fontcolor={color}", f"text_align={alinear}", "line_spacing=10"]
    if caja:
        opciones += ["box=1", f"boxcolor={caja}", "boxborderw=18|26"]
    return "drawtext=" + ":".join(opciones)


def subtitulo(frase):
    lineas = "\n".join(textwrap.wrap(frase, 58))
    return dt(lineas, "(w-text_w)/2", "h-text_h-48", 40, "white", "semibold.ttf", "black@0.55")


# ------------------------------------------------------------------ Recursos fijos
def preparar_recursos():
    os.makedirs(TMP, exist_ok=True)
    fuentes = os.path.join(os.environ.get("WINDIR", "C:/Windows"), "Fonts")
    shutil.copy(os.path.join(fuentes, "segoeuib.ttf"), os.path.join(TMP, "bold.ttf"))
    shutil.copy(os.path.join(fuentes, "seguisb.ttf"), os.path.join(TMP, "semibold.ttf"))
    shutil.copy(os.path.join(fuentes, "segoeui.ttf"), os.path.join(TMP, "regular.ttf"))
    shutil.copy(LOGO, os.path.join(TMP, "logo.jpg"))

    # Fondo: degradado radial azul desde arriba al centro.
    ff("-f", "lavfi", "-i", f"color=c={AZUL}:s={W}x{H}", "-frames:v", "1", "-vf",
       "format=rgb24,geq="
       "r='9+10*max(0,1-hypot(X-960,Y+200)/1300)':"
       "g='26+24*max(0,1-hypot(X-960,Y+200)/1300)':"
       "b='58+46*max(0,1-hypot(X-960,Y+200)/1300)'",
       "fondo.png")
    # Fondo liso del mismo azul que el logo, para que el logo no se vea como un cuadro.
    ff("-f", "lavfi", "-i", "color=c=0x09193A:s=1920x1080", "-frames:v", "1", "fondo_logo.png")
    # Máscara de esquinas redondeadas para la pantalla del teléfono y su marco.
    r = 34
    ff("-f", "lavfi", "-i", f"color=c=black:s={TEL_W}x{TEL_H}", "-frames:v", "1", "-vf",
       f"format=gray,geq=lum='255*lte(hypot(max(0,max({r}-X,X-(W-1-{r}))),max(0,max({r}-Y,Y-(H-1-{r})))),{r})'",
       "mascara.png")
    mw, mh, mr = TEL_W + 20, TEL_H + 20, r + 10
    ff("-f", "lavfi", "-i", f"color=c=0x1E3A6E:s={mw}x{mh}", "-frames:v", "1", "-vf",
       f"format=rgba,geq=r='30':g='58':b='110':a='255*lte(hypot(max(0,max({mr}-X,X-(W-1-{mr}))),"
       f"max(0,max({mr}-Y,Y-(H-1-{mr})))),{mr})'",
       "marco.png")


# ------------------------------------------------------------------ Audio
_voces = {}


def generar_voces(frases):
    """Voz de la app simulada con la voz «Helena» de Windows (es-ES)."""
    pendientes = [f for f in frases if f not in _voces]
    if not pendientes:
        return
    lineas = ["Add-Type -AssemblyName System.Speech",
              "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer",
              "try { $s.SelectVoice('Microsoft Helena Desktop') } catch {}"]
    for i, frase in enumerate(pendientes):
        nombre = f"voz{len(_voces) + i}.wav"
        _voces[frase] = nombre
        lineas += [f"$s.SetOutputToWaveFile('{os.path.join(TMP, nombre)}')",
                   "$s.Speak('" + frase.replace("'", "''") + "')"]
    lineas.append("$s.SetOutputToNull()")
    script = os.path.join(TMP, "voces.ps1")
    with open(script, "w", encoding="utf-8-sig") as f:
        f.write("\n".join(lineas))
    subprocess.run(["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", script], check=True)


def sirena(nombre, dur):
    """Sirena como la de la app: 960/720 Hz cada 0,25 s, pulsos de 1 s cada 1,05 s."""
    ff("-f", "lavfi", "-i",
       f"aevalsrc='0.22*lt(mod(t,1.05),1.0)*(2*(t*if(lt(mod(t,0.5),0.25),960,720)"
       f"-floor(0.5+t*if(lt(mod(t,0.5),0.25),960,720))))':s=48000:d={dur}",
       "-ac", "2", nombre)


# ------------------------------------------------------------------ Tomas
def entrada_app(clip, inicio, dur):
    ruta = os.path.join(CLIPS, clip + ".mp4")
    if not os.path.exists(ruta):
        sys.exit(f"Falta {ruta}. Graba los clips con: python video/grabar_app.py")
    return ["-ss", str(inicio), "-i", ruta]


def cadena_telefono(idx):
    """Filtro: clip de la app → tamaño de teléfono, esquinas redondeadas."""
    return (f"[{idx}:v]fps={FPS},scale={TEL_W}:{TEL_H},format=rgba,"
            f"tpad=stop_mode=clone:stop_duration=30[telv];"
            f"[telv][mask]alphamerge[tel]")


def marcador(codigo, ancho, alto):
    """Recuadro "Toma pendiente" para una toma que el equipo aún no envió."""
    desc = TOMAS.get(codigo, "")
    return (f"color=c=0x0E2450:s={ancho}x{alto},"
            f"drawbox=x=0:y=0:w={ancho}:h={alto}:color={CELESTE}@0.7:t=4,"
            + dt(f"TOMA PENDIENTE · {codigo}", "(w-text_w)/2", "h/2-60", 54, CELESTE) + ","
            + dt(desc, "(w-text_w)/2", "h/2+20", 34, "white@0.85", "regular.ttf")
            + f",fps={FPS},format=rgba")


def cadena_material(codigos, idx_libre, ancho, alto, dur, desfase=0.0):
    """Devuelve (entradas, filtro que produce [mat], tiene_audio)."""
    codigo, ruta, tipo = buscar_material(codigos)
    if tipo == "video":
        entradas = ["-ss", str(INICIO_TOMA + desfase), "-t", str(dur), "-i", ruta]
        filtro = (f"[{idx_libre}:v]fps={FPS},scale={ancho}:{alto}:force_original_aspect_ratio=increase,"
                  f"crop={ancho}:{alto},format=rgba,tpad=stop_mode=clone:stop_duration=30[mat]")
        return entradas, filtro, True
    if tipo == "foto":
        entradas = ["-loop", "1", "-t", str(dur), "-i", ruta]
        # Zoom lento (efecto Ken Burns).
        cuadros = int(dur * FPS)
        filtro = (f"[{idx_libre}:v]scale={ancho * 2}:{alto * 2}:force_original_aspect_ratio=increase,"
                  f"crop={ancho * 2}:{alto * 2},"
                  f"zoompan=z='1+0.08*on/{cuadros}':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':"
                  f"d=1:s={ancho}x{alto}:fps={FPS},format=rgba[mat]")
        return entradas, filtro, False
    return [], marcador(codigo, ancho, alto) + "[mat]", False


def audio_toma(t, dur, audio_material_idx):
    """Mezcla la voz de la app, la sirena y el sonido de la toma del equipo."""
    entradas, filtros, etiquetas = [], [], []
    base = t["_entradas"].count("-i")   # índice de la primera entrada de audio
    n = 0
    if audio_material_idx is not None:
        etiquetas.append(f"[{audio_material_idx}:a]")
    else:
        for seg, clase, valor in t.get("sonido", []):
            if clase == "decir":
                archivo = _voces[valor]
                vol = 1.0
            else:
                archivo = f"sirena_{valor}.wav"
                if not os.path.exists(os.path.join(TMP, archivo)):
                    sirena(archivo, valor)
                vol = 0.55
            entradas += ["-i", archivo]
            ms = int(seg * 1000)
            filtros.append(f"[{base + n}:a]aformat=sample_rates=48000:channel_layouts=stereo,"
                           f"volume={vol},adelay={ms}|{ms}[s{n}]")
            etiquetas.append(f"[s{n}]")
            n += 1
    silencio = f"anullsrc=r=48000:cl=stereo,atrim=0:{dur}[sil]"
    if etiquetas:
        mezcla = (f"{silencio};" + (";".join(filtros) + ";" if filtros else "") +
                  "[sil]" + "".join(etiquetas) +
                  f"amix=inputs={len(etiquetas) + 1}:duration=first:normalize=0[aud]")
    else:
        mezcla = f"{silencio};[sil]anull[aud]"
    return entradas, mezcla


def render_toma(i, t):
    dur = t["dur"]
    fondo = "fondo_logo.png" if t["tipo"] in ("logo", "cierre") else "fondo.png"
    entradas = ["-loop", "1", "-t", str(dur), "-i", fondo,
                "-loop", "1", "-t", str(dur), "-i", "mascara.png",
                "-loop", "1", "-t", str(dur), "-i", "marco.png"]
    filtros = [f"[0:v]fps={FPS},format=rgba[bg]", f"[1:v]fps={FPS},format=gray[mask]", f"[2:v]fps={FPS}[marco]"]
    audio_idx = None
    tipo = t["tipo"]
    lienzo = "[bg]"

    if tipo == "completo":
        mat_in, mat_f, tiene_audio = cadena_material(t["material"], 3, W, H, dur)
        entradas += mat_in
        filtros.append(mat_f)
        if tiene_audio:
            audio_idx = 3
        filtros.append("[bg][mat]overlay=0:0[v0]")
        lienzo = "[v0]"
        if t.get("etiqueta"):
            filtros.append(f"{lienzo}" + dt(t["etiqueta"], 80, 70, 40, CELESTE, caja="black@0.5") + "[v1]")
            lienzo = "[v1]"

    elif tipo == "logo":
        entradas += ["-loop", "1", "-t", str(dur), "-i", "logo.jpg"]
        # El logo aparece y sube suavemente.
        filtros.append(f"[3:v]fps={FPS},scale=760:-2,format=rgba,fade=in:st=0:d=0.9:alpha=1[lg]")
        filtros.append("[bg][lg]overlay=x=(W-w)/2:y='(H-h)/2-50+40*(1-min(t/1.2\,1))'[v0]")
        lienzo = "[v0]"

    elif tipo == "explica":
        clip, inicio = t["app"]
        entradas += entrada_app(clip, inicio, dur)
        filtros.append(cadena_telefono(3))
        filtros.append(f"[bg][marco]overlay={TEL_X - 10}:{TEL_Y - 10}[v0]")
        filtros.append(f"[v0][tel]overlay={TEL_X}:{TEL_Y}[v1]")
        filtros.append("[v1]" + dt(t["titulo"], 140, 330, 76, CELESTE, alinear="L") + ","
                       + dt(t["texto"], 140, 450, 44, "white@0.9", "regular.ttf", alinear="L") + "[v2]")
        lienzo = "[v2]"

    elif tipo == "demo":
        clip, inicio = t["app"]
        entradas += entrada_app(clip, inicio, dur)
        mat_in, mat_f, tiene_audio = cadena_material(t["material"], 4, CAJA_W, CAJA_H, dur, t.get("desfase", 0.0))
        entradas += mat_in
        filtros.append(cadena_telefono(3))
        filtros.append(mat_f)
        if tiene_audio:
            audio_idx = 4
        filtros.append(f"[bg][mat]overlay={CAJA_X}:{CAJA_Y}[v0]")
        filtros.append(f"[v0]drawbox=x={CAJA_X - 3}:y={CAJA_Y - 3}:w={CAJA_W + 6}:h={CAJA_H + 6}:"
                       f"color={CELESTE}@0.35:t=3[v1]")
        filtros.append(f"[v1][marco]overlay={TEL_X - 10}:{TEL_Y - 10}[v2]")
        filtros.append(f"[v2][tel]overlay={TEL_X}:{TEL_Y}[v3]")
        filtros.append("[v3]" + dt(t["etiqueta"], CAJA_X, 82, 42, CELESTE, caja="0x0E2450@0.9", alinear="L") + "[v4]")
        lienzo = "[v4]"

    elif tipo == "cierre":
        entradas += ["-loop", "1", "-t", str(dur), "-i", "logo.jpg"]
        filtros.append(f"[3:v]fps={FPS},scale=560:-2,format=rgba,fade=in:st=0:d=0.6:alpha=1[lg]")
        filtros.append("[bg][lg]overlay=(W-w)/2:40[v0]")
        filtros.append("[v0]" + dt(LEMA, "(w-text_w)/2", 640, 64, "white") + ","
                       + dt(EQUIPO, "(w-text_w)/2", 760, 36, "white@0.85", "regular.ttf") + ","
                       + dt(INSTITUCION, "(w-text_w)/2", 815, 32, CELESTE, "regular.ttf") + "[v1]")
        lienzo = "[v1]"

    if tipo not in ("explica", "demo"):
        filtros.append("[mask]nullsink;[marco]nullsink")   # sin teléfono en esta toma

    # Subtítulo (narración) y transiciones suaves al cambiar de escena.
    final = lienzo
    if t.get("sub") and tipo != "cierre":
        filtros.append(f"{lienzo}{subtitulo(t['sub'])}[vs]")
        final = "[vs]"
    fundidos = []
    if t.get("_fundido_entrada"):
        fundidos.append("fade=in:st=0:d=0.4")
    if t.get("_fundido_salida"):
        fundidos.append(f"fade=out:st={dur - 0.8}:d=0.8")
    filtros.append(f"{final}" + ",".join(fundidos + ["format=yuv420p"]) + f",trim=0:{dur}[vout]")

    t["_entradas"] = entradas
    a_in, a_f = audio_toma(t, dur, audio_idx)
    entradas += a_in
    filtros.append(a_f)

    salida = f"toma{i:02d}.mp4"
    ff(*entradas, "-filter_complex", ";".join(filtros), "-map", "[vout]", "-map", "[aud]",
       "-t", str(dur), "-r", str(FPS), "-c:v", "libx264", "-preset", "veryfast", "-crf", "20",
       "-c:a", "aac", "-b:a", "160k", "-ar", "48000", salida)
    return salida


def main():
    if os.path.exists(TMP):
        shutil.rmtree(TMP)
    preparar_recursos()

    frases = [v for t in TOMAS_VIDEO for (_, c, v) in t.get("sonido", []) if c == "decir"]
    generar_voces(frases)

    # Fundido al empezar cada escena nueva y al final del video.
    previo = None
    for t in TOMAS_VIDEO:
        t["_fundido_entrada"] = t["tipo"] != previo and t["tipo"] in ("logo", "explica", "cierre")
        previo = t["tipo"]
    TOMAS_VIDEO[0]["_fundido_entrada"] = True
    TOMAS_VIDEO[-1]["_fundido_salida"] = True

    archivos = []
    pendientes = set()
    for i, t in enumerate(TOMAS_VIDEO):
        print(f"  toma {i + 1}/{len(TOMAS_VIDEO)} ({t['tipo']})")
        archivos.append(render_toma(i, t))
        if "material" in t and buscar_material(t["material"])[1] is None:
            pendientes.add(t["material"][0])

    with open(os.path.join(TMP, "lista.txt"), "w", encoding="utf-8") as f:
        f.writelines(f"file '{a}'\n" for a in archivos)
    unido = os.path.join(TMP, "unido.mp4")
    ff("-f", "concat", "-safe", "0", "-i", "lista.txt", "-c", "copy", unido)

    final = os.path.join(SALIDA, "smartfinger.mp4")
    narracion = sorted(glob.glob(os.path.join(MATERIAL, "narracion.*")))
    if narracion:
        print("  añadiendo la narración del equipo")
        ff("-i", unido, "-i", narracion[0], "-filter_complex",
           "[0:a]volume=0.6[a0];[1:a]aformat=sample_rates=48000:channel_layouts=stereo[a1];"
           "[a0][a1]amix=inputs=2:duration=first:normalize=0[a]",
           "-map", "0:v", "-map", "[a]", "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", final)
    else:
        shutil.copy(unido, final)

    print("\nListo:", final)
    if pendientes:
        print("Tomas pendientes (se ven como marcadores):", ", ".join(sorted(pendientes)))


if __name__ == "__main__":
    main()
