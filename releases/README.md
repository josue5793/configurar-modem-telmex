# Releases

Configurar Módem Telmex 0.5.3 — reinicio integrado (X-SID +
diagnóstico separado de Richard y jar de cookies tal cual),
firmada con el keystore original, certificado SHA-256
`e56ad33ae4ce83287907c10b237564eead1aee954587eb49194511445a01960e`,
firma v2/v3, `versionCode=19`, `versionName=0.5.3`, 222 pruebas
OK, APK SHA-256 `504731924e67e50a705cfd797f6ae7e54dcd48a0420d5d0fcafa4e4c9ab820fb`. Pendiente de publicar en GitHub Release
v0.5.3 y como binario en esta carpeta; prueba real de Josué
instalando encima de 0.5.2. Detalle en
`documentacion/version-0-5-3-reinicio-xsid.md` y
`documentacion/version-0-5-3-cookie-sesion.md`.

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
