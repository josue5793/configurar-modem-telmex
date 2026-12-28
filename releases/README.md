# Releases

Configurar Módem Telmex 0.5.3 — pendiente de firma original:
diagnóstico de reinicio separado, X-SID reenviado y captura
sanitizada de reboot.cgi. `versionCode=19`, 214 pruebas OK. APK
local compilada con certificado distinto por no estar el keystore
original en este entorno; no publicar hasta firmar con la llave
original. Detalle en `documentacion/version-0-5-3-reinicio-xsid.md`.

Configurar Módem Telmex 0.5.2 — diagnóstico de la respuesta del
reinicio: la 0.5.1 devolvió HTTP 200 con 113 bytes, sin `msg`, y el
módem no se reinició. Envío como AJAX jQuery (`X-Requested-With`,
`Accept`, `Referer` de `reboot.cgi`, `Origin`, Content-Type de
formulario), un solo envío tras confirmación en dos pasos, y
respuesta capturada sanitizada en el diagnóstico (claves, valores
cortos seguros, extracto redactado, cabeceras relevantes y
Content-Type enviado/recibido). `versionCode=18`. Detalle en
`documentacion/version-0-5-2-diagnostico-reinicio.md`.


Configurar Módem Telmex 0.5.1 — reinicio exacto: `reboot.cgi` sin
formulario, botón `do_reboot`, `POST /reboot.cgi?reboot` con cuerpo
`data` una sola vez tras confirmación en dos pasos, parseo de
`msg` (`qtnupgrading` = esperar 2 min), verificación de caída y
regreso del panel. `versionCode=17`. Detalle en
`documentacion/version-0-5-1-reinicio-exacto.md`.

Configurar Módem Telmex 0.5.0 — sección 3 Dispositivos/WiFi +
reinicio en Mantenimiento: parser exacto de `device_cfg` (la lista
real; `devicelist` era una expresión vacía), activos por `Active`,
banda por `InterfaceType` con «Sin banda» sin inventar, SSID 2.4/5
desde `wlan_ssid` y pantalla propia de dispositivos. Reinicio solo
con confirmación reforzada en dos pasos de Josué, formulario de
`reboot.cgi` enviado una sola vez y verificación de que el panel
vuelve; primera escritura, no probada contra el módem real desde el
entorno de Lalo. `versionCode=16`. Detalle en
`documentacion/version-0-5-0-dispositivos-wifi-reinicio.md`.
El APK también se publica en GitHub Releases como latest.
Misma firma de desarrollo: se instala encima.
