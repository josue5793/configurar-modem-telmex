# Configurar Módem Telmex

App Android para administrar el módem Telmex (Nokia G-1425G-A) y la red
local: salud de la fibra, dispositivos conectados, WiFi y mantenimiento
por fases. Antes se llamó Navaja Suiza; Josué la renombró el 26-dic-2026
y el repo es `josue5793/configurar-modem-telmex`.

Documentación: `documentacion/mapa-interfaz-modem.md` (mapa completo del
panel), `documentacion/diseno-app.md`, `documentacion/pantallas-y-decisiones.md`
(bienvenida, logo y nombre) y `documentacion/login-cifrado-0-1-3.md` y `documentacion/fase-2-lectura-0-2-0.md`.

## 0.2.0 — Fase 2 lectura

Login cifrado confirmado en casa de Josué (299 + X-SID). Tablero con
fibra Rx/Tx, WAN, WiFi/VoIP, SSID y equipo; dispositivos por banda;
caché cifrada con fecha; ruta `lan_status.cgi?lan` corregida. Corrección
de la captura 0.1.3: 299 + X-SID transiciona al tablero sin rechazo
pegado ni botones duplicados. Sin escrituras al módem todavía.
Detalle en `documentacion/fase-2-lectura-0-2-0.md`.

## 0.1.3 — login cifrado exacto
Replica el cifrado del panel según el diagnóstico de Josué (AES-CBC +
RSA PKCS#1 v1.5 hacia `/login.cgi`, éxito 299 + X-SID), un solo intento
por toque. Logo elegido por Josué y bienvenida aprobada. Actualizador:
descarga sola en segundo plano desde Releases de este repo y avisa para
instalar con un toque. Confirmado en su WiFi el 26-dic-2026.

## Fase 1 (solo lectura)

Perfil «Casa» para Nokia G-1425G-A (Infinitum/Telmex): tablero de salud con
semáforo de fibra, dispositivos por banda, historial local y modo demostración.
La app no modifica nada en el módem. Plan completo en `docs/plan-fase-1.md`.

La 0.1.1 corrige el login contra el panel real (formulario
`javascript:submit();`, campos `name`/`pswd`, análisis de los scripts de la
página y rutas CGI del firmware) y agrega el actualizador: al abrir y con el
botón «Buscar actualización» consulta el último Release de este repo público,
avisa si hay versión nueva y, solo con confirmación del usuario, descarga el
APK, verifica tamaño/hash y abre el instalador de Android.

## Compilar

Requisitos: JDK 17, Kotlin compiler y Android SDK 34 en `~/workspace/.tools`.
`./build.sh` corre las pruebas de parseo y genera `build/Configurar-Modem-Telmex-0.2.0.apk`
(firma de desarrollo para el primer lanzamiento).

## Seguridad

Las credenciales del módem se guardan cifradas con el almacén seguro de
Android y nunca salen del teléfono. Bloqueo opcional con PIN.

La 0.1.2 es de diagnóstico: el panel cifra el login con
`crypto_page.encrypt_post_data(pubkey, postdata)` (RSA/JSEncrypt + SJCL,
con csrf_token, nonce, enckey y enciv), así que los intentos en plano/MD5
no pueden funcionar. Cuando el login falla, «Copiar diagnóstico para Lalo»
incluye el `crypto_page.js` completo, la definición de `pubkey` (clave
pública) y `submit()` completo sanitizado, sin contraseñas ni tokens, para
implementar el protocolo exacto en la siguiente versión. Si se detecta
login cifrado, la app ya no intenta claves en plano ni MD5.
