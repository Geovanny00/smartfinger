# Cómo probar SmartFinger

## 1. Instalar la app en el teléfono

1. En el teléfono, activa las **Opciones de desarrollador** (Ajustes → Acerca del teléfono → toca 7 veces «Número de compilación») y dentro activa **Depuración USB**.
2. Conecta el teléfono a la PC por USB y acepta el aviso «¿Permitir depuración USB?».
3. En Android Studio elige el teléfono en la lista de dispositivos y pulsa **Run ▶**.

La app queda instalada; ya no hace falta el cable para usarla.

## 2. Probar sin el guante (simulador)

`tools/simulador_guante.py` imita al ESP32: responde igual que el guante y trae un panel para «mover» los dedos.

1. La PC y el teléfono deben estar en la **misma red Wi-Fi** (la de la casa o la universidad).
2. En la PC, desde la carpeta del proyecto:

   ```powershell
   python tools/simulador_guante.py
   ```

   Muestra algo como `En la app (misma red Wi-Fi), IP del guante: 192.168.1.50:8080`.
3. Si Windows pregunta por el **Firewall**, permite el acceso en **redes privadas**.
4. En la app toca el indicador de conexión (arriba, con ⚙) y escribe esa IP con el puerto, por ejemplo `192.168.1.50:8080`.
5. Abre el panel en el navegador de la PC: `http://localhost:8080/panel` (o desde otro teléfono con `http://192.168.1.50:8080/panel`).
6. Toca los dedos del panel y mira cómo responde la app. La página web del ESP32 también se puede ver en `http://localhost:8080/`.

Con el emulador de Android Studio la IP es `10.0.2.2:8080`.

**Al terminar con el simulador**, vuelve a poner la IP `192.168.4.1` en la app para usar el guante real.

## 3. Probar con el guante

1. Sube el sketch `firmware/smartfinger/smartfinger.ino` al ESP32 con el Arduino IDE.
2. Enciende el guante con la **mano cómoda y el índice estirado** (así se calibra el flex).
3. En el teléfono, conéctate al Wi-Fi **SmartFinger_Hub** (clave `12345678`). Si avisa que no hay Internet, elige **Mantener conexión**.
4. En la app la IP debe ser `192.168.4.1`. El indicador superior debe ponerse en verde: «Conectado».
5. Toca **🎯 Fijar Posición Inicial** con la mano en la posición de uso.

Si algo falla, abre el **Monitor Serie** del Arduino IDE (115200 baudios): muestra si el MPU-6050 respondió y cada segundo la lectura del flex.

## 4. Lista de pruebas

Marca cada punto con el guante puesto. Entre paréntesis, cómo hacerlo con el simulador.

**Conexión**
- [ ] La app muestra «Conectado» y «GUANTE SMARTFINGER CONECTADO».
- [ ] Al apagar el guante, en unos 2 s aparece «GUANTE DESCONECTADO» y una nota en el historial. *(Panel: «Desconectar guante».)*
- [ ] Al volver a encenderlo, aparece «Conexión con el guante recuperada».

**Dedos y frases**
- [ ] En reposo, los cinco dedos dicen REPOSO / EN ESPERA y «0 de 5 doblados».
- [ ] Cada dedo se marca al doblarlo y se desmarca al estirarlo (si alguno sale al revés, cambiar su `ESTADO_..._ACTIVO` en el sketch).
- [ ] Al mantener un gesto ~1 s, la frase aparece y se escucha. *(Panel: «Frases rápidas».)*
- [ ] Mantener el mismo gesto no repite la frase.
- [ ] «Repetir mensaje» vuelve a decir la última frase.
- [ ] Una frase de alerta (dolor, respirar, llamar a familiar) suena con sirena corta y se ve en rojo.

**Índice (flex)**
- [ ] Doblar un poco el índice → «Sí, estoy de acuerdo».
- [ ] Doblarlo del todo → «No, no estoy de acuerdo».
- [ ] La gráfica del flex sube y baja con el dedo; la «Lectura cruda» cambia al doblarlo.

**Emergencia (pulgar)**
- [ ] Doblar el pulgar ~0,5 s → alarma, pantalla roja y vibración.
- [ ] Estirar el pulgar apaga la alarma (también con el índice doblado).
- [ ] «Silenciar alarma» la apaga y no vuelve a sonar hasta soltar y doblar otra vez el pulgar.
- [ ] Doblar los cuatro dedos (sin el pulgar) dice «Por favor, necesito alimentarme.».

**Postura (MPU-6050)**
- [ ] Bajar la mano (> 50°) bloquea los dedos: «Sensores bloqueados». *(Panel: ángulo > 50°.)*
- [ ] Al subirla (< 38°) vuelve a «Sensores listos».
- [ ] Mover la mano bruscamente muestra el aviso ámbar y un pitido, como mucho cada 6 s. *(Panel: «Movimiento brusco».)*
- [ ] «Fijar Posición Inicial» muestra «✅ Posición Guardada». Sin el sensor conectado muestra «⚠️ Sin sensor de postura». *(Panel: «Sin sensor de postura».)*

**App**
- [ ] La primera vez se ve la bienvenida y la guía; el botón «?» la vuelve a abrir.
- [ ] La pantalla no se apaga mientras la app está abierta.
- [ ] Con «Voz Alta: OFF» no habla, pero la alarma sí suena.
