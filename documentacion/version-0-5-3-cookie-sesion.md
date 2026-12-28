# 0.5.3 — Cookie de sesión del reinicio

## Hallazgo

Josué probó el reinicio de la 0.5.2 en su módem real
(27-dic-2026, 00:19):

- Login cifrado correcto: `POST /login.cgi` → 299 + X-SID.
- `GET /reboot.cgi` → 200 y mecanismo exacto reconocido.
- `POST /reboot.cgi?reboot` como AJAX jQuery → **HTTP 200,
  113 bytes**, `Content-Type: text/html`, sin `msg`.
- Extracto sanitizado de la respuesta:

  ```html
  <script>var Errorinfo ="Bad request for invalid parameter in the coookie.";window.location.replace('/');</script>
  ```

- Cabeceras: `Set-Cookie` con nombre `sid`, X-SID presente.
- El panel nunca dejó de responder en 60 s: **el módem no se
  reinició**.

El módem no rechazó la ruta, el cuerpo ni las cabeceras AJAX:
rechazó un **parámetro de cookie**. La lectura de páginas sí
funcionaba con las mismas cookies, pero la escritura del
reinicio valida la sesión de forma más estricta.

## Causa probable

El manejo anterior usaba `CookieManager` de Java con
`HttpCookie.parse(setCookie).first()` por cabecera:

- **Re-interpreta el valor**: comillas y codificación pueden
  salir distintos a como el panel los puso; un valor alterado
  es un parámetro inválido para el firmware.
- **Pierde cookies combinadas**: si una cabecera `Set-Cookie`
  trae varias cookies, `.first()` descarta las demás (el panel
  usa `lang`, `sid`, `isAdminLoggedIn`, `lsid`).
- **Puede duplicar el nombre**: el almacén puede conservar el
  `sid` de una sesión anterior junto al nuevo y la cabecera
  `Cookie` salía con dos `sid`, justo lo que un validador
  estricto marca inválido.

## Corrección 0.5.3

Jar propio (`SesionCookies.kt`), sin `CookieManager`:

- Cada par `nombre=valor` se conserva **exacto** como llegó en
  `Set-Cookie`: sin re-codificar, sin quitar comillas, con los
  `=` del valor intactos.
- **Orden de llegada** conservado, como el navegador.
- **Una sola entrada por nombre**: la cookie nueva reemplaza a
  la de la sesión anterior; nunca salen dos `sid`.
- Cookies combinadas en una cabecera se separan todas, sin
  romper el `Expires` (que también lleva coma).
- Las que el panel expira (valor vacío, `Max-Age<=0`, `Expires`
  en el pasado) se borran del jar.
- El jar se **limpia al empezar** cada lectura y cada reinicio,
  y antes de reautenticar: no se mandan cookies viejas de
  sesiones anteriores. Dentro de la sesión se conservan todas
  las del `GET /` y del `POST /login.cgi` tal cual
  (`lang`, `sid`, `isAdminLoggedIn`, `lsid` si el panel las
  pone).
- **Diagnóstico de cookies**: en cada POST (login y reinicio)
  se registran nombres y longitudes enviadas, recibidas y del
  jar; en los GET, las recibidas cuando el panel pone alguna.
  **Nunca valores.**
- El reinicio sigue siendo **un solo envío** tras la
  confirmación reforzada en dos pasos de Josué, con la misma
  verificación de caída y regreso del panel y el aviso
  `qtnupgrading`.

## Pruebas

`./build.sh` — pruebas locales del jar sin ejecutar ningún
reinicio real: valor exacto con `=` y con comillas, cookies
combinadas en una cabecera, `sid` nuevo que reemplaza al viejo
sin duplicar, `Expires` futuro con coma que no rompe ni expira,
cookie expirada que se borra, resumen solo con nombres y
longitudes, jar limpio que no manda nada y comparación de
versión 0.5.3 sobre 0.5.2.

## Riesgo

Sigue siendo la primera escritura real y no está probada contra
el módem desde el entorno de Lalo. La prueba es de Josué, en su
casa y cuando él decida: si el módem acepta, el Internet se
corta unos minutos; si vuelve a rechazar, el diagnóstico dirá
qué cookies (nombres y longitudes) se enviaron y recibieron en
cada paso y afinamos exacto, sin reenviar a ciegas.
Alcance: solo Nokia G-1425G-A; otros modelos, por adaptadores
con su evidencia.

— Lalo, Developer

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
