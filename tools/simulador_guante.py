"""
Simulador del guante SmartFinger (sin hardware).

Imita al ESP32: responde /datos y /calibrar igual que el firmware, y además
ofrece un panel de control para "mover" los dedos desde el navegador.

Uso (solo necesita Python 3, sin instalar nada):

    python tools/simulador_guante.py

Luego:
  * Panel de control:  http://localhost:8080/panel   (o desde otro teléfono con la IP de la PC)
  * Página web del ESP32 simulada:  http://localhost:8080/
  * En la app: ⚙ (indicador de conexión) → IP del guante = <IP de la PC>:8080
    El teléfono debe estar en la MISMA red Wi-Fi que la PC.
"""

import json
import os
import re
import socket
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

PUERTO = int(sys.argv[1]) if len(sys.argv) > 1 else 8080
SKETCH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "firmware", "smartfinger", "smartfinger.ino")

# Mismos umbrales que el firmware.
UMBRAL_FLEX_MEDIO, UMBRAL_FLEX_ALTO, HISTERESIS_FLEX = 25, 65, 4
UMBRAL_BLOQUEO, UMBRAL_DESBLOQUEO = 50.0, 38.0
DURACION_ALERTA_S = 3.5

lock = threading.Lock()
estado = {
    "pulgar": False, "medio": False, "anular": False, "menique": False,
    "indice": 0,          # 0–100 %
    "angulo": 0.0,        # 0–90°
    "mpuOk": True,
    "desconectado": False,
}
interno = {"flexModo": 0, "manoAbajo": False, "alertaHasta": 0.0}


def calcular_flex_modo(pct):
    """Histéresis idéntica a calcularFlexModo() del firmware."""
    modo = interno["flexModo"]
    if modo == 0:
        if pct > UMBRAL_FLEX_ALTO + HISTERESIS_FLEX:
            modo = 2
        elif pct >= UMBRAL_FLEX_MEDIO + HISTERESIS_FLEX:
            modo = 1
    elif modo == 1:
        if pct > UMBRAL_FLEX_ALTO + HISTERESIS_FLEX:
            modo = 2
        elif pct < UMBRAL_FLEX_MEDIO - HISTERESIS_FLEX:
            modo = 0
    else:
        if pct < UMBRAL_FLEX_MEDIO - HISTERESIS_FLEX:
            modo = 0
        elif pct < UMBRAL_FLEX_ALTO - HISTERESIS_FLEX:
            modo = 1
    interno["flexModo"] = modo
    return modo


def lectura():
    """Construye el JSON de /datos como handleDatos() del ESP32."""
    with lock:
        e = dict(estado)
        mpu = e["mpuOk"]
        angulo = e["angulo"] if mpu else 0.0
        # Bloqueo por mano abajo con la misma histéresis de ángulo.
        if not mpu:
            interno["manoAbajo"] = False
        elif not interno["manoAbajo"] and angulo > UMBRAL_BLOQUEO:
            interno["manoAbajo"] = True
        elif interno["manoAbajo"] and angulo < UMBRAL_DESBLOQUEO:
            interno["manoAbajo"] = False
        abajo = interno["manoAbajo"]
        alerta = mpu and time.time() < interno["alertaHasta"]

        if abajo:
            interno["flexModo"] = 0
            dedos = dict(pulgar=0, indice=0, flexModo=0, medio=0, anular=0, menique=0)
        else:
            dedos = dict(
                pulgar=100 if e["pulgar"] else 0,
                indice=e["indice"],
                flexModo=calcular_flex_modo(e["indice"]),
                medio=100 if e["medio"] else 0,
                anular=100 if e["anular"] else 0,
                menique=100 if e["menique"] else 0,
            )
    return {
        **dedos,
        "accelX": 0, "accelY": 0, "accelZ": 16384, "gyroX": 0, "gyroY": 0, "gyroZ": 0,
        "angulo": round(angulo, 1), "manoAbajo": abajo, "alertaDano": alerta, "mpuOk": mpu,
        "flexCrudo": 2080 + e["indice"] * 9,
    }


def pagina_esp32():
    """Extrae la página web del sketch para servirla igual que el ESP32."""
    try:
        with open(SKETCH, encoding="utf-8") as f:
            m = re.search(r'R"=====\((.*?)\)====="', f.read(), re.S)
        if m:
            return m.group(1).encode("utf-8")
    except OSError:
        pass
    return "<p>No se encontró firmware/smartfinger/smartfinger.ino</p>".encode("utf-8")


PANEL = """<!DOCTYPE html>
<html lang="es"><head><meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Simulador SmartFinger</title>
<style>
 *{box-sizing:border-box;margin:0;padding:0}
 body{font-family:Segoe UI,Roboto,Arial,sans-serif;background:#091a3a;color:#e6edf3;padding:16px;display:flex;justify-content:center}
 .w{max-width:560px;width:100%;display:flex;flex-direction:column;gap:14px}
 h1{font-size:20px;letter-spacing:1px}h1 span{color:#38b6ff}
 .sub{color:#94a3b8;font-size:13px}
 .card{background:rgba(13,18,28,.9);border:1px solid rgba(56,182,255,.25);border-radius:16px;padding:16px}
 .t{font-size:12px;font-weight:700;letter-spacing:1.4px;color:#94a3b8;text-transform:uppercase;margin-bottom:10px}
 .grid{display:grid;grid-template-columns:repeat(4,1fr);gap:8px}
 button{font:inherit;cursor:pointer;border-radius:12px;border:1.5px solid #334155;background:#111827;color:#e2e8f0;padding:14px 6px;font-weight:700;font-size:14px}
 button.on{background:var(--c);border-color:var(--c);color:#06121f}
 .row{display:flex;align-items:center;gap:12px}
 input[type=range]{flex:1;accent-color:#38b6ff;height:32px}
 .val{min-width:120px;text-align:right;font-weight:700;color:#38b6ff}
 .opts{display:grid;grid-template-columns:1fr 1fr;gap:8px}
 .presets{display:flex;flex-wrap:wrap;gap:6px}
 .presets button{padding:8px 10px;font-size:12px;font-weight:600}
 pre{font-size:11px;color:#94a3b8;white-space:pre-wrap}
</style></head><body><div class="w">
 <div><h1>SMART<span>FINGER</span> · Simulador</h1>
 <div class="sub">Toca los dedos para doblarlos. La app y la página web leen estos valores como si fuera el guante.</div></div>

 <div class="card"><div class="t">Dedos con sensor de inclinación</div>
  <div class="grid">
   <button id="pulgar" style="--c:#f87171">Pulgar</button>
   <button id="medio" style="--c:#4ade80">Medio</button>
   <button id="anular" style="--c:#facc15">Anular</button>
   <button id="menique" style="--c:#c084fc">Meñique</button>
  </div></div>

 <div class="card"><div class="t">Índice (flex)</div>
  <div class="row"><input id="indice" type="range" min="0" max="100" value="0"><span id="vIndice" class="val"></span></div>
  <div class="presets" style="margin-top:8px">
   <button data-flex="0">Estirado</button><button data-flex="45">Un poco (Sí)</button><button data-flex="90">Del todo (No)</button>
  </div></div>

 <div class="card"><div class="t">Postura de la mano</div>
  <div class="row"><input id="angulo" type="range" min="0" max="90" value="0"><span id="vAngulo" class="val"></span></div>
  <div class="opts" style="margin-top:10px">
   <button id="brusco" style="--c:#f59e0b">⚠️ Movimiento brusco</button>
   <button id="sinMpu" style="--c:#64748b">Sin sensor de postura</button>
  </div></div>

 <div class="card"><div class="t">Frases rápidas</div><div class="presets" id="frases"></div></div>

 <div class="card"><div class="t">Conexión</div>
  <div class="opts"><button id="desconectado" style="--c:#ef4444">📡 Desconectar guante</button>
  <button id="reset">↺ Mano en reposo</button></div></div>

 <div class="card"><div class="t">Lo que recibe la app (/datos)</div><pre id="json"></pre></div>
</div>
<script>
const FRASES = [
 ["0100","Necesito alimentarme"],["0010","Tengo sed"],["0001","Ir al baño"],["1100","Dolor (alerta)"],
 ["1010","Dificultad para respirar"],["1001","Mareo"],["0110","Cambiar de postura"],["0011","Tengo frío"],
 ["0101","Tengo calor"],["1110","Descansar"],["0111","Bajar las luces"],["1101","Llamar a familiar"],
 ["1111","Hola, ¿cómo estás?"],["11111","Los 5 dedos"],["10000","🚨 Emergencia"]];
const send = q => fetch('/control?' + q).then(cargar);
function cargar(){ fetch('/estado').then(r=>r.json()).then(s=>{
  for (const k of ['pulgar','medio','anular','menique','desconectado']) document.getElementById(k).classList.toggle('on', s[k]);
  document.getElementById('sinMpu').classList.toggle('on', !s.mpuOk);
  document.getElementById('brusco').classList.toggle('on', s.brusco);
  document.getElementById('indice').value = s.indice; document.getElementById('angulo').value = s.angulo;
  const modo = s.datos.flexModo === 2 ? 'Del todo' : s.datos.flexModo === 1 ? 'Un poco' : 'Estirado';
  document.getElementById('vIndice').textContent = s.indice + ' % · ' + modo;
  document.getElementById('vAngulo').textContent = Math.round(s.angulo) + '°' + (s.datos.manoAbajo ? ' · 🔒 abajo' : '');
  document.getElementById('json').textContent = s.desconectado ? '(sin respuesta: guante desconectado)' : JSON.stringify(s.datos);
 }); }
for (const k of ['pulgar','medio','anular','menique','desconectado'])
  document.getElementById(k).onclick = e => send(k + '=' + (e.target.classList.contains('on') ? 0 : 1));
document.getElementById('sinMpu').onclick = e => send('mpuOk=' + (e.target.classList.contains('on') ? 1 : 0));
document.getElementById('brusco').onclick = () => send('brusco=1');
document.getElementById('reset').onclick = () => send('reset=1');
document.getElementById('indice').oninput = e => send('indice=' + e.target.value);
document.getElementById('angulo').oninput = e => send('angulo=' + e.target.value);
document.querySelectorAll('[data-flex]').forEach(b => b.onclick = () => send('indice=' + b.dataset.flex));
const cont = document.getElementById('frases');
for (const [c, t] of FRASES) {
  const b = document.createElement('button'); b.textContent = t;
  b.onclick = () => send('combo=' + c); cont.appendChild(b);
}
cargar(); setInterval(cargar, 500);
</script></body></html>""".encode("utf-8")


class Manejador(BaseHTTPRequestHandler):
    def responder(self, codigo, cuerpo, tipo="application/json"):
        self.send_response(codigo)
        self.send_header("Content-Type", tipo + "; charset=utf-8")
        self.send_header("Content-Length", str(len(cuerpo)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(cuerpo)

    def do_GET(self):
        url = urlparse(self.path)
        ruta = url.path
        if ruta == "/":
            return self.responder(200, pagina_esp32(), "text/html")
        if ruta == "/panel":
            return self.responder(200, PANEL, "text/html")
        if ruta == "/datos":
            if estado["desconectado"]:
                return self.responder(503, b"{}")
            return self.responder(200, json.dumps(lectura()).encode())
        if ruta == "/calibrar":
            if estado["desconectado"]:
                return self.responder(503, b"{}")
            with lock:
                ok = estado["mpuOk"]
                if ok:
                    estado["angulo"] = 0.0
                interno["flexModo"] = 0
            return self.responder(200, json.dumps({"ok": ok}).encode())
        if ruta == "/control":
            self.aplicar(parse_qs(url.query))
            return self.responder(200, b'{"ok":true}')
        if ruta == "/estado":
            datos = lectura()
            with lock:
                e = dict(estado, brusco=time.time() < interno["alertaHasta"], datos=datos)
            return self.responder(200, json.dumps(e).encode())
        return self.responder(404, b"No encontrado", "text/plain")

    def aplicar(self, q):
        v = {k: vals[-1] for k, vals in q.items()}
        with lock:
            for k in ("pulgar", "medio", "anular", "menique", "desconectado", "mpuOk"):
                if k in v:
                    estado[k] = v[k] == "1"
            if "indice" in v:
                estado["indice"] = max(0, min(100, int(float(v["indice"]))))
            if "angulo" in v:
                estado["angulo"] = max(0.0, min(90.0, float(v["angulo"])))
            if "brusco" in v:
                interno["alertaHasta"] = time.time() + DURACION_ALERTA_S
            if "reset" in v:
                estado.update(pulgar=False, medio=False, anular=False, menique=False, indice=0, angulo=0.0)
            if "combo" in v:
                c = v["combo"]
                if len(c) == 4:      # I, M, A, Me (sin pulgar)
                    c = "0" + c
                p, i, m, a, me = (x == "1" for x in c)
                estado.update(pulgar=p, medio=m, anular=a, menique=me, indice=90 if i else 0)

    def log_message(self, *args):
        pass


def ips_locales():
    ips = set()
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            ips.add(info[4][0])
    except OSError:
        pass
    return sorted(ip for ip in ips if not ip.startswith("127."))


if __name__ == "__main__":
    servidor = ThreadingHTTPServer(("0.0.0.0", PUERTO), Manejador)
    print("Simulador SmartFinger en marcha (Ctrl+C para salir)\n")
    print(f"  Panel de control:  http://localhost:{PUERTO}/panel")
    print(f"  Página del ESP32:  http://localhost:{PUERTO}/")
    for ip in ips_locales():
        print(f"  En la app (misma red Wi-Fi), IP del guante:  {ip}:{PUERTO}")
    print("  En el emulador de Android Studio:              10.0.2.2:" + str(PUERTO))
    try:
        servidor.serve_forever()
    except KeyboardInterrupt:
        print("\nSimulador detenido.")
