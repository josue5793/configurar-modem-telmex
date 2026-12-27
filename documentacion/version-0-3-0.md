# Configurar Módem Telmex 0.3.0 — huella, dashboard y reinicio

Pedido de Josué el 26-dic-2026 antes de construir, sobre el avance local
pausado de la 0.2.1. Rama `feature/version-0-3-0-huella-dashboard-reinicio`
sobre `feature/fase-2-lectura-0-2-0`. Issues #8 (lectura) y #12
(mantenimiento). Sin secretos ni datos sensibles.

## 1. Login con huella

- Huella del teléfono como desbloqueo principal tras el primer ingreso,
  con `BiometricPrompt` de plataforma (sin dependencias nuevas) y
  permiso `USE_BIOMETRIC`.
- PIN existente y clave del módem quedan de respaldo en la pantalla de
  bloqueo. Interruptor «Entrar con huella» en Ajustes; al activarlo se
  pide la huella una vez para confirmar. Si el teléfono no tiene huella
  registrada, la app lo dice y no activa nada.
- Las credenciales del módem siguen cifradas con Android Keystore.

## 2. Dashboard organizado

Tarjetas por sección: Resumen (semáforo e Internet), Fibra óptica
(RX/TX, temperatura, errores), Internet/WAN (estado, PPPoE, IP, gateway,
DNS), WiFi (2.4 y 5 GHz, VoIP), Equipo (modelo, firmware, total del
panel) y Dispositivos por banda con conteo. Acceso al módem, Ajustes,
Mantenimiento e Historial quedan como secciones propias debajo.

Incluye lo pausado de la 0.2.1: progreso por pasos con segundos,
timeouts cortos, lectura en paralelo de CGI esenciales, vía rápida sin
descargar scripts de login, caché inmediata con fecha, Cancelar y
Reintentar, parser tolerante (literales JS, respaldo dBm, validación de
campos cruzados) y diagnóstico de estructura sanitizado por CGI
(etiquetas y variables JS, sin IP/MAC/SSID/valores).

Contexto: en casa de Josué el login cifrado respondió 299 + X-SID y las
6 páginas útiles 200, pero el tablero salió «sin dato» porque el parser
no coincidía con el HTML real. Esta versión lo tolera mejor y, si un
campo sigue vacío, el diagnóstico de estructura permite afinarlo con
evidencia sin datos sensibles.

## 3. Reinicio del módem (Mantenimiento, sección 11)

Prioridad pedida por Josué. Botón «Reiniciar el módem» con confirmación
reforzada en dos pasos que explica el corte de Internet/WiFi por unos
minutos y que no se borra configuración.

Flujo: sesión cifrada → GET `reboot.cgi` autenticado → captura del
formulario real (destino, método y campos tal cual, `Parser.
formularioReinicio`) → un solo envío → espera con progreso hasta 4
minutos verificando que el panel vuelve a responder. Si el formulario
no se reconoce, no se envía nada y el diagnóstico trae la estructura
sanitizada de la página.

Riesgo: es la primera escritura al módem. El formulario se captura en
vivo, pero **no se probó contra el módem real desde el entorno de
construcción**; en pruebas locales solo se verificó el parseo del
formulario con fixture, sin ejecutar reinicio alguno. La prueba real es
de Josué en su teléfono, con su toque y confirmación. Si el panel no
vuelve en 4 minutos, la app pide revisar luces/WiFi y no reenviar a
ciegas.

## Pruebas

`./build.sh`: 90 pruebas locales OK (parser, login cifrado, tablero,
dispositivos, caché, formulario de reinicio y estructura), APK firmado
v2/v3 con la misma firma de desarrollo (instala encima de 0.2.0),
actualizador desde Releases del repo `configurar-modem-telmex`.

Pendiente de Josué en su WiFi: activar huella y reabrir la app, ver el
dashboard con datos reales y, solo si lo decide, probar el reinicio.
