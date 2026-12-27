# Releases

Configurar Módem Telmex 0.3.3 — los valores viven en variables JS:
fibra desde `gpon_status`/`rxsignal`/`txsignal`/`rxPowLow`/`rxPowUp`
y WAN desde `wan_conns`/`uplink_status`, porque el HTML crudo no trae
las etiquetas en español (las pinta `translate.js`). Sin inventar
valores si el formato no se reconoce; diagnóstico con nombre:tipo de
las variables clave.
El APK también se publica en GitHub Releases como latest.
Misma firma de desarrollo que 0.1.x–0.3.2: se instala encima.
Detalle en `documentacion/version-0-3-3-variables-js.md`.
