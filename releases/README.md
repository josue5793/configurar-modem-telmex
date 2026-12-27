# Releases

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
