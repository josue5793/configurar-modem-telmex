# 0.5.0 — Sección 3: Dispositivos/WiFi + reinicio en Mantenimiento

## Ruta del proyecto, sección por sección
Método acordado con Josué (26-dic-2026): se construye una sección,
Josué la prueba en su WiFi y, si pasa, se agrega la siguiente. Sin
API del módem: cada sección se afina con evidencia real (diagnóstico
sanitizado y, cuando hace falta, consola DevTools de solo lectura),
nunca adivinando rutas ni formatos.

1. **Fibra óptica** — pasada en el módem real (0.3.4): RX −16.6 dBm
   desde `gpon_status` con conversiones verificadas contra la tabla.
2. **Internet/WAN** — pasada (0.4.0/0.4.1): Conectado PPPoE desde
   `uplink_status.ConnectionStat`/`wan_conns`, sin falso
   «sin conexión».
3. **Dispositivos/WiFi** — esta entrega (0.5.0), pendiente de la
   prueba de Josué.
4. Siguientes, en orden por confirmar con Josué: control parental /
   horarios, red local y DHCP, puertos/DDNS, seguridad, y
   mantenimiento completo. El **reinicio** (sección 11,
   Mantenimiento) se adelantó a esta entrega a petición de Josué.

Alcance de modelo: la app está hecha a la medida del **Nokia
G-1425G-A** de Telmex. Otro aparato requeriría su propio adaptador
con el mismo método (diagnóstico sanitizado → consola → parser
exacto → prueba en su red); la app debe decir «modelo aún no
soportado» antes que inventar lecturas.

## Hallazgo (diagnóstico completo 0.4.3 de Josué, 26-dic-2026)
Las 4 páginas útiles llegaron rápidas, fibra −16.6 dBm e Internet
Conectado PPPoE, pero WiFi 2.4/5 y Dispositivos seguían en
construcción con 0. El diagnóstico profundo mostró por qué:

- `devicelist` es `expresion(16)` con **0 elementos: no es la
  lista**. El parser 0.4.x buscaba ahí y no encontraba nada.
- La lista real es **`device_cfg`: arreglo[19] de objetos** con
  `_oid`, `HostName`, `IPAddress`, `MACAddress`, `Active`,
  `InterfaceType`, `AddressSource`, `LeaseTimeRemaining`,
  `X_ALU_COM_LastActiveTime` (y campos IPv6). Interfaces `wlan0×2`
  reconocidas en ese diagnóstico.
- `wlan_ssid` son **8 objetos** `{SSID, BSSID, ...}`;
  `lan_wlan_Name` trae `LAN0-3` y `WLAN0-9`.
- En `overview.cgi`, `DeviceStatus` trae `GHZ`, `WIFI_5GHZ` y
  `Device_list` (respaldo futuro, no usado aún).
- Las «claves» raras del diagnóstico (`fe80`, `f`, `b4`, `e3`...)
  eran fragmentos de direcciones IPv6 dentro de cadenas, no claves.
  Ya no salen del teléfono: el diagnóstico filtra fragmentos
  hexadecimales cortos y, para `device_cfg`/`wlan_ssid`, solo
  reporta claves conocidas y conteos.

## Parser exacto de dispositivos (0.5.0)
- Fuente principal: `device_cfg`. `devicelist` queda solo como
  respaldo si `device_cfg` no trae hosts reconocibles.
- **Activos por `Active`** positivo explícito (`1`, `true`,
  `active`, `connected`, `online`...). Sin `Active` positivo, el
  dispositivo se lista como inactivo/conocido, no se cuenta activo.
- **Banda por `InterfaceType`**: `wlan0`/`wl0`/`SSID1` = 2.4 GHz;
  `wlan1`/`wl1`/`SSID5`, `5GHz` o `802.11ac` = 5 GHz;
  `eth*`/`lanN`/`Ethernet` = Cable. Cualquier otra interfaz
  (`wlan2+`, rutas del panel, vacío) queda **«Sin banda»**: se
  cuenta aparte con motivo e interfaces vistas, nunca se inventa
  su banda. Las tarjetas WiFi muestran el conteo clasificado real
  aunque haya activos sin banda.
- Nombre desde `HostName` (`Unknown`/vacío → «Dispositivo», sin
  inventar identidad) e IP desde `IPAddress`. La MAC solo se usa en
  memoria para deduplicar entradas: no se guarda en el dispositivo,
  la caché ni el diagnóstico.
- `device_cfg = []` es **0 real**, no «en construcción».
- **WiFi desde `wlan_ssid`**: primer objeto = red 2.4 principal,
  quinto objeto (SSID5; el mapa del panel pone SSID1-4 en 2.4 GHz y
  SSID5 en 5 GHz) = red 5 GHz. Un valor con forma de MAC/IP no se
  acepta como SSID.
- **Pantalla propia «Dispositivos y WiFi»**: tarjetas 2.4/5/cable/
  sin banda, lista de activos e inactivos con nombre, tipo, banda,
  interfaz e IP. Nombre, IP y SSID solo se muestran en el teléfono
  de Josué: nunca en el diagnóstico copiable, la documentación ni
  fixtures con datos reales. El diagnóstico solo trae conteos,
  claves conocidas e interfaces seguras.
- La caché guarda también el conteo sin banda (campo nuevo al
  final; la caché 0.4.3 se sigue leyendo).

## Reinicio en Mantenimiento (misma entrega, a petición de Josué)
- Botón «Reiniciar el módem» en la tarjeta **Mantenimiento** de la
  pantalla principal, con **confirmación reforzada en dos pasos**:
  primer diálogo (avisa que se corta Internet/WiFi de la casa y que
  no se borra configuración) y confirmación final «Reiniciar
  ahora». Sin el toque de Josué no se envía nada.
- La app abre sesión con el login cifrado exacto, captura el
  formulario real de `/reboot.cgi` autenticado
  (`Parser.formularioReinicio`: destino, método y campos tal cual)
  y lo envía **una sola vez**. Si el formulario no se reconoce, no
  se envía nada y se deja el diagnóstico de estructura.
- **Verificación de regreso**: tras enviar, sondea el panel cada
  5 s hasta 4 minutos. Solo declara éxito si el panel dejó de
  responder y volvió; si nunca cae en 60 s, reporta que no se
  confirma el reinicio y pide no reenviar a ciegas.
- **Diagnóstico sanitizado del intento**: pasos, códigos HTTP,
  destino/método y nombres de campos; nunca valores de campos,
  credenciales, tokens ni SSID. Se guarda con el mismo mecanismo
  persistido de la 0.4.3 y se copia con el botón de siempre.
- En pruebas locales el formulario solo se **parsea** con fixture
  inventada; nunca se ejecuta un reinicio desde el entorno de Lalo.

## Riesgo declarado
El reinicio es la **primera escritura** de la app sobre el módem y
**no está probada contra el módem real desde el entorno de Lalo**:
el formulario de `reboot.cgi` se vio en solo lectura (botón
«Reiniciar», sin campos visibles verificados en crudo). La primera
prueba real es de Josué, en su casa y cuando él decida: se cortará
el Internet unos minutos. Si el envío no reinicia o el panel no
vuelve, el diagnóstico sanitizado dirá en qué paso quedó, sin
reenvíos automáticos.

Lo mismo aplica a la sección 3: el parser es exacto contra la
estructura del diagnóstico 0.4.3 y fixtures inventadas, pero los
conteos reales solo se confirman con la lectura de Josué en su
WiFi. Si alguna interfaz real no clasifica, saldrá en «Sin banda»
con su nombre de interfaz en el diagnóstico, y se afina con esa
evidencia.

## Pruebas
`./build.sh`: pruebas locales con fixture inventada de la forma
real (devicelist expresión, device_cfg con activos/inactivos/
duplicado por MAC/sin banda, wlan_ssid de 8 objetos) y del
formulario de reinicio parseado sin ejecutarlo. Resultado exacto
en la entrega del issue #8.

— Lalo, Developer
