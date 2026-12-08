# Video comercial SmartFinger — guion (75 s, 16:9)

El borrador está en `video/salida/smartfinger.mp4`. Las tomas que faltan aparecen como **«TOMA PENDIENTE · Vx»**: cuando dejen el archivo en `video/material/`, se vuelve a armar el video y la toma aparece sola.

## Guion y narración

Lean la narración con calma; cada texto cabe en su tiempo. Durante la demostración (33–50 s) **no hablen**: ahí se escucha la voz de la app.

| Tiempo | Escena | En pantalla | Narración |
|---|---|---|---|
| 0:00–0:08 | El problema | **V9** persona usando el guante | «Para muchas personas, pedir agua o avisar que sienten dolor es un reto de todos los días.» |
| 0:08–0:18 | Presentación | Logo → **V1** mano con el guante | «Presentamos SmartFinger: un guante inteligente que convierte el movimiento de tus dedos en frases.» |
| 0:18–0:23 | Cómo funciona | «4 dedos, 16 frases» + guía de la app | «Cada combinación de dedos es una frase, y el teléfono la dice en voz alta.» |
| 0:23–0:28 | | «El índice: Sí o No» | «El índice responde Sí o No, según cuánto lo dobles.» |
| 0:28–0:33 | | «El pulgar: emergencia» | «Y el pulgar activa una alarma de emergencia.» |
| 0:33–0:50 | Demostración | **V2, V4, V5** junto a la app | «Así funciona en la práctica.» *(y silencio: habla la app)* |
| 0:50–0:57 | Emergencia | **V6** junto a la app en rojo | «En una emergencia, un solo gesto alerta a todos.» |
| 0:57–1:00 | Protección | **V7** junto a «Sensores bloqueados» | «Si la mano baja, los sensores se pausan para evitar errores.» |
| 1:00–1:05 | Sin Internet | **V8** junto a la app conectada | «Sin Internet ni servidores: el guante crea su propia red Wi-Fi.» |
| 1:05–1:10 | Sensores | **F6** junto a las gráficas | «Y la app muestra en vivo lo que mide cada sensor.» |
| 1:10–1:15 | Cierre | Logo, lema y nombres | «SmartFinger. Tu voz, en tus manos.» |

## Tomas que faltan (`video/material/`)

Horizontal, 1080p, buena luz y fondo liso. Dejen 2 s quietos al inicio de cada clip. **Graben con sonido** los clips donde el teléfono habla.

| Archivo | Qué grabar |
|---|---|
| `V1-mano.mp4` | Mano con el guante abriéndose y cerrándose despacio |
| `V2-sed.mp4` | Doblar el **anular**; que se vean la mano y el teléfono diciendo «Tengo sed…» |
| `V4-dolor.mp4` | Doblar **índice y medio**: «Siento dolor…» en rojo |
| `V5-si-no.mp4` | Índice a medias («Sí») y a los 4 s del todo («No») |
| `V6-emergencia.mp4` | Mantener el **pulgar** doblado: sirena y pantalla roja |
| `V7-mano-abajo.mp4` | Bajar la mano: «Sensores bloqueados» |
| `V8-wifi.mp4` | Teléfono conectándose a **SmartFinger_Hub** |
| `V9-uso-real.mp4` | Alguien sentado o acostado usando el guante (toma emotiva) |
| `F1-guante.jpg` | Foto del guante completo (se usa si no hay V1) |
| `F2-esp32.jpg` | Foto del ESP32 |
| `F6-giroscopio.jpg` | Foto del MPU-6050 |

Si una toma necesita empezar más tarde, cambien `INICIO_TOMA` en `armar_video.py`.

## Nombres y universidad

Editen al inicio de `video/armar_video.py`:

```python
EQUIPO = "Nombre 1 · Nombre 2 · Nombre 3"
INSTITUCION = "Universidad · Carrera · Materia"
```

## Narración

Dos opciones:

1. **Grabar sobre el video final** en CapCut o en el editor del teléfono.
2. **Grabarla aparte** mientras ven el borrador (con la grabadora del teléfono, en un cuarto silencioso) y guardarla como `video/material/narracion.m4a`. El script la mezcla sola sobre todo el video.

## Volver a armar el video

```powershell
python video/armar_video.py
```

Para volver a grabar los clips de la app (emulador encendido y `python tools/simulador_guante.py` en marcha):

```powershell
python video/grabar_app.py
```
