# 0.5.1 — Reinicio exacto (evidencia de consola)

## Hallazgo

Josué probó el reinicio de la 0.5.0 y el módem **no se reinició**:
la app buscaba un formulario en `reboot.cgi` y no lo reconoció, así
que no envió nada (comportamiento seguro, pero sin reinicio).

Con el método de consola (solo lectura) Josué aportó la evidencia:

- `reboot.cgi` **no tiene formularios** (`document.forms.length = 0`).
- El botón es `INPUT#do_reboot.buttonX` «Reiniciar», sin `onclick`.
- El listener jQuery hace `window.confirm(...)` y luego
  `$.ajax({type:'POST', url:self.location.pathname+"?reboot",
  data:'data'})`.
- La respuesta es JSON con `data.msg`. Si `msg == "qtnupgrading"`,
  la placa WiFi QTN se está actualizando y el panel pide esperar
  2 minutos. En caso normal, `msg` es `"done reboot"`.

## Corrección 0.5.1

- `Parser.reinicioExacto(html)`: reconoce el mecanismo solo si la
  página trae las tres marcas (`do_reboot`, `?reboot`/`pathname`,
  `qtnupgrading`). Sin marcas, no se envía nada.
- Envío exacto, una sola vez y tras la confirmación reforzada en
  dos pasos de Josué: `POST /reboot.cgi?reboot` con cuerpo `data`,
  con la sesión autenticada (login cifrado 299 + X-SID).
- `Parser.msgReinicio(respuesta)`: parsea `msg` del JSON.
  `qtnupgrading` se reporta como aviso de esperar 2 minutos, sin
  verificar caída ni reenviar.
- Tras el envío se verifica que el panel **cae y vuelve** (sondeo
  cada 5 s, hasta 4 min); si nunca cae en 60 s se reporta incierto
  y no se reenvía a ciegas.
- Diagnóstico sanitizado del intento: pasos, códigos HTTP y `msg`;
  nunca credenciales, tokens ni valores sensibles.
- Respaldo conservado: si un firmware futuro trajera formulario, se
  captura y envía como en la 0.5.0.

## Pruebas

`./build.sh` — pruebas locales con fixture del script real
(sanitizado), sin ejecutar ningún reinicio real: reconocimiento
exacto, rechazo sin marcas, parseo de `msg` (`done reboot`,
`qtnupgrading`, sin JSON) y diagnóstico sanitizado.

## Riesgo

Primera escritura real contra el módem: no probada desde el entorno
de Lalo. La prueba es de Josué, en su casa y cuando él decida,
sabiendo que el Internet se corta unos minutos. Alcance: solo
Nokia G-1425G-A; otros modelos, por adaptadores con su evidencia.

— Lalo, Developer
