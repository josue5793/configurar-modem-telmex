# 0.5.2 — Diagnóstico de la respuesta del reinicio

## Hallazgo

Josué probó el reinicio exacto de la 0.5.1 en su módem real:

- Login cifrado correcto: `POST /login.cgi` → 299 + X-SID.
- `GET /reboot.cgi` → 200 y mecanismo exacto reconocido.
- `POST /reboot.cgi?reboot` con cuerpo `data` → **HTTP 200,
  113 bytes, sin `msg`**.
- El panel nunca dejó de responder en 60 s y Josué confirmó:
  **el módem no se reinició**.

Sin ver esos 113 bytes no se sabe si el módem contestó un error,
una página de sesión expirada o un JSON con otra clave. La 0.5.1
solo registraba código y `msg`; la respuesta se perdía.

## Corrección 0.5.2

- **Captura sanitizada de la respuesta** en el diagnóstico
  (`Parser.diagnosticoRespuestaReinicio`): código, bytes, `msg`,
  Content-Type recibido, claves con valores cortos no sensibles,
  extracto redactado (máx. 600 caracteres) y cabeceras relevantes
  (Content-Type, Content-Length, Server, caché, Location sin IP,
  X-SID solo presente/ausente, nombres de cookies y nombres de
  las demás cabeceras). Nunca salen contraseñas, tokens, nonce,
  serie, MAC, IP, SSID, nombres de host/usuario ni valores largos.
- **Envío como AJAX jQuery**, igual que `$.ajax` en el navegador:
  `X-Requested-With: XMLHttpRequest`, `Accept: */*`,
  `Referer` de `/reboot.cgi` (la 0.5.1 mandaba la raíz),
  `Origin` del módem y
  `Content-Type: application/x-www-form-urlencoded`.
  Cuerpo `data`, **un solo envío** tras la confirmación reforzada
  en dos pasos de Josué.
- Si la respuesta viniera cifrada como el resto del panel, se
  descifra con la clave de sesión antes de parsear `msg` y de
  diagnosticarla (también JSON, no solo HTML).
- Se conserva la verificación de caída y regreso del panel y el
  aviso `qtnupgrading` de esperar 2 minutos.

## Pruebas

`./build.sh` — pruebas locales sin ejecutar ningún reinicio real:
respuesta JSON con claves seguras visibles y secretos redactados
(token, serie, IP, MAC, SSID, cookie, X-SID, valor largo),
cabeceras relevantes, respuesta HTML sin `msg` visible sanitizada
y comparación de versión 0.5.2 sobre 0.5.1.

## Riesgo

Sigue siendo la primera escritura real y no está probada contra
el módem desde el entorno de Lalo. La prueba es de Josué, en su
casa y cuando él decida: si el módem acepta, el Internet se corta
unos minutos; si no, el diagnóstico completo dirá qué contestó
en esos 113 bytes y afinamos exacto, sin reenviar a ciegas.
Alcance: solo Nokia G-1425G-A; otros modelos, por adaptadores
con su evidencia.

— Lalo, Developer
