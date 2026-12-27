# Configurar Módem Telmex 0.2.0 — Fase 2 lectura

Fecha: 26-dic-2026. Rama: `feature/fase-2-lectura-0-2-0`.
Sin escrituras al módem todavía: solo lectura autenticada.

## Login confirmado en casa y hallazgo de la captura

Josué probó la 0.1.3 en su WiFi: `POST /login.cgi` → **299** con X-SID y
páginas de estado en 200. El login cifrado funciona.

La captura de Josué mostró el fallo siguiente: aunque el registro traía
299 y páginas 200, la pantalla seguía en «Acceso al módem» con «El módem
rechazó el acceso», botones duplicados («Ver modo demostración» y «Copiar
diagnóstico») y texto «Titi». Sin datos sensibles en esta descripción.

Correcciones en la 0.2.0:

1. **299 + X-SID manda**: `Parser.sesionAbierta()` confirma sesión con
   299 + X-SID y sonda con respuesta; ya no se muestra rechazo si la
   sesión abrió aunque la sonda sea ambigua.
2. **`pareceLogin` estricto**: una página autenticada que menciona clave
   o trae campo de contraseña (cambio de clave) ya no se confunde con el
   login; solo cuenta el formulario real (`pswd` + `submit()`/`login.cgi`
   o Terminal Óptica).
3. **Reautenticación solo sin páginas útiles**: antes cualquier página
   que pareciera login disparaba reautenticar y podía pegar el error.
4. **Datos parciales = tablero con «sin dato»**, nunca rechazo pegado.
5. **Sin botones duplicados**: un solo «Ver modo demostración» fijo y un
   solo «Copiar diagnóstico para Lalo» por estado. Titi → Lalo en toda la
   interfaz.

## Ruta corregida

`show_lan_status.cgi` → 404 en casa. Ruta correcta según el mapa:
`lan_status.cgi?lan`. `statistics.cgi` (94 KB) sale de la lectura del
tablero para responder más rápido.

Rutas de lectura verificadas en casa (200): `overview.cgi`,
`device_status.cgi`, `wan_status.cgi?gpon`, `show_wan_status.cgi?ipv4`,
`lan_status.cgi?lan`, `lan_status.cgi?wlan`.

## Parseo Fase 2

`Parser.tablero(paginas)` reparte cada página:

- `device_status.cgi`: modelo, firmware, tiempo encendido.
- `overview.cgi`: Internet/WiFi/VoIP, total de dispositivos del panel.
- `wan_status.cgi?gpon`: fibra Rx/Tx, temperatura óptica.
- `show_wan_status.cgi?ipv4`: estado WAN, tipo (PPPoE/DHCP), IP, gateway, DNS.
- `lan_status.cgi?lan`: SSID 2.4 y 5 GHz.
- `lan_status.cgi?wlan`: dispositivos por banda, con encabezados de
  sección 5 GHz / 2.4 GHz / Ethernet aunque la fila no traiga wlan0/wlan1,
  más interfaz y SSID por fila.

Pantallas: tablero con semáforo, fibra, WAN, WiFi/VoIP, redes y equipo;
dispositivos con conteo por banda. Fecha de lectura visible.

## Caché con fecha

La última lectura buena se guarda cifrada en el teléfono
(`CacheLectura` + `SecureStore`) y se muestra al abrir o si el módem no
responde, marcada como caché con su fecha. Nunca se presenta como lectura
de ahora.

## Registro sanitizado

El diagnóstico agrega resumen Fase 2 con conteos por banda, RX y estado
WAN. Sin IP pública, MAC, SSID ni contraseñas en el registro.

## Pruebas

`./build.sh`: **86 pruebas OK** con fixtures sanitizadas tipo panel
(equipo, visión general, GPON, WAN, LAN, dispositivos por sección),
flujo de éxito 299 + X-SID, `pareceLogin` estricto, reautenticación y
caché ida/vuelta. APK firmado v2/v3, misma firma: instala encima de 0.1.3.

Pendiente: prueba real de Josué en su WiFi — entrar y ver el tablero con
datos reales sin mensaje de rechazo.

— Lalo, Developer
