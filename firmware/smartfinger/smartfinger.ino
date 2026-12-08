#include <WiFi.h>
#include <WebServer.h>
#include <Wire.h>
#include <math.h>

// ==========================================
// 1. CONFIGURACIÓN DE RED WI-FI
// ==========================================
const char* ssid_AP     = "SmartFinger_Hub";
const char* password_AP = "12345678";  

WebServer server(80);

// ==========================================
// 2. CONFIGURACIÓN DE SENSORES
// ==========================================
#define PIN_TILT_PULGAR   13
#define PIN_TILT_MEDIO    27
#define PIN_TILT_ANULAR   26
#define PIN_TILT_MENIQUE  14
#define PIN_FLEX_INDICE   34   // ADC1: funciona con el Wi-Fi encendido (los pines ADC2 no).
#define PIN_SDA_MPU       21
#define PIN_SCL_MPU       22

// Nivel que lee cada sensor tilt cuando su dedo está DOBLADO (todos usan
// INPUT_PULLUP). Si un dedo aparece activo en reposo, cambia su valor
// LOW <-> HIGH. El pulgar está en LOW: así un cable suelto (que deja el pin en
// HIGH) se lee como reposo y no puede dejar la alarma de emergencia sonando.
#define ESTADO_PULGAR_ACTIVO   LOW
#define ESTADO_MEDIO_ACTIVO    HIGH
#define ESTADO_ANULAR_ACTIVO   LOW
#define ESTADO_MENIQUE_ACTIVO  HIGH

// Flex del índice con autocalibración: al encender (y con el botón
// "Fijar Posición inicial") se guarda la lectura con el dedo ESTIRADO como
// reposo. El porcentaje es cuánto se aleja la lectura de ese reposo, sin
// importar si el flex sube o baja al doblarse ni el valor de la resistencia
// del divisor. El rango se amplía solo con la mayor flexión observada.
const int RANGO_MIN_FLEX = 500;   // cuentas ADC para considerar 100 % al inicio
int flexReposo   = -1;            // lectura cruda con el dedo estirado
int flexRango    = RANGO_MIN_FLEX;
int flexCrudo    = 0;             // última lectura cruda (se envía en /datos)

// Lecturas del flex promediadas para reducir el ruido del ADC del ESP32.
const int MUESTRAS_FLEX = 8;

// Umbrales del flex (en %) con histéresis: para cambiar de modo hay que
// superar el umbral por HISTERESIS_FLEX puntos, así el modo no "parpadea"
// cuando el dedo queda justo en el límite.
const int UMBRAL_FLEX_MEDIO = 25;
const int UMBRAL_FLEX_ALTO  = 65;
const int HISTERESIS_FLEX   = 4;
int flexModoActual = 0;   // 0 = reposo, 1 = inclinación media, 2 = inclinación alta

// ==========================================
// 3. CONFIGURACIÓN MPU-6050 (ACELERÓMETRO + GIROSCOPIO)
// ==========================================
const uint8_t MPU_ADDR = 0x68;
int16_t accelX = 0, accelY = 0, accelZ = 0;
int16_t gyroX  = 0, gyroY  = 0, gyroZ  = 0;
int16_t prevAccelX = 0, prevAccelY = 0;

float baseAccelX = 0.0f, baseAccelY = 0.0f, baseAccelZ = 16384.0f;
float baseMag = 16384.0f;
int32_t baseGyroX = 0, baseGyroY = 0, baseGyroZ = 0;

bool mpuDetectado = false;
bool manoAbajo = false;
bool alertaDanoSensores = false;
float anguloDesdeInicio = 0.0f;

const float   UMBRAL_BLOQUEO_GRADOS    = 50.0f;
const float   UMBRAL_DESBLOQUEO_GRADOS = 38.0f;
const int32_t UMBRAL_MOV_BRUSCO        = 9500;
const int32_t UMBRAL_GIRO_BRUSCO       = 15000;
const unsigned long DURACION_ALERTA_MS = 3500;

int contManoAbajo = 0;
int contManoArriba = 0;
int contMovBrusco = 0;
unsigned long tiempoAlertaDano = 0;
unsigned long ultimaLecturaMPU = 0;
const unsigned long INTERVALO_MPU_MS = 50;

// Si el MPU deja de responder (cable flojo), se desactiva la protección en vez de
// dejar los sensores bloqueados para siempre, y se reintenta conectarlo.
int fallosLecturaMPU = 0;
const int MAX_FALLOS_MPU = 10;                 // 10 × 50 ms = 0,5 s sin respuesta
unsigned long ultimoReintentoMPU = 0;
const unsigned long INTERVALO_REINTENTO_MPU_MS = 3000;

// ==========================================
// 4. INTERFAZ PARA USUARIO
// ==========================================
const char PAGINA_HTML[] PROGMEM = R"=====(
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>SmartFinger - Comunicador</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      font-family: 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
      background: radial-gradient(circle at 50% 0%, #111c2e 0%, #090d14 70%);
      color: #e6edf3;
      min-height: 100vh;
      padding: 16px;
      display: flex;
      justify-content: center;
      transition: background 0.35s ease;
    }
    body.global-emergency {
      background: radial-gradient(circle at 50% 0%, #3b0d14 0%, #090d14 75%);
    }
    .main-wrapper {
      max-width: 740px;
      width: 100%;
      display: flex;
      flex-direction: column;
      gap: 16px;
    }
    .top-brand-bar {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 4px 6px;
    }
    .brand-icon {
      width: 26px;
      height: 26px;
      filter: drop-shadow(0 0 6px rgba(56, 189, 248, 0.6));
    }
    .brand-name {
      font-size: 16px;
      font-weight: 800;
      letter-spacing: 1.5px;
      color: #f0f6fc;
    }
    .brand-name span { color: #38bdf8; }
    .brand-sub {
      font-size: 12px;
      letter-spacing: 1px;
      color: #8b949e;
      text-transform: uppercase;
      border-left: 1px solid #30363d;
      padding-left: 10px;
    }
    .glass-card {
      background: linear-gradient(180deg, rgba(22, 31, 46, 0.92) 0%, rgba(13, 18, 28, 0.96) 100%);
      border: 1px solid rgba(56, 189, 248, 0.22);
      border-radius: 18px;
      padding: 22px;
      box-shadow: 0 10px 30px rgba(0, 0, 0, 0.55), inset 0 1px 0 rgba(255, 255, 255, 0.06);
      position: relative;
      transition: all 0.3s ease;
    }
    .message-display-card {
      text-align: center;
      background: radial-gradient(circle at 50% 20%, rgba(30, 58, 95, 0.45) 0%, rgba(13, 18, 28, 0.96) 80%);
    }
    .message-display-card.emergency-mode {
      border: 2px solid #ef4444;
      background: radial-gradient(circle at 50% 20%, rgba(153, 27, 27, 0.65) 0%, rgba(24, 10, 14, 0.98) 85%);
      box-shadow: 0 0 32px rgba(239, 68, 68, 0.55), inset 0 0 24px rgba(239, 68, 68, 0.25);
      animation: emergencyCardPulse 0.75s infinite alternate;
    }
    .message-display-card.warning-mode {
      border: 2px solid #f59e0b;
      background: radial-gradient(circle at 50% 20%, rgba(146, 64, 14, 0.55) 0%, rgba(24, 16, 10, 0.98) 85%);
      box-shadow: 0 0 28px rgba(245, 158, 11, 0.45);
    }
    @keyframes emergencyCardPulse {
      from { box-shadow: 0 0 18px rgba(239, 68, 68, 0.35), inset 0 0 14px rgba(239, 68, 68, 0.15); }
      to   { box-shadow: 0 0 38px rgba(239, 68, 68, 0.8),  inset 0 0 30px rgba(239, 68, 68, 0.35); }
    }
    .message-title {
      font-size: 12px;
      font-weight: 600;
      letter-spacing: 2px;
      text-transform: uppercase;
      color: #94a3b8;
      margin-bottom: 10px;
    }
    .current-sentence {
      font-size: 28px;
      font-weight: 700;
      color: #60a5fa;
      text-shadow: 0 0 18px rgba(96, 165, 250, 0.35);
      min-height: 64px;
      display: flex;
      align-items: center;
      justify-content: center;
      line-height: 1.25;
      transition: color 0.3s ease;
    }
    .sentence-alert {
      color: #ff6b6b !important;
      text-shadow: 0 0 22px rgba(255, 107, 107, 0.75) !important;
      animation: pulse 0.7s infinite alternate;
    }
    .sentence-warning {
      color: #fbbf24 !important;
      text-shadow: 0 0 18px rgba(251, 191, 36, 0.55) !important;
    }
    .sentence-locked {
      color: #94a3b8 !important;
      text-shadow: none !important;
    }
    @keyframes pulse {
      from { transform: scale(1); }
      to { transform: scale(1.03); }
    }
    .status-sub {
      font-size: 13px;
      font-weight: 600;
      color: #4ade80;
      margin-top: 6px;
    }
    .status-sub.status-emergency {
      color: #fca5a5;
      font-weight: 700;
    }
    .status-sub.status-warning {
      color: #fcd34d;
      font-weight: 700;
    }
    .status-sub.status-locked {
      color: #94a3b8;
      font-weight: 700;
    }
    .speaking-indicator {
      display: none;
      font-size: 12px;
      font-weight: 700;
      color: #38bdf8;
      background: rgba(56, 189, 248, 0.14);
      border: 1px solid rgba(56, 189, 248, 0.5);
      padding: 4px 14px;
      border-radius: 14px;
      margin: 10px auto 0 auto;
      width: fit-content;
      box-shadow: 0 0 12px rgba(56, 189, 248, 0.25);
    }
    .voice-control {
      display: flex;
      flex-wrap: wrap;
      justify-content: center;
      gap: 12px;
      margin-top: 16px;
    }
    .btn-pill {
      background: rgba(23, 31, 46, 0.9);
      color: #e2e8f0;
      border: 1px solid #334155;
      padding: 9px 18px;
      border-radius: 999px;
      font-size: 12.5px;
      font-weight: 600;
      cursor: pointer;
      display: inline-flex;
      align-items: center;
      gap: 6px;
      transition: all 0.25s ease;
    }
    .btn-pill:hover {
      transform: translateY(-1px);
      background: rgba(30, 41, 59, 0.95);
    }
    .btn-green {
      border-color: #22c55e;
      color: #dcfce7;
      box-shadow: 0 0 14px rgba(34, 197, 94, 0.35), inset 0 0 8px rgba(34, 197, 94, 0.15);
    }
    .btn-purple {
      border-color: rgba(129, 140, 248, 0.45);
      background: rgba(49, 46, 129, 0.35);
      color: #e0e7ff;
    }
    .btn-cyan {
      border-color: #38bdf8;
      color: #e0f2fe;
      box-shadow: 0 0 14px rgba(56, 189, 248, 0.35), inset 0 0 8px rgba(56, 189, 248, 0.15);
    }
    .btn-red {
      border-color: #ef4444;
      background: rgba(127, 29, 29, 0.55);
      color: #fee2e2;
      box-shadow: 0 0 16px rgba(239, 68, 68, 0.45);
    }
    .btn-amber {
      border-color: #f59e0b;
      background: rgba(120, 53, 15, 0.45);
      color: #fef3c7;
      padding: 6px 14px;
      font-size: 11.5px;
    }
    .emergency-banner {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      font-size: 12.5px;
      font-weight: 800;
      letter-spacing: 0.8px;
      color: #64748b;
      margin-top: 14px;
      padding: 6px 16px;
      border-radius: 999px;
      border: 1px solid rgba(100, 116, 139, 0.25);
      transition: all 0.25s ease;
    }
    .emergency-banner.active {
      background: #dc2626;
      color: #ffffff;
      border-color: #fca5a5;
      box-shadow: 0 0 24px rgba(239, 68, 68, 0.85);
      animation: flash 0.5s infinite alternate;
    }
    .motion-warning-banner {
      display: none;
      margin-top: 12px;
      padding: 10px 14px;
      border-radius: 12px;
      background: rgba(154, 52, 18, 0.55);
      border: 1.5px solid #f59e0b;
      color: #fef3c7;
      font-size: 13px;
      font-weight: 700;
      text-align: center;
      box-shadow: 0 0 18px rgba(245, 158, 11, 0.35);
    }
    .motion-warning-banner.visible {
      display: block;
      animation: flash 0.65s infinite alternate;
    }
    @keyframes flash {
      from { transform: scale(0.985); }
      to { transform: scale(1.02); }
    }
    .hand-header {
      width: 100%;
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 10px;
      flex-wrap: wrap;
      margin-bottom: 16px;
    }
    .hand-title {
      font-size: 13px;
      font-weight: 700;
      letter-spacing: 1.4px;
      text-transform: uppercase;
      color: #cbd5e1;
    }
    .active-badge {
      font-size: 12px;
      font-weight: 800;
      background: #22d3ee;
      color: #082f49;
      padding: 4px 12px;
      border-radius: 999px;
      box-shadow: 0 0 14px rgba(34, 211, 238, 0.5);
    }
    .active-badge.badge-locked {
      background: #64748b;
      color: #f8fafc;
      box-shadow: none;
    }
    .active-badge.badge-danger {
      background: #f59e0b;
      color: #451a03;
      box-shadow: 0 0 16px rgba(245, 158, 11, 0.7);
    }
    .bent-counter {
      display: inline-flex;
      align-items: center;
      gap: 10px;
      padding: 6px 14px;
      border-radius: 999px;
      background: rgba(15, 23, 42, 0.6);
      border: 1px solid rgba(148, 163, 184, 0.28);
    }
    .bent-dots { display: inline-flex; gap: 5px; }
    .bent-dot {
      width: 9px;
      height: 9px;
      border-radius: 50%;
      background: rgba(148, 163, 184, 0.3);
      transition: background 0.25s, box-shadow 0.25s, transform 0.25s;
    }
    .bent-dot.on {
      background: var(--accent);
      box-shadow: 0 0 8px var(--accent);
      transform: scale(1.15);
    }
    .bent-text {
      font-size: 12px;
      font-weight: 700;
      color: #e2e8f0;
      white-space: nowrap;
    }
    .bent-counter.locked .bent-dot { background: rgba(100, 116, 139, 0.45); box-shadow: none; transform: none; }
    .bent-counter.locked .bent-text { color: #94a3b8; }
    .fingers-grid {
      display: grid;
      grid-template-columns: repeat(5, 1fr);
      gap: 10px;
      width: 100%;
      transition: opacity 0.3s ease, filter 0.3s ease;
    }
    .fingers-grid.locked {
      opacity: 0.42;
      filter: grayscale(0.65);
    }
    .finger-slot {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 8px;
    }
    .finger-card {
      width: 100%;
      height: 195px;
      border-radius: 14px;
      border: 1.5px solid var(--card-border);
      background: linear-gradient(180deg, var(--card-bg-top) 0%, rgba(12, 16, 26, 0.95) 100%);
      box-shadow: 0 4px 16px rgba(0, 0, 0, 0.4), inset 0 0 18px var(--card-glow);
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: space-between;
      padding-top: 12px;
      overflow: hidden;
      position: relative;
      transition: all 0.3s ease;
    }
    .finger-label {
      font-size: 11px;
      font-weight: 800;
      letter-spacing: 0.8px;
      text-transform: uppercase;
      color: var(--accent);
      z-index: 2;
    }
    .finger-viewport {
      width: 100%;
      height: 155px;
      display: flex;
      align-items: flex-end;
      justify-content: center;
      perspective: 550px;
    }
    .human-finger-svg {
      width: 68px;
      transform-origin: bottom center;
      filter: drop-shadow(0 0 10px var(--card-glow));
      transition: transform 0.35s cubic-bezier(0.34, 1.45, 0.64, 1),
                  filter 0.3s ease;
    }
    .c-pulgar  .human-finger-svg { height: 112px; width: 76px; }
    .c-indice  .human-finger-svg { height: 132px; }
    .c-medio   .human-finger-svg { height: 148px; }
    .c-anular  .human-finger-svg { height: 134px; }
    .c-menique .human-finger-svg { height: 108px; }

    .c-pulgar  { --accent: #f87171; --card-border: rgba(248, 113, 113, 0.55); --card-bg-top: rgba(127, 29, 29, 0.42); --card-glow: rgba(239, 68, 68, 0.28); }
    .c-indice  { --accent: #38bdf8; --card-border: rgba(56, 189, 248, 0.55);  --card-bg-top: rgba(12, 74, 110, 0.38); --card-glow: rgba(56, 189, 248, 0.25); }
    .c-medio   { --accent: #4ade80; --card-border: rgba(74, 222, 128, 0.55);  --card-bg-top: rgba(20, 83, 45, 0.38);  --card-glow: rgba(74, 222, 128, 0.25); }
    .c-anular  { --accent: #facc15; --card-border: rgba(250, 204, 21, 0.55);  --card-bg-top: rgba(113, 63, 18, 0.38); --card-glow: rgba(250, 204, 21, 0.25); }
    .c-menique { --accent: #c084fc; --card-border: rgba(192, 132, 252, 0.55); --card-bg-top: rgba(88, 28, 135, 0.38); --card-glow: rgba(192, 132, 252, 0.25); }

    .finger-slot.accionado .finger-card {
      border-color: var(--accent);
      box-shadow: 0 0 22px var(--card-glow), inset 0 0 28px var(--card-glow);
    }
    .finger-slot.accionado .human-finger-svg {
      transform: rotateX(48deg) scaleY(0.56) translateY(20px);
      filter: drop-shadow(0 0 18px var(--accent)) brightness(1.18);
    }
    .c-pulgar.accionado .human-finger-svg {
      transform: rotateX(44deg) rotateZ(-12deg) scaleY(0.58) translateY(16px);
    }
    .state-text {
      font-size: 10.5px;
      font-weight: 700;
      letter-spacing: 0.8px;
      text-transform: uppercase;
      color: #94a3b8;
      padding: 2px 8px;
      border-radius: 6px;
      transition: all 0.25s ease;
    }
    .finger-slot.accionado .state-text {
      color: var(--accent);
      text-shadow: 0 0 10px var(--card-glow);
      font-weight: 800;
    }

    /* DASHBOARD DE GRÁFICOS DE SENSORES */
    .charts-grid {
      display: grid;
      grid-template-columns: 1fr;
      gap: 14px;
    }
    .chart-panel {
      background: rgba(10, 14, 23, 0.88);
      border: 1px solid rgba(56, 189, 248, 0.18);
      border-radius: 14px;
      padding: 14px;
    }
    .chart-panel-top {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 8px;
      flex-wrap: wrap;
      margin-bottom: 8px;
    }
    .chart-label {
      font-size: 12px;
      font-weight: 700;
      color: #e2e8f0;
    }
    .chart-readout {
      font-size: 12px;
      font-weight: 800;
      color: #38bdf8;
      background: rgba(56, 189, 248, 0.12);
      border: 1px solid rgba(56, 189, 248, 0.35);
      padding: 2px 10px;
      border-radius: 999px;
    }
    .chart-canvas {
      width: 100%;
      height: 125px;
      display: block;
      background: #070b12;
      border-radius: 10px;
      border: 1px solid rgba(148, 163, 184, 0.14);
    }
    .chart-legend {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
      margin-top: 8px;
      font-size: 11px;
      color: #94a3b8;
    }
    .legend-dot {
      display: inline-block;
      width: 8px;
      height: 8px;
      border-radius: 50%;
      margin-right: 5px;
      vertical-align: middle;
    }

    .motion-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      flex-wrap: wrap;
      gap: 10px;
    }
    .motion-meta {
      font-size: 12px;
      color: #94a3b8;
      margin-top: 6px;
    }
    .hub-footer-bar {
      width: 100%;
      margin-top: 14px;
      padding: 9px 16px;
      border-radius: 999px;
      background: rgba(10, 14, 23, 0.85);
      border: 1px solid rgba(56, 189, 248, 0.2);
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      font-size: 11px;
      font-weight: 700;
      letter-spacing: 1.8px;
      color: #94a3b8;
    }
    .hub-led {
      width: 8px;
      height: 8px;
      border-radius: 50%;
      background: #4ade80;
      box-shadow: 0 0 10px #4ade80;
    }
    .hub-led.offline {
      background: #ef4444;
      box-shadow: 0 0 10px #ef4444;
    }
    .history-title {
      font-size: 12.5px;
      font-weight: 700;
      color: #94a3b8;
      margin-bottom: 12px;
      text-transform: uppercase;
      letter-spacing: 1.2px;
    }
    .history-list {
      list-style: none;
      display: flex;
      flex-direction: column;
      gap: 8px;
      max-height: 165px;
      overflow-y: auto;
    }
    .history-item {
      display: flex;
      justify-content: space-between;
      align-items: center;
      background: rgba(10, 14, 23, 0.85);
      padding: 10px 14px;
      border-radius: 10px;
      border-left: 3px solid #38bdf8;
      font-size: 13px;
      color: #e2e8f0;
    }
    .history-item.emergency-item {
      border-left-color: #ef4444;
      background: rgba(69, 10, 10, 0.55);
      color: #fecaca;
      font-weight: 600;
    }
    .history-item.warning-item {
      border-left-color: #f59e0b;
      background: rgba(120, 53, 15, 0.45);
      color: #fef3c7;
      font-weight: 600;
    }
    .history-time {
      color: #64748b;
      font-size: 11.5px;
      margin-left: 12px;
      white-space: nowrap;
    }
    @media (max-width: 560px) {
      .fingers-grid { gap: 6px; }
      .finger-card { height: 165px; }
      .finger-label { font-size: 9.5px; }
      .state-text { font-size: 9px; }
      .current-sentence { font-size: 22px; }
    }
  </style>
</head>
<body>
  <div class="main-wrapper">
    <div class="top-brand-bar">
      <svg class="brand-icon" viewBox="0 0 32 32" fill="none">
        <path d="M9 15V7.5C9 6.67 9.67 6 10.5 6C11.33 6 12 6.67 12 7.5V14M12 13V5.5C12 4.67 12.67 4 13.5 4C14.33 4 15 4.67 15 5.5V13M15 13V6.5C15 5.67 15.67 5 16.5 5C17.33 5 18 5.67 18 6.5V14M18 14V9.5C18 8.67 18.67 8 19.5 8C20.33 8 21 8.67 21 9.5V18.5C21 23.19 17.19 27 12.5 27H11.5C7.91 27 5 24.09 5 20.5V16.5C5 15.67 5.67 15 6.5 15C7.33 15 8 15.67 8 16.5V18" stroke="#38bdf8" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
      </svg>
      <div class="brand-name">SMART<span>FINGER</span></div>
      <div class="brand-sub">Comunicador Personal</div>
    </div>

    <div id="messageCard" class="glass-card message-display-card">
      <div class="message-title">Lo que quiero decir</div>
      <div id="sentenceDisplay" class="current-sentence">Esperando movimiento...</div>
      <div id="statusSub" class="status-sub">Mano en reposo</div>
      <div id="speakingBadge" class="speaking-indicator">🔊 Hablando en voz alta...</div>

      <div class="voice-control">
        <button id="btnVoiceToggle" class="btn-pill btn-green" onclick="alternarVoz()">🔊 Voz Alta: ON</button>
        <button class="btn-pill btn-purple" onclick="leerMensajeActual()">🗣️ Repetir Mensaje</button>
        <button class="btn-pill btn-cyan" onclick="probarVoz()">🔉 Probar Sonido</button>
        <button id="btnStopAlarm" class="btn-pill btn-red" style="display:none;" onclick="detenerAlarmaEmergencia()">🔇 Silenciar Alarma</button>
      </div>

      <div>
        <div id="emergencyAlert" class="emergency-banner">ALARMA DE EMERGENCIA EN ESPERA</div>
      </div>
    </div>

    <div class="glass-card">
      <div class="hand-header">
        <span class="hand-title">Movimiento de los Dedos</span>
        <span id="bentCounter" class="bent-counter">
          <span class="bent-dots">
            <span id="dot-p" class="bent-dot c-pulgar"></span>
            <span id="dot-i" class="bent-dot c-indice"></span>
            <span id="dot-m" class="bent-dot c-medio"></span>
            <span id="dot-a" class="bent-dot c-anular"></span>
            <span id="dot-me" class="bent-dot c-menique"></span>
          </span>
          <span id="activeCount" class="bent-text">0 de 5 doblados</span>
        </span>
      </div>

      <div id="fingersGrid" class="fingers-grid">
        <div id="unit-p" class="finger-slot c-pulgar">
          <div class="finger-card">
            <span class="finger-label">Pulgar</span>
            <div class="finger-viewport">
              <svg class="human-finger-svg" viewBox="0 0 90 130">
                <defs>
                  <linearGradient id="skinPulgar" x1="0%" y1="0%" x2="100%" y2="80%">
                    <stop offset="0%" stop-color="#f6c7a8"/>
                    <stop offset="55%" stop-color="#d89774"/>
                    <stop offset="100%" stop-color="#ef4444" stop-opacity="0.8"/>
                  </linearGradient>
                  <linearGradient id="nailPulgar" x1="0%" y1="0%" x2="100%" y2="100%">
                    <stop offset="0%" stop-color="#ffe7d6" stop-opacity="0.9"/>
                    <stop offset="100%" stop-color="#e2a887" stop-opacity="0.6"/>
                  </linearGradient>
                </defs>
                <path d="M 38,128 C 34,102 24,78 16,56 C 10,40 16,24 29,22 C 41,20 51,32 58,48 C 67,70 76,98 80,128 Z"
                      fill="url(#skinPulgar)" stroke="#fca5a5" stroke-width="1.6"/>
                <path d="M 19,43 C 16,33 21,25 28,25 C 33,25 36,31 37,39 C 32,43 24,45 19,43 Z"
                      fill="url(#nailPulgar)"/>
                <path d="M 28,68 Q 41,63 53,66" stroke="#9a5b3c" stroke-width="1.4" stroke-linecap="round" fill="none" opacity="0.55"/>
              </svg>
            </div>
          </div>
          <span id="st-p" class="state-text">EN ESPERA</span>
        </div>

        <div id="unit-i" class="finger-slot c-indice">
          <div class="finger-card">
            <span class="finger-label">Índice</span>
            <div class="finger-viewport">
              <svg class="human-finger-svg" viewBox="0 0 80 170">
                <defs>
                  <linearGradient id="skinIndice" x1="15%" y1="0%" x2="85%" y2="100%">
                    <stop offset="0%" stop-color="#f5c9ac"/>
                    <stop offset="55%" stop-color="#cfa086"/>
                    <stop offset="100%" stop-color="#38bdf8" stop-opacity="0.72"/>
                  </linearGradient>
                </defs>
                <path d="M 21,168 C 20,130 21,92 23,56 C 24,30 28,14 40,14 C 52,14 56,30 57,56 C 59,92 60,130 59,168 Z"
                      fill="url(#skinIndice)" stroke="#7dd3fc" stroke-width="1.6"/>
                <path d="M 30,26 C 30,18 50,18 50,26 L 49,38 C 49,41 31,41 31,38 Z"
                      fill="#ffe8d9" opacity="0.78"/>
                <path d="M 28,64 Q 40,61 52,64" stroke="#8c5840" stroke-width="1.3" stroke-linecap="round" fill="none" opacity="0.5"/>
                <path d="M 26,110 Q 40,106 54,110" stroke="#8c5840" stroke-width="1.4" stroke-linecap="round" fill="none" opacity="0.5"/>
              </svg>
            </div>
          </div>
          <span id="st-i" class="state-text">REPOSO</span>
        </div>

        <div id="unit-m" class="finger-slot c-medio">
          <div class="finger-card">
            <span class="finger-label">Medio</span>
            <div class="finger-viewport">
              <svg class="human-finger-svg" viewBox="0 0 80 185">
                <defs>
                  <linearGradient id="skinMedio" x1="15%" y1="0%" x2="85%" y2="100%">
                    <stop offset="0%" stop-color="#f5c9ac"/>
                    <stop offset="55%" stop-color="#c9a185"/>
                    <stop offset="100%" stop-color="#4ade80" stop-opacity="0.72"/>
                  </linearGradient>
                </defs>
                <path d="M 20,183 C 19,140 20,98 22,58 C 23,30 27,12 40,12 C 53,12 57,30 58,58 C 60,98 61,140 60,183 Z"
                      fill="url(#skinMedio)" stroke="#86efac" stroke-width="1.6"/>
                <path d="M 30,24 C 30,16 50,16 50,24 L 49,37 C 49,40 31,40 31,37 Z"
                      fill="#ffe8d9" opacity="0.78"/>
                <path d="M 28,68 Q 40,65 52,68" stroke="#8c5840" stroke-width="1.3" stroke-linecap="round" fill="none" opacity="0.5"/>
                <path d="M 26,118 Q 40,114 54,118" stroke="#8c5840" stroke-width="1.4" stroke-linecap="round" fill="none" opacity="0.5"/>
              </svg>
            </div>
          </div>
          <span id="st-m" class="state-text">REPOSO</span>
        </div>

        <div id="unit-a" class="finger-slot c-anular">
          <div class="finger-card">
            <span class="finger-label">Anular</span>
            <div class="finger-viewport">
              <svg class="human-finger-svg" viewBox="0 0 80 170">
                <defs>
                  <linearGradient id="skinAnular" x1="15%" y1="0%" x2="85%" y2="100%">
                    <stop offset="0%" stop-color="#f5c9ac"/>
                    <stop offset="55%" stop-color="#d4a37f"/>
                    <stop offset="100%" stop-color="#facc15" stop-opacity="0.72"/>
                  </linearGradient>
                </defs>
                <path d="M 21,168 C 20,130 21,92 23,56 C 24,30 28,14 40,14 C 52,14 56,30 57,56 C 59,92 60,130 59,168 Z"
                      fill="url(#skinAnular)" stroke="#fde047" stroke-width="1.6"/>
                <path d="M 30,26 C 30,18 50,18 50,26 L 49,38 C 49,41 31,41 31,38 Z"
                      fill="#ffe8d9" opacity="0.78"/>
                <path d="M 28,64 Q 40,61 52,64" stroke="#8c5840" stroke-width="1.3" stroke-linecap="round" fill="none" opacity="0.5"/>
                <path d="M 26,110 Q 40,106 54,110" stroke="#8c5840" stroke-width="1.4" stroke-linecap="round" fill="none" opacity="0.5"/>
              </svg>
            </div>
          </div>
          <span id="st-a" class="state-text">REPOSO</span>
        </div>

        <div id="unit-me" class="finger-slot c-menique">
          <div class="finger-card">
            <span class="finger-label">Meñique</span>
            <div class="finger-viewport">
              <svg class="human-finger-svg" viewBox="0 0 80 145">
                <defs>
                  <linearGradient id="skinMenique" x1="15%" y1="0%" x2="85%" y2="100%">
                    <stop offset="0%" stop-color="#f5c9ac"/>
                    <stop offset="55%" stop-color="#cfa08c"/>
                    <stop offset="100%" stop-color="#c084fc" stop-opacity="0.75"/>
                  </linearGradient>
                </defs>
                <path d="M 23,143 C 22,112 23,80 25,50 C 26,28 29,14 40,14 C 51,14 54,28 55,50 C 57,80 58,112 57,143 Z"
                      fill="url(#skinMenique)" stroke="#d8b4fe" stroke-width="1.6"/>
                <path d="M 31,25 C 31,18 49,18 49,25 L 48,35 C 48,38 32,38 32,35 Z"
                      fill="#ffe8d9" opacity="0.78"/>
                <path d="M 29,56 Q 40,53 51,56" stroke="#8c5840" stroke-width="1.3" stroke-linecap="round" fill="none" opacity="0.5"/>
                <path d="M 28,94 Q 40,91 52,94" stroke="#8c5840" stroke-width="1.4" stroke-linecap="round" fill="none" opacity="0.5"/>
              </svg>
            </div>
          </div>
          <span id="st-me" class="state-text">REPOSO</span>
        </div>
      </div>

      <div class="hub-footer-bar">
        <div id="hubLed" class="hub-led"></div>
        <span id="hubText">CONECTANDO CON EL GUANTE...</span>
      </div>
    </div>

    <!-- DASHBOARD DE GRÁFICOS DE SENSORES -->
    <div class="glass-card">
      <div class="hand-header">
        <span class="hand-title">Comportamiento de los Sensores en Vivo</span>
        <span class="active-badge">TIEMPO REAL</span>
      </div>

      <div class="charts-grid">
        <!-- Gráfico 1: Sensor Flex en el Dedo Índice -->
        <div class="chart-panel">
          <div class="chart-panel-top">
            <span class="chart-label">Flexión del Dedo Índice (0% – 100%)</span>
            <span id="readoutFlex" class="chart-readout">0% • Reposo</span>
          </div>
          <canvas id="cvFlex" class="chart-canvas" width="640" height="125"></canvas>
          <div class="chart-legend">
            <span><i class="legend-dot" style="background:#38bdf8;"></i>Dedo Índice</span>
            <span><i class="legend-dot" style="background:#f59e0b;"></i>Umbral Medio (25%)</span>
            <span><i class="legend-dot" style="background:#ef4444;"></i>Umbral Alto (65%)</span>
          </div>
        </div>

        <!-- Gráfico 2: Sensores de Inclinación en Pulgar, Medio, Anular y Meñique -->
        <div class="chart-panel">
          <div class="chart-panel-top">
            <span class="chart-label">Inclinación de Dedos (Pulgar, Medio, Anular, Meñique)</span>
            <span id="readoutTilt" class="chart-readout">Sin inclinación</span>
          </div>
          <canvas id="cvTilt" class="chart-canvas" width="640" height="125"></canvas>
          <div class="chart-legend">
            <span><i class="legend-dot" style="background:#f87171;"></i>Pulgar</span>
            <span><i class="legend-dot" style="background:#4ade80;"></i>Medio</span>
            <span><i class="legend-dot" style="background:#facc15;"></i>Anular</span>
            <span><i class="legend-dot" style="background:#c084fc;"></i>Meñique</span>
          </div>
        </div>

        <!-- Gráfico 3: Ángulo de la Mano respecto a la Posición Inicial -->
        <div class="chart-panel">
          <div class="chart-panel-top">
            <span class="chart-label">Inclinación General de la Mano (0° – 90°)</span>
            <span id="readoutAngulo" class="chart-readout">0°</span>
          </div>
          <canvas id="cvAngulo" class="chart-canvas" width="640" height="125"></canvas>
          <div class="chart-legend">
            <span><i class="legend-dot" style="background:#22d3ee;"></i>Desviación de la mano</span>
            <span><i class="legend-dot" style="background:#ef4444;"></i>Límite de bloqueo (50°)</span>
          </div>
        </div>
      </div>
    </div>

    <div class="glass-card">
      <div class="hand-header">
        <span class="hand-title">Postura y Protección de Sensores</span>
        <span id="motionBadge" class="active-badge">ESTABLE</span>
      </div>
      <div class="motion-row">
        <div>
          <div id="motionSummary" class="status-sub" style="margin-top:0;">
            Mano en posición inicial
          </div>
          <div id="motionMeta" class="motion-meta">
            Inclinación desde posición inicial: 0°
          </div>
        </div>
        <button id="btnCalibrar" class="btn-pill btn-amber" onclick="calibrarPosicionInicial()">🎯 Fijar Posición Inicial</button>
      </div>
      <div id="motionWarningBanner" class="motion-warning-banner">
        ⚠️ ¡CUIDADO! Movimiento excesivo hacia los lados o adelante/atrás: puede dañar los sensores y el flex.
      </div>
    </div>

    <div class="glass-card">
      <div class="history-title">Mensajes Recientes</div>
      <ul id="historyList" class="history-list">
        <li class="history-item">
          <span>Listo para comenzar a comunicarse.</span>
          <span class="history-time" id="initTime">Inicio</span>
        </li>
      </ul>
    </div>
  </div>

  <script>
    const DICCIONARIO = {
      "0000":  { texto: "En reposo / Esperando...", hablar: false, alerta: false },
      "1000":  { texto: "Sí, estoy de acuerdo.", hablar: true, alerta: false },
      "0100":  { texto: "Estoy bien, no te preocupes.", hablar: true, alerta: false },
      "0010":  { texto: "Tengo sed, por favor dame agua.", hablar: true, alerta: false },
      "0001":  { texto: "Necesito ir al baño, por favor ayúdame.", hablar: true, alerta: false },
      "1100":  { texto: "Siento dolor y molestia física.", hablar: true, alerta: true },
      "1010":  { texto: "Tengo dificultad para respirar.", hablar: true, alerta: true },
      "1001":  { texto: "Tengo mareo / Me siento con náuseas.", hablar: true, alerta: false },
      "0110":  { texto: "Por favor, ayúdame a cambiar de postura.", hablar: true, alerta: false },
      "0011":  { texto: "Tengo frío, por favor arrópame.", hablar: true, alerta: false },
      "0101":  { texto: "Tengo mucho calor, enciende la ventilación.", hablar: true, alerta: false },
      "1110":  { texto: "Quiero descansar y dormir un rato.", hablar: true, alerta: false },
      "0111":  { texto: "Por favor, apaga o baja las luces.", hablar: true, alerta: false },
      "1011":  { texto: "", hablar: false, alerta: false },
      "1101":  { texto: "Por favor, llama a mi familiar o cuidador.", hablar: true, alerta: true },
      "1111":  { texto: "Por favor, necesito alimentarme.", hablar: true, alerta: false }
    };

    let vozActiva = true;
    let ultimaOracion = "";
    let mensajeActualMostrado = "";
    let combinacionAnterior = "0000";
    let contadorEstable = 0;
    const UMBRAL_CONFIRMACION = 4;
    const UMBRAL_PULGAR = 2;
    let contadorPulgarEstable = 0;
    let emergenciaDisparada = false;
    let audioDesbloqueado = false;

    let ultimoAvisoDanoMs = 0;
    const COOLDOWN_AVISO_DANO_MS = 6000;
    let estabaBloqueado = false;

    let audioCtx = null;
    let intervaloAlarma = null;

    // Conexión con el guante: lecturas secuenciales con tiempo límite.
    const INTERVALO_LECTURA_MS = 250;
    const TIMEOUT_LECTURA_MS = 2000;
    const FALLOS_PARA_DESCONEXION = 4;
    let fallosSeguidos = 0;
    let conectado = null;   // null = aún no se sabe

    // Historial para gráficos de sensores (50 muestras)
    const MAX_MUESTRAS = 50;
    const histSensores = {
      indice:  new Array(MAX_MUESTRAS).fill(0),
      pulgar:  new Array(MAX_MUESTRAS).fill(0),
      medio:   new Array(MAX_MUESTRAS).fill(0),
      anular:  new Array(MAX_MUESTRAS).fill(0),
      menique: new Array(MAX_MUESTRAS).fill(0),
      angulo:  new Array(MAX_MUESTRAS).fill(0)
    };

    document.getElementById('initTime').innerText = "Inicio • " + new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });

    function empujarMuestra(arr, val) {
      arr.push(val);
      arr.shift();
    }

    // Ajusta el canvas a la densidad de píxeles de la pantalla y devuelve un
    // contexto que dibuja en píxeles CSS (así el grosor de línea es el mismo
    // en un celular que en una laptop).
    function prepararCanvas(canvas) {
      const dpr = window.devicePixelRatio || 1;
      const rect = canvas.getBoundingClientRect();
      const w = Math.max(300, Math.round(rect.width));
      const h = Math.max(90, Math.round(rect.height));
      if (canvas.width !== Math.round(w * dpr) || canvas.height !== Math.round(h * dpr)) {
        canvas.width = Math.round(w * dpr);
        canvas.height = Math.round(h * dpr);
      }
      const ctx = canvas.getContext('2d');
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      return { ctx, w, h };
    }

    function dibujarRejilla(ctx, w, h, filas = 4) {
      ctx.clearRect(0, 0, w, h);
      ctx.strokeStyle = "rgba(148, 163, 184, 0.14)";
      ctx.lineWidth = 1;
      for (let i = 1; i < filas; i++) {
        const y = (h / filas) * i;
        ctx.beginPath();
        ctx.moveTo(0, y);
        ctx.lineTo(w, y);
        ctx.stroke();
      }
    }

    function dibujarLineaReferencia(ctx, w, h, valor, maxVal, color) {
      const y = h - (Math.min(maxVal, Math.max(0, valor)) / maxVal) * h;
      ctx.save();
      ctx.strokeStyle = color;
      ctx.setLineDash([5, 5]);
      ctx.lineWidth = 1.2;
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(w, y);
      ctx.stroke();
      ctx.restore();
    }

    function trazarSerie(ctx, w, h, datos, maxVal, color, grosor = 2.2) {
      ctx.strokeStyle = color;
      ctx.lineWidth = grosor;
      ctx.lineJoin = "round";
      ctx.lineCap = "round";
      ctx.beginPath();
      const pasoX = w / (datos.length - 1);
      for (let i = 0; i < datos.length; i++) {
        const norm = Math.min(maxVal, Math.max(0, datos[i])) / maxVal;
        const y = h - norm * (h - 8) - 4;
        const x = i * pasoX;
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.stroke();
    }

    function actualizarGraficosSensores(flexPct, pVal, mVal, aVal, meVal, anguloVal, flexModo, bloqueado) {
      empujarMuestra(histSensores.indice, bloqueado ? 0 : flexPct);
      empujarMuestra(histSensores.pulgar, bloqueado ? 0 : pVal);
      empujarMuestra(histSensores.medio, bloqueado ? 0 : mVal);
      empujarMuestra(histSensores.anular, bloqueado ? 0 : aVal);
      empujarMuestra(histSensores.menique, bloqueado ? 0 : meVal);
      empujarMuestra(histSensores.angulo, Math.min(90, Math.max(0, anguloVal)));

      // Si la pestaña no se ve, solo se guardan las muestras (ahorra batería).
      if (document.hidden) return;

      // 1. Gráfico Flex Índice
      const gFlex = prepararCanvas(document.getElementById('cvFlex'));
      dibujarRejilla(gFlex.ctx, gFlex.w, gFlex.h, 4);
      dibujarLineaReferencia(gFlex.ctx, gFlex.w, gFlex.h, 25, 100, "rgba(245, 158, 11, 0.55)");
      dibujarLineaReferencia(gFlex.ctx, gFlex.w, gFlex.h, 65, 100, "rgba(239, 68, 68, 0.55)");
      trazarSerie(gFlex.ctx, gFlex.w, gFlex.h, histSensores.indice, 100, "#38bdf8", 2.5);

      const estadoFlexTxt = bloqueado
        ? "Bloqueado"
        : (flexModo === 2 ? "Inclinación alta" : (flexModo === 1 ? "Inclinación media" : "Reposo"));
      document.getElementById('readoutFlex').innerText = `${bloqueado ? 0 : flexPct}% • ${estadoFlexTxt}`;

      // 2. Gráfico Sensores de Inclinación en Dedos
      const gTilt = prepararCanvas(document.getElementById('cvTilt'));
      dibujarRejilla(gTilt.ctx, gTilt.w, gTilt.h, 2);
      trazarSerie(gTilt.ctx, gTilt.w, gTilt.h, histSensores.pulgar, 100, "#f87171", 2.2);
      trazarSerie(gTilt.ctx, gTilt.w, gTilt.h, histSensores.medio, 100, "#4ade80", 2.2);
      trazarSerie(gTilt.ctx, gTilt.w, gTilt.h, histSensores.anular, 100, "#facc15", 2.2);
      trazarSerie(gTilt.ctx, gTilt.w, gTilt.h, histSensores.menique, 100, "#c084fc", 2.2);

      const activosTilt = [];
      if (!bloqueado) {
        if (pVal > 55) activosTilt.push("Pulgar");
        if (mVal > 55) activosTilt.push("Medio");
        if (aVal > 55) activosTilt.push("Anular");
        if (meVal > 55) activosTilt.push("Meñique");
      }
      document.getElementById('readoutTilt').innerText =
        activosTilt.length ? activosTilt.join(", ") : "Sin inclinación";

      // 3. Gráfico Ángulo de la Mano
      const gAng = prepararCanvas(document.getElementById('cvAngulo'));
      dibujarRejilla(gAng.ctx, gAng.w, gAng.h, 3);
      dibujarLineaReferencia(gAng.ctx, gAng.w, gAng.h, 50, 90, "rgba(239, 68, 68, 0.65)");
      trazarSerie(gAng.ctx, gAng.w, gAng.h, histSensores.angulo, 90, "#22d3ee", 2.5);
      document.getElementById('readoutAngulo').innerText = `${Math.round(anguloVal)}°`;
    }

    function obtenerAudioContext() {
      if (!audioCtx) {
        const Ctx = window.AudioContext || window.webkitAudioContext;
        if (Ctx) audioCtx = new Ctx();
      }
      if (audioCtx && audioCtx.state === 'suspended') {
        audioCtx.resume();
      }
      return audioCtx;
    }

    function desbloquearAudio() {
      if (audioDesbloqueado) return;
      obtenerAudioContext();
      if ('speechSynthesis' in window) {
        window.speechSynthesis.speak(new SpeechSynthesisUtterance(""));
      }
      audioDesbloqueado = true;
    }
    document.body.addEventListener('click', desbloquearAudio, { once: true });
    document.body.addEventListener('touchstart', desbloquearAudio, { once: true });

    function calibrarPosicionInicial() {
      desbloquearAudio();
      const btn = document.getElementById('btnCalibrar');
      btn.innerText = "⏳ Calibrando...";
      btn.disabled = true;
      fetch('/calibrar')
        .then(res => res.json())
        .then(r => {
          if (r && r.ok) {
            btn.innerText = "✅ Posición Guardada";
            agregarAlHistorial("Posición inicial de la mano calibrada.", "normal");
          } else {
            btn.innerText = "⚠️ Sin sensor de postura";
            agregarAlHistorial("No se pudo calibrar: sensor de postura no detectado.", "warning");
          }
        })
        .catch(() => {
          btn.innerText = "⚠️ Sin conexión";
        })
        .finally(() => {
          setTimeout(() => {
            btn.innerText = "🎯 Fijar Posición Inicial";
            btn.disabled = false;
          }, 1800);
        });
    }

    function alternarVoz() {
      desbloquearAudio();
      vozActiva = !vozActiva;
      const btn = document.getElementById('btnVoiceToggle');
      if (vozActiva) {
        btn.innerText = "🔊 Voz Alta: ON";
        btn.classList.add('btn-green');
        hablar("Voz alta activada.");
      } else {
        btn.innerText = "🔇 Voz Alta: OFF";
        btn.classList.remove('btn-green');
        if ('speechSynthesis' in window) window.speechSynthesis.cancel();
      }
    }

    function hablar(frase, forzar = false) {
      if (!frase || !frase.trim()) return;
      if ((!vozActiva && !forzar) || !('speechSynthesis' in window)) return;
      window.speechSynthesis.cancel();
      const utter = new SpeechSynthesisUtterance(frase);
      utter.lang = 'es-ES';
      utter.rate = 1.02;
      utter.pitch = 1.08;
      utter.volume = 1.0;

      const voces = window.speechSynthesis.getVoices();
      const vozEs = voces.find(v => v.lang.startsWith('es'));
      if (vozEs) utter.voice = vozEs;

      const badge = document.getElementById('speakingBadge');
      utter.onstart = () => { badge.style.display = "block"; };
      utter.onend   = () => { badge.style.display = "none"; };
      utter.onerror = () => { badge.style.display = "none"; };
      window.speechSynthesis.speak(utter);
    }

    function leerMensajeActual() {
      desbloquearAudio();
      const textoALeer = mensajeActualMostrado || ultimaOracion || "Aún no se ha enviado ningún mensaje.";
      hablar(textoALeer, true);
    }

    function probarVoz() {
      desbloquearAudio();
      reproducirPulsoSirena();
      hablar("El sonido y la voz funcionan a volumen alto.", true);
    }

    function reproducirPulsoSirena() {
      try {
        const ctx = obtenerAudioContext();
        if (!ctx) return;
        const ahora = ctx.currentTime;
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = "sawtooth";
        osc.frequency.setValueAtTime(960, ahora);
        osc.frequency.setValueAtTime(720, ahora + 0.25);
        osc.frequency.setValueAtTime(960, ahora + 0.50);
        osc.frequency.setValueAtTime(720, ahora + 0.75);
        gain.gain.setValueAtTime(0.01, ahora);
        gain.gain.linearRampToValueAtTime(0.55, ahora + 0.04);
        gain.gain.setValueAtTime(0.55, ahora + 0.92);
        gain.gain.exponentialRampToValueAtTime(0.001, ahora + 1.0);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(ahora);
        osc.stop(ahora + 1.0);
      } catch (e) {}
    }

    function reproducirPitidoAdvertencia() {
      try {
        const ctx = obtenerAudioContext();
        if (!ctx) return;
        const ahora = ctx.currentTime;
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = "triangle";
        osc.frequency.setValueAtTime(620, ahora);
        osc.frequency.setValueAtTime(480, ahora + 0.18);
        gain.gain.setValueAtTime(0.01, ahora);
        gain.gain.linearRampToValueAtTime(0.4, ahora + 0.02);
        gain.gain.exponentialRampToValueAtTime(0.001, ahora + 0.38);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(ahora);
        osc.stop(ahora + 0.4);
      } catch (e) {}
    }

    function iniciarAlarmaEmergencia() {
      document.getElementById('btnStopAlarm').style.display = "inline-flex";
      reproducirPulsoSirena();
      if (!intervaloAlarma) {
        intervaloAlarma = setInterval(reproducirPulsoSirena, 1050);
      }
    }

    function detenerAlarmaEmergencia() {
      if (intervaloAlarma) {
        clearInterval(intervaloAlarma);
        intervaloAlarma = null;
      }
      document.getElementById('btnStopAlarm').style.display = "none";
      document.getElementById('messageCard').classList.remove('emergency-mode');
      document.body.classList.remove('global-emergency');
      const banner = document.getElementById('emergencyAlert');
      banner.classList.remove('active');
      banner.innerText = "ALARMA DE EMERGENCIA EN ESPERA";
    }

    function agregarAlHistorial(frase, tipo = "normal") {
      if (!frase || !frase.trim()) return;
      const lista = document.getElementById('historyList');
      const li = document.createElement('li');
      let claseExtra = "";
      if (tipo === true || tipo === "emergency") claseExtra = " emergency-item";
      else if (tipo === "warning") claseExtra = " warning-item";
      li.className = 'history-item' + claseExtra;
      const ahora = new Date();
      const horaStr = ahora.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
      const spanTexto = document.createElement('span');
      spanTexto.textContent = frase;
      const spanHora = document.createElement('span');
      spanHora.className = 'history-time';
      spanHora.textContent = horaStr;
      li.appendChild(spanTexto);
      li.appendChild(spanHora);
      lista.insertBefore(li, lista.firstChild);
      if (lista.children.length > 15) lista.removeChild(lista.lastChild);
    }

    function actualizarContador(estados, bloqueado) {
      ['p', 'i', 'm', 'a', 'me'].forEach((id, n) => {
        document.getElementById('dot-' + id).classList.toggle('on', !bloqueado && estados[n] === 1);
      });
      document.getElementById('bentCounter').classList.toggle('locked', bloqueado);
      const total = estados.reduce((x, y) => x + y, 0);
      document.getElementById('activeCount').innerText = bloqueado ? "Bloqueados" : `${total} de 5 doblados`;
    }

    function actualizarDedoAnimado(id, estaAccionado, etiquetaAccion = "DOBLADO", etiquetaReposo = "REPOSO") {
      const unit = document.getElementById(`unit-${id}`);
      const st = document.getElementById(`st-${id}`);
      if (estaAccionado === 1) {
        unit.classList.add('accionado');
        st.innerText = etiquetaAccion;
      } else {
        unit.classList.remove('accionado');
        st.innerText = etiquetaReposo;
      }
    }

    function actualizarEstadoConexion(ok) {
      if (ok === conectado) return;
      const estabaConectado = conectado;
      conectado = ok;
      document.getElementById('hubLed').classList.toggle('offline', !ok);
      document.getElementById('hubText').innerText = ok
        ? "GUANTE SMARTFINGER CONECTADO"
        : "GUANTE DESCONECTADO";
      if (ok && estabaConectado === false) {
        agregarAlHistorial("Conexión con el guante recuperada.", "normal");
      } else if (!ok && estabaConectado === true) {
        agregarAlHistorial("Se perdió la conexión con el guante.", "warning");
      }
    }

    function actualizarEstadoGiroscopio(d) {
      const badge = document.getElementById('motionBadge');
      const summary = document.getElementById('motionSummary');
      const meta = document.getElementById('motionMeta');
      const warnBanner = document.getElementById('motionWarningBanner');
      const fingersGrid = document.getElementById('fingersGrid');

      const mpuOk = d.mpuOk === true;
      const manoAbajo = d.manoAbajo === true;
      const alertaDano = d.alertaDano === true;
      const angulo = d.angulo !== undefined ? Math.round(d.angulo) : 0;

      if (!mpuOk) {
        badge.className = "active-badge badge-locked";
        badge.innerText = "SIN SENSOR";
        summary.className = "status-sub status-locked";
        summary.innerText = "Sensor de postura no detectado";
        meta.innerText = "Protección de postura inactiva";
        warnBanner.classList.remove('visible');
        fingersGrid.classList.remove('locked');
        return;
      }

      meta.innerText = `Desviación desde posición inicial: ${angulo}°`;

      if (alertaDano) {
        badge.className = "active-badge badge-danger";
        badge.innerText = "⚠️ RIESGO SENSORES";
        summary.className = "status-sub status-warning";
        summary.innerText = "Movimiento brusco detectado: mueve la mano más despacio";
        warnBanner.classList.add('visible');
      } else if (manoAbajo) {
        badge.className = "active-badge badge-locked";
        badge.innerText = "🔒 BLOQUEADO";
        summary.className = "status-sub status-locked";
        summary.innerText = "Mano abajo: sensores desactivados";
        warnBanner.classList.remove('visible');
      } else {
        badge.className = "active-badge";
        badge.innerText = "POSICIÓN ACTIVA";
        summary.className = "status-sub";
        summary.innerText = "Mano en posición correcta para usar los sensores";
        warnBanner.classList.remove('visible');
      }

      if (manoAbajo) {
        fingersGrid.classList.add('locked');
      } else {
        fingersGrid.classList.remove('locked');
      }
    }

    function procesarLecturas(d) {
      actualizarEstadoGiroscopio(d);

      const manoAbajo  = d.manoAbajo === true;
      const alertaDano = d.alertaDano === true;
      const anguloVal  = d.angulo !== undefined ? Number(d.angulo) : 0;

      const flexPct  = (d.indice !== undefined ? d.indice : 0);
      const flexModo = (d.flexModo !== undefined)
        ? d.flexModo
        : (flexPct > 65 ? 2 : (flexPct >= 25 ? 1 : 0));

      const pRaw  = (d.pulgar  !== undefined ? d.pulgar  : 0);
      const mRaw  = (d.medio   !== undefined ? d.medio   : 0);
      const aRaw  = (d.anular  !== undefined ? d.anular  : 0);
      const meRaw = (d.menique !== undefined ? d.menique : 0);

      actualizarGraficosSensores(flexPct, pRaw, mRaw, aRaw, meRaw, anguloVal, flexModo, manoAbajo);

      const bannerEl  = document.getElementById('emergencyAlert');
      const cardEl    = document.getElementById('messageCard');
      const display   = document.getElementById('sentenceDisplay');
      const statusSub = document.getElementById('statusSub');

      if (alertaDano) {
        const ahoraMs = Date.now();
        cardEl.classList.remove('emergency-mode');
        cardEl.classList.add('warning-mode');
        display.className = "current-sentence sentence-warning";
        display.innerText = "⚠️ ¡Cuidado! Mover mucho la mano puede dañar los sensores.";
        statusSub.className = "status-sub status-warning";
        statusSub.innerText = "Reduce el movimiento hacia los lados o adelante/atrás";

        contadorEstable = 0;
        contadorPulgarEstable = 0;

        if (ahoraMs - ultimoAvisoDanoMs > COOLDOWN_AVISO_DANO_MS) {
          ultimoAvisoDanoMs = ahoraMs;
          reproducirPitidoAdvertencia();
          hablar("Cuidado, mover mucho la mano puede dañar los sensores.");
          agregarAlHistorial("Movimiento excesivo: riesgo de dañar los sensores.", "warning");
        }
        return;
      } else {
        cardEl.classList.remove('warning-mode');
        // Si la alarma sigue sonando, la tarjeta vuelve a verse en modo emergencia.
        if (emergenciaDisparada && intervaloAlarma) cardEl.classList.add('emergency-mode');
      }

      if (manoAbajo) {
        if (emergenciaDisparada) {
          detenerAlarmaEmergencia();
          emergenciaDisparada = false;
        }
        contadorPulgarEstable = 0;
        contadorEstable = 0;
        combinacionAnterior = "00000";

        actualizarDedoAnimado('p', 0, "¡EMERGENCIA!", "BLOQUEADO");
        actualizarDedoAnimado('i', 0, "DOBLADO", "BLOQUEADO");
        actualizarDedoAnimado('m', 0, "DOBLADO", "BLOQUEADO");
        actualizarDedoAnimado('a', 0, "DOBLADO", "BLOQUEADO");
        actualizarDedoAnimado('me', 0, "DOBLADO", "BLOQUEADO");

        actualizarContador([0, 0, 0, 0, 0], true);
        display.className = "current-sentence sentence-locked";
        display.innerText = "Mano abajo — Sensores bloqueados";
        statusSub.className = "status-sub status-locked";
        statusSub.innerText = "Vuelve a la posición inicial para usar los dedos";
        estabaBloqueado = true;
        return;
      } else if (estabaBloqueado) {
        estabaBloqueado = false;
        display.className = "current-sentence";
        display.innerText = "Esperando movimiento...";
        statusSub.className = "status-sub";
        statusSub.innerText = "Sensores listos";
      }

      const pulgarTilt = pRaw  > 55 ? 1 : 0;
      const i          = flexModo > 0 ? 1 : 0;
      const m          = mRaw  > 55 ? 1 : 0;
      const a          = aRaw  > 55 ? 1 : 0;
      const me         = meRaw > 55 ? 1 : 0;

      const etiquetaIndice = flexModo === 2 ? "ALTO" : (flexModo === 1 ? "MEDIO" : "DOBLADO");
      actualizarDedoAnimado('p', pulgarTilt, "¡EMERGENCIA!", "EN ESPERA");
      actualizarDedoAnimado('i', i, etiquetaIndice, "REPOSO");
      actualizarDedoAnimado('m', m);
      actualizarDedoAnimado('a', a);
      actualizarDedoAnimado('me', me);

      actualizarContador([pulgarTilt, i, m, a, me], false);

      // Al soltar el pulgar se apaga la alarma. Antes esto solo se revisaba más
      // abajo, así que si se soltaba el pulgar mientras el índice seguía flexionado
      // la alarma quedaba sonando sin parar.
      if (pulgarTilt === 0 && emergenciaDisparada) {
        detenerAlarmaEmergencia();
        statusSub.className = "status-sub";
        combinacionAnterior = "";
        emergenciaDisparada = false;
        contadorPulgarEstable = 0;
      }

      if (flexModo > 0 && pulgarTilt === 0 && m === 0 && a === 0 && me === 0) {
        const gestoFlex = flexModo === 1 ? "FLEX_1" : "FLEX_2";
        if (gestoFlex === combinacionAnterior) {
          contadorEstable++;
        } else {
          combinacionAnterior = gestoFlex;
          contadorEstable = 0;
        }

        if (contadorEstable === UMBRAL_CONFIRMACION) {
          const fraseFlex = (flexModo === 1)
            ? "Sí, estoy de acuerdo."
            : "No, no estoy de acuerdo.";

          display.className = "current-sentence";
          display.innerText = fraseFlex;
          mensajeActualMostrado = fraseFlex;
          statusSub.className = "status-sub";
          statusSub.innerText = (flexModo === 1)
            ? `Índice inclinación media (${flexPct}%) — Opción 1`
            : `Índice inclinación alta (${flexPct}%) — Opción 2`;

          if (fraseFlex !== ultimaOracion) {
            hablar(fraseFlex);
            agregarAlHistorial(fraseFlex, "normal");
            ultimaOracion = fraseFlex;
          }
        }
        return;
      }

      // El pulgar solo activa la alarma de emergencia (no forma combinaciones).
      const combCuatro = `${i}${m}${a}${me}`;

      if (pulgarTilt === 1) {
        contadorPulgarEstable++;
        if (contadorPulgarEstable >= UMBRAL_PULGAR && !emergenciaDisparada) {
          emergenciaDisparada = true;
          cardEl.classList.add('emergency-mode');
          document.body.classList.add('global-emergency');
          bannerEl.classList.add('active');
          bannerEl.innerText = "¡ALARMA DE EMERGENCIA ACTIVADA!";

          const mensajeEmergencia = "¡ALERTA DE EMERGENCIA! ¡NECESITO AYUDA URGENTE!";
          display.className = "current-sentence sentence-alert";
          display.innerText = mensajeEmergencia;
          statusSub.className = "status-sub status-emergency";
          statusSub.innerText = "Aviso urgente activado";
          mensajeActualMostrado = "Alerta de emergencia. Necesito ayuda urgente.";

          iniciarAlarmaEmergencia();
          hablar("¡Alerta de emergencia! Necesito ayuda urgente.");
          agregarAlHistorial("¡Alerta de emergencia activada!", "emergency");
        }
        return;
      } else {
        contadorPulgarEstable = 0;
      }

      const combActual = combCuatro;

      if (combActual === combinacionAnterior) {
        contadorEstable++;
      } else {
        combinacionAnterior = combActual;
        contadorEstable = 0;
      }

      if (contadorEstable === UMBRAL_CONFIRMACION) {
        const item = DICCIONARIO[combActual] || { texto: "Movimiento no reconocido", hablar: false, alerta: false };
        if (combActual === "0000") {
          display.className = "current-sentence";
          display.innerText = "Esperando movimiento...";
          statusSub.className = "status-sub";
          statusSub.innerText = "Mano en reposo";
          ultimaOracion = "";
        } else if (!item.texto || !item.texto.trim()) {
          statusSub.className = "status-sub";
          statusSub.innerText = "Mano en reposo";
          ultimaOracion = "";
        } else {
          display.innerText = item.texto;
          mensajeActualMostrado = item.texto;
          statusSub.className = "status-sub";
          statusSub.innerText = "Mensaje listo";
          if (item.alerta) {
            display.className = "current-sentence sentence-alert";
            reproducirPulsoSirena();
          } else {
            display.className = "current-sentence";
          }
          if (item.hablar && item.texto !== ultimaOracion) {
            hablar(item.texto);
            agregarAlHistorial(item.texto, item.alerta ? "emergency" : "normal");
            ultimaOracion = item.texto;
          }
        }
      }
    }

    if ('speechSynthesis' in window) {
      window.speechSynthesis.onvoiceschanged = () => window.speechSynthesis.getVoices();
    }

    // Lectura secuencial: se pide el siguiente dato solo cuando llegó el anterior.
    // Con setInterval, si el ESP32 tardaba (por ejemplo al calibrar), las
    // peticiones se acumulaban y luego llegaban todas juntas.
    async function bucleLecturas() {
      const control = new AbortController();
      const temporizador = setTimeout(() => control.abort(), TIMEOUT_LECTURA_MS);
      try {
        const res = await fetch('/datos', { signal: control.signal, cache: 'no-store' });
        const datos = await res.json();
        fallosSeguidos = 0;
        actualizarEstadoConexion(true);
        procesarLecturas(datos);
      } catch (e) {
        fallosSeguidos++;
        if (fallosSeguidos >= FALLOS_PARA_DESCONEXION) actualizarEstadoConexion(false);
      } finally {
        clearTimeout(temporizador);
        setTimeout(bucleLecturas, INTERVALO_LECTURA_MS);
      }
    }
    bucleLecturas();
  </script>
</body>
</html>
)=====";

// ==========================================
// 5. FUNCIONES MPU-6050 (CALIBRACIÓN Y LECTURA)
// ==========================================
int16_t leerInt16Wire() {
  uint8_t hi = Wire.read();
  uint8_t lo = Wire.read();
  return (int16_t)((hi << 8) | lo);
}

bool leerCrudoMPU6050() {
  if (!mpuDetectado) return false;
  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x3B);
  if (Wire.endTransmission(false) != 0) return false;

  Wire.requestFrom(MPU_ADDR, (size_t)14, true);
  if (Wire.available() == 14) {
    accelX = leerInt16Wire();
    accelY = leerInt16Wire();
    accelZ = leerInt16Wire();
    leerInt16Wire();   // temperatura (no se usa)
    gyroX  = leerInt16Wire();
    gyroY  = leerInt16Wire();
    gyroZ  = leerInt16Wire();
    return true;
  }
  // Vacía el búfer si llegaron bytes incompletos.
  while (Wire.available()) Wire.read();
  return false;
}

bool calibrarPosicionInicial() {
  if (!mpuDetectado) return false;

  const int MUESTRAS = 20;
  int32_t sumAX = 0, sumAY = 0, sumAZ = 0;
  int32_t sumGX = 0, sumGY = 0, sumGZ = 0;
  int validas = 0;

  for (int i = 0; i < MUESTRAS; i++) {
    if (leerCrudoMPU6050()) {
      sumAX += accelX;
      sumAY += accelY;
      sumAZ += accelZ;
      sumGX += gyroX;
      sumGY += gyroY;
      sumGZ += gyroZ;
      validas++;
    }
    delay(20);
  }

  if (validas == 0) return false;

  baseAccelX = (float)sumAX / validas;
  baseAccelY = (float)sumAY / validas;
  baseAccelZ = (float)sumAZ / validas;
  baseMag = sqrtf(baseAccelX * baseAccelX + baseAccelY * baseAccelY + baseAccelZ * baseAccelZ);
  if (baseMag < 1000.0f) baseMag = 16384.0f;

  baseGyroX = sumGX / validas;
  baseGyroY = sumGY / validas;
  baseGyroZ = sumGZ / validas;

  prevAccelX = (int16_t)baseAccelX;
  prevAccelY = (int16_t)baseAccelY;

  manoAbajo = false;
  alertaDanoSensores = false;
  anguloDesdeInicio = 0.0f;
  contManoAbajo = 0;
  contManoArriba = 0;
  contMovBrusco = 0;
  fallosLecturaMPU = 0;
  return true;
}

void iniciarMPU6050() {
  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x6B);   // PWR_MGMT_1: despertar el sensor
  Wire.write(0x00);
  mpuDetectado = (Wire.endTransmission(true) == 0);

  if (mpuDetectado) {
    delay(100);
    calibrarPosicionInicial();
    Serial.println("MPU-6050 iniciado y posición inicial calibrada.");
  } else {
    Serial.println("Advertencia: MPU-6050 no detectado en 0x68 (se reintentará).");
  }
}

// Se llama cuando el MPU deja de responder: se libera el bloqueo para que el
// guante siga funcionando sin la protección de postura.
void marcarMPUDesconectado() {
  mpuDetectado = false;
  manoAbajo = false;
  alertaDanoSensores = false;
  anguloDesdeInicio = 0.0f;
  contManoAbajo = 0;
  contManoArriba = 0;
  contMovBrusco = 0;
  fallosLecturaMPU = 0;
  ultimoReintentoMPU = millis();
  Serial.println("Advertencia: el MPU-6050 dejó de responder. Protección de postura desactivada.");
}

void actualizarMPU6050() {
  if (!mpuDetectado) {
    if (millis() - ultimoReintentoMPU >= INTERVALO_REINTENTO_MPU_MS) {
      ultimoReintentoMPU = millis();
      iniciarMPU6050();
    }
    return;
  }

  if (!leerCrudoMPU6050()) {
    fallosLecturaMPU++;
    if (fallosLecturaMPU >= MAX_FALLOS_MPU) marcarMPUDesconectado();
    return;
  }
  fallosLecturaMPU = 0;

  int32_t gx = (int32_t)gyroX - baseGyroX;
  int32_t gy = (int32_t)gyroY - baseGyroY;
  int32_t gz = (int32_t)gyroZ - baseGyroZ;

  int32_t picoGiro = max(abs(gx), max(abs(gy), abs(gz)));
  int32_t deltaX = abs((int32_t)accelX - (int32_t)prevAccelX);
  int32_t deltaY = abs((int32_t)accelY - (int32_t)prevAccelY);
  int32_t movLateralFrontal = deltaX + deltaY;

  prevAccelX = accelX;
  prevAccelY = accelY;

  if (movLateralFrontal > UMBRAL_MOV_BRUSCO || picoGiro > UMBRAL_GIRO_BRUSCO) {
    contMovBrusco++;
    if (contMovBrusco >= 2) {
      alertaDanoSensores = true;
      tiempoAlertaDano = millis();
    }
  } else {
    contMovBrusco = 0;
    if (alertaDanoSensores && (millis() - tiempoAlertaDano >= DURACION_ALERTA_MS)) {
      alertaDanoSensores = false;
    }
  }

  float magActual = sqrtf((float)accelX * accelX + (float)accelY * accelY + (float)accelZ * accelZ);
  if (magActual > 2000.0f && picoGiro < 9000) {
    float dot = (float)accelX * baseAccelX + (float)accelY * baseAccelY + (float)accelZ * baseAccelZ;
    float cosAng = dot / (magActual * baseMag);
    cosAng = constrain(cosAng, -1.0f, 1.0f);
    anguloDesdeInicio = acosf(cosAng) * 180.0f / PI;

    if (!manoAbajo) {
      if (anguloDesdeInicio > UMBRAL_BLOQUEO_GRADOS) {
        contManoAbajo++;
        if (contManoAbajo >= 3) {
          manoAbajo = true;
          contManoAbajo = 0;
        }
      } else {
        contManoAbajo = 0;
      }
    } else {
      if (anguloDesdeInicio < UMBRAL_DESBLOQUEO_GRADOS) {
        contManoArriba++;
        if (contManoArriba >= 3) {
          manoAbajo = false;
          contManoArriba = 0;
        }
      } else {
        contManoArriba = 0;
      }
    }
  }
}

// ==========================================
// 6. LECTURA DEL FLEX
// ==========================================
int leerFlexCrudo(int muestras) {
  long suma = 0;
  for (int i = 0; i < muestras; i++) {
    suma += analogRead(PIN_FLEX_INDICE);
  }
  return suma / muestras;
}

// Guarda la lectura actual como reposo. El dedo índice debe estar estirado.
void calibrarFlex() {
  flexReposo = leerFlexCrudo(32);
  flexRango = RANGO_MIN_FLEX;
  flexModoActual = 0;
  Serial.printf("Flex calibrado: reposo = %d\n", flexReposo);
}

int leerFlexPorcentaje() {
  flexCrudo = leerFlexCrudo(MUESTRAS_FLEX);
  if (flexReposo < 0) calibrarFlex();
  int desvio = abs(flexCrudo - flexReposo);
  if (desvio > flexRango) flexRango = desvio;   // aprende la flexión máxima
  return constrain((long)desvio * 100 / flexRango, 0, 100);
}

// Modo del flex con histéresis: sube de modo al superar el umbral + margen y
// baja al quedar por debajo del umbral − margen.
int calcularFlexModo(int pct) {
  switch (flexModoActual) {
    case 0:
      if (pct > UMBRAL_FLEX_ALTO + HISTERESIS_FLEX)        flexModoActual = 2;
      else if (pct >= UMBRAL_FLEX_MEDIO + HISTERESIS_FLEX) flexModoActual = 1;
      break;
    case 1:
      if (pct > UMBRAL_FLEX_ALTO + HISTERESIS_FLEX)        flexModoActual = 2;
      else if (pct < UMBRAL_FLEX_MEDIO - HISTERESIS_FLEX)  flexModoActual = 0;
      break;
    default:
      if (pct < UMBRAL_FLEX_MEDIO - HISTERESIS_FLEX)       flexModoActual = 0;
      else if (pct < UMBRAL_FLEX_ALTO - HISTERESIS_FLEX)   flexModoActual = 1;
      break;
  }
  return flexModoActual;
}

// ==========================================
// 7. SERVIDOR WEB
// ==========================================
void handleRoot() {
  // send_P envía la página directamente desde la memoria flash, sin copiar
  // los ~40 KB del HTML a la RAM en cada carga.
  server.send_P(200, "text/html", PAGINA_HTML, sizeof(PAGINA_HTML) - 1);
}

void handleCalibrar() {
  calibrarFlex();
  bool ok = calibrarPosicionInicial();
  server.send(200, "application/json", ok ? "{\"ok\":true}" : "{\"ok\":false}");
}

void handleNoEncontrado() {
  server.send(404, "text/plain", "No encontrado");
}

void handleDatos() {
  int valPulgar  = 0;
  int valIndice  = 0;
  int valMedio   = 0;
  int valAnular  = 0;
  int valMenique = 0;
  int flexModo   = 0;

  if (!manoAbajo) {
    bool pulgarAlarma     = (digitalRead(PIN_TILT_PULGAR)  == ESTADO_PULGAR_ACTIVO);
    bool medioInclinado   = (digitalRead(PIN_TILT_MEDIO)   == ESTADO_MEDIO_ACTIVO);
    bool anularInclinado  = (digitalRead(PIN_TILT_ANULAR)  == ESTADO_ANULAR_ACTIVO);
    bool meniqueInclinado = (digitalRead(PIN_TILT_MENIQUE) == ESTADO_MENIQUE_ACTIVO);

    valPulgar  = pulgarAlarma     ? 100 : 0;
    valMedio   = medioInclinado   ? 100 : 0;
    valAnular  = anularInclinado  ? 100 : 0;
    valMenique = meniqueInclinado ? 100 : 0;

    valIndice = leerFlexPorcentaje();
    flexModo  = calcularFlexModo(valIndice);
  } else {
    flexModoActual = 0;
  }

  // JSON en un búfer fijo: evita crear muchos String en cada petición
  // (con 4 lecturas por segundo eso fragmenta la memoria del ESP32).
  char json[400];
  snprintf(json, sizeof(json),
    "{\"pulgar\":%d,\"indice\":%d,\"flexModo\":%d,\"medio\":%d,\"anular\":%d,\"menique\":%d,"
    "\"accelX\":%d,\"accelY\":%d,\"accelZ\":%d,\"gyroX\":%d,\"gyroY\":%d,\"gyroZ\":%d,"
    "\"angulo\":%.1f,\"manoAbajo\":%s,\"alertaDano\":%s,\"mpuOk\":%s,\"flexCrudo\":%d}",
    valPulgar, valIndice, flexModo, valMedio, valAnular, valMenique,
    accelX, accelY, accelZ, gyroX, gyroY, gyroZ,
    anguloDesdeInicio,
    manoAbajo ? "true" : "false",
    alertaDanoSensores ? "true" : "false",
    mpuDetectado ? "true" : "false",
    flexCrudo);

  server.send(200, "application/json", json);
}

void setup() {
  Serial.begin(115200);

  pinMode(PIN_TILT_PULGAR,  INPUT_PULLUP);
  pinMode(PIN_TILT_MEDIO,   INPUT_PULLUP);
  pinMode(PIN_TILT_ANULAR,  INPUT_PULLUP);
  pinMode(PIN_TILT_MENIQUE, INPUT_PULLUP);
  pinMode(PIN_FLEX_INDICE,  INPUT);
  analogSetPinAttenuation(PIN_FLEX_INDICE, ADC_11db);   // rango completo 0–3,3 V
  delay(200);
  calibrarFlex();   // enciende el guante con el índice estirado

  Wire.begin(PIN_SDA_MPU, PIN_SCL_MPU);
  iniciarMPU6050();

  WiFi.softAP(ssid_AP, password_AP);
  Serial.print("Punto de acceso listo. Abre http://");
  Serial.println(WiFi.softAPIP());

  server.on("/", handleRoot);
  server.on("/datos", handleDatos);
  server.on("/calibrar", handleCalibrar);
  server.onNotFound(handleNoEncontrado);
  server.begin();
}

void loop() {
  server.handleClient();

  unsigned long ahora = millis();
  if (ahora - ultimaLecturaMPU >= INTERVALO_MPU_MS) {
    ultimaLecturaMPU = ahora;
    actualizarMPU6050();
  }

  // Diagnóstico por el Monitor Serie (115200): sirve para ver si el flex
  // cambia al doblar el índice.
  static unsigned long ultimoLogFlex = 0;
  if (ahora - ultimoLogFlex >= 1000) {
    ultimoLogFlex = ahora;
    Serial.printf("Flex: crudo=%d reposo=%d rango=%d -> %d%%\n",
                  leerFlexCrudo(MUESTRAS_FLEX), flexReposo, flexRango, leerFlexPorcentaje());
  }
}
