# 0.5.3 — Reinicio: diagnóstico separado, X-SID y captura de reboot.cgi

Fecha: 27 dic 2026. Aprobada por Josué 23:37 CST. versionCode 19.

## Causa
Josué probó 0.5.2: login 299+X-SID y lecturas OK, reinicio falló y el
diagnóstico copiado no traía el POST de reinicio. Había un solo slot
`cache_diagnostico`: la lectura fresca posterior sobrescribía el
diagnóstico del reinicio. Además la app no reenviaba el `X-SID` del
login como cabecera en peticiones siguientes (solo cookies), y no
capturaba estructura/scripts/AJAX de `reboot.cgi`.

## Cambios
- Slots separados cifrados `cache_diagnostico_lectura` y
  `cache_diagnostico_reinicio`; legado `cache_diagnostico` solo como
  respaldo de lectura. Botón en Mantenimiento: «Copiar diagnóstico de
  reinicio para Lalo». Una lectura ya no pisa el reinicio.
- `X-SID` capturado en login/respuestas y reenviado como cabecera en
  GET/POST siguientes, incluido `POST /reboot.cgi?reboot`.
- Diagnóstico sanitizado de `reboot.cgi`: scripts externos, marcas
  pubkey/session_id/csrf/nonce/crypto_page/ajaxSetup/
  encrypt_post_data/do_reboot/qtnupgrading, fragmento AJAX redactado,
  estructura de vars, nombres de cookies y X-SID presente/ausente.
  Sin contraseñas, tokens, serie, MAC, IP ni SSID. Redacción reforzada
  para valores entre comillas de session_id/csrf/token.
- Restaurado al repo lo que faltaba para compilar: `ApkProvider.kt`,
  iconos mipmap, logo y `res/values/themes.xml` (desde APK 0.5.2).
- Versión 0.5.3 / code 19 en Actualizacion y build.sh.

## Archivos
MainActivity.kt, NokiaAdapter.kt, Parser.kt, Actualizacion.kt,
ApkProvider.kt (nuevo), build.sh, test/ParserTest.kt, res/*,
README.md, CHANGELOG.md, releases/README.md, este documento.

## Pruebas
214 pruebas locales OK («TODAS LAS PRUEBAS PASARON»), incluidas
0.5.3 página reinicio estructura/scripts/AJAX, sin secretos y
comparación de versión. APK compilada y verificada v2/v3,
versionCode 19, SHA-256
df09671b7dbf6d8efaf1f6abb45765daf72ff5552839fd1c75891a08b1a1b852.

## Firma / release — bloqueo
El keystore anterior no está en este entorno ni en el repo. La APK
local 0.5.3 quedó firmada con certificado nuevo
(f6050624…), distinto al de 0.5.2 (e56ad33a…): NO se instala encima
y no se publicó como update para no romper la actualización.
Falta firmar con el keystore original (entorno de Lalo) y entonces
publicar GitHub Release v0.5.3 + APK en releases/.

## Prueba pendiente de Josué
Con APK firmada con la llave original: instalar encima, Mantenimiento
→ Reiniciar (dos confirmaciones) → si no reinicia, «Copiar
diagnóstico de reinicio» y pegarlo; debe traer POST /reboot.cgi?reboot,
respuesta, cabeceras, scripts/marcas y X-SID reenviado.

## Integración 0.5.3 (28-dic-2026, aprobada por Josué)

Se integraron ambas correcciones en una sola 0.5.3 sobre la rama
`feature/version-0-5-3-reinicio-xsid` (`7ecf49b` de Richard):
X-SID reenviado, diagnóstico de reinicio separado y captura de
`reboot.cgi`, más el jar de cookies `SesionCookies` tal cual.
Compilada y firmada en el entorno de Lalo con el keystore
original: certificado SHA-256
`e56ad33ae4ce83287907c10b237564eead1aee954587eb49194511445a01960e`
(el mismo de la 0.5.2), firma v2/v3, `versionCode=19`,
`versionName=0.5.3` verificados en el binario, **222 pruebas
locales OK** (`./build.sh`), APK SHA-256 `504731924e67e50a705cfd797f6ae7e54dcd48a0420d5d0fcafa4e4c9ab820fb`.
Pendiente: Release v0.5.3 + APK en `releases/` y prueba real de
Josué instalando encima de 0.5.2 y reiniciando desde
Mantenimiento. — Lalo, Developer
