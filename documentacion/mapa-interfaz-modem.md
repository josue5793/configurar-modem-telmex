# Mapa de la interfaz del módem Telmex (Nokia G-1425G-A)

Análisis solo lectura realizado el 26 de diciembre de 2026 sobre el panel
web del módem de casa. Sin secretos: este documento no contiene
contraseñas WiFi/PPPoE/DDNS, número de serie completo, MAC, IP públicas
ni nombres de dispositivos.

## Datos generales

- **Equipo:** Nokia G-1425G-A (GPON, Infinitum/Telmex).
- **Firmware observado:** `3FE49568LJLJ63`.
- **Dirección del panel:** `http://192.168.1.254/` (HTTP plano, sin TLS).
- **Estructura:** menú principal con iframe central; cada sección carga
  una página CGI con HTML (tablas y formularios). No hay API REST.
- **Menú principal:** Estado, Red, Seguridad, Aplicaciones,
  Mantenimiento.
- **Sesión:** por cookies; expira por inactividad (aprox. 15–20 min).
- **Login:** cifrado en el navegador. La página carga
  `js_glb/jsencrypt.min.js` (RSA), `js_glb/sjcl.js` y
  `js_glb/crypto_page.js`; `submit()` arma los datos con token CSRF,
  nonce y clave/IV aleatorios, cifra con la clave pública del equipo y
  hace POST a `/login.cgi`. El login en plano o con MD5 no funciona.
- **Rendimiento:** las páginas tardan de 2 a 8 segundos; algunas listas
  son enormes (históricos de dispositivos, registro del sistema), por
  lo que una app debe cachear y paginar.

> Nota de seguridad: en varias pantallas de configuración el formulario
> trae claves ya rellenadas. Una app que lea esas páginas debe
> enmascararlas siempre y nunca guardarlas ni mostrarlas sin necesidad.

## Estado

| Ruta | Qué muestra |
|---|---|
| `device_status.cgi` | Estado general del equipo |
| `overview.cgi` | Resumen |
| `lan_status.cgi?lan` | Estado de la red local (LAN) |
| `show_wan_status.cgi?ipv4` / `?ipv6` | Estado WAN IPv4 / IPv6 |
| `lan_status.cgi?wlan` | Dispositivos conectados por Ethernet, WiFi 2.4 GHz y WiFi 5 GHz |
| `wan_status.cgi?gpon` | Fibra óptica: potencia Rx aprox. −16.56 dBm, Tx 2.32 dBm al momento del análisis |
| `statistics.cgi` | Estadísticas de tráfico |
| `voip_call_log.cgi?menu=callhistory` | Historial de llamadas VoIP |
| `voip_status.cgi` | Estado de la telefonía VoIP |

## Red

| Ruta | Qué permite ver/configurar |
|---|---|
| `lan_ipv4.cgi` | LAN IPv4: DHCP, rangos y reservas de IP |
| `lan_ipv6.cgi` | LAN IPv6 |
| `wan_config_glb.cgi` | WAN: conexión PPPoE (VLAN 881); el formulario incluye claves, a enmascarar |
| `wan_dhcp.cgi` | WAN por DHCP |
| `wlan_config.cgi` | WiFi 2.4 GHz: SSID1–SSID4, seguridad, canal, ancho de banda |
| `wlan_config.cgi?v=11ac` | WiFi 5 GHz: SSID5 y su configuración |
| `wlan_schedule.cgi` | Horario de encendido/apagado del WiFi |
| `routing.cgi` | Rutas estáticas |
| `dns_config.cgi` | Servidores DNS |
| `gretunnel.cgi` | Túnel GRE |
| `qos_us_classifier.cgi` | QoS (clasificador de subida) |
| `mesh_config.cgi` | Configuración mesh; las casillas podrían auto-enviarse al marcarlas (no verificado en solo lectura) |

## Seguridad

| Ruta | Qué permite ver/configurar |
|---|---|
| `firewall.cgi` | Nivel de firewall (al momento del análisis estaba en «Apagado») |
| `mac_filter.cgi` | Filtro por MAC (permitir/bloquear, por SSID) |
| `ip_filter.cgi` | Filtro por IP |
| `url_filter.cgi` | Filtro por URL |
| `parental_control.cgi` | Control parental por dispositivo y horario (ventana modal) |
| `dmz_alg.cgi` | DMZ y ALG |

## Aplicaciones

| Ruta | Qué permite ver/configurar |
|---|---|
| `port_forwarding.cgi` | Redirección de puertos |
| `port_trigger.cgi` | Disparo de puertos (port triggering) |
| `ddns.cgi` | DNS dinámico (DDNS) |
| `ntp.cgi` | Hora del sistema (NTP) |
| `upnp_dlna.cgi` | UPnP y DLNA |

## Mantenimiento

| Ruta | Qué permite ver/configurar |
|---|---|
| `password.cgi` | Contraseña del panel |
| `loid.cgi` / `slid.cgi` | Identificadores de aprovisionamiento de fibra (LOID/SLID) |
| `device_mgmt.cgi` | Gestión de dispositivos; histórico grande (~197 registros) |
| `backup_restore.cgi` | Respaldo y restauración de configuración |
| `firmware_upgrade.cgi` | Actualización de firmware |
| `reboot.cgi` | Reinicio del equipo |
| `factory_reset.cgi` | Restablecer de fábrica |
| `diagnostics.cgi` | Diagnósticos |
| `log.cgi` | Registro del sistema; archivo grande (~919 KB) y sensible |
| `pppoe_diag.cgi` | Diagnóstico PPPoE |

## Limitaciones para automatizar desde una app

1. **Sin API:** todo es scraping de HTML y replicar formularios CGI.
2. **Escrituras no verificadas:** en solo lectura no se confirmaron el
   método, los nombres internos de campos ni los tokens CSRF de cada
   formulario de escritura. Antes de implementar una escritura hay que
   capturar el envío real en una prueba autorizada y controlada.
3. **Login cifrado:** hay que replicar el cifrado exacto de
   `crypto_page.js` (RSA + SJCL). El diagnóstico de la versión 0.1.2
   captura esa función; falta ejecutarlo en la red de casa.
4. **Respuestas lentas:** 2–8 s por página; la app debe mostrar estado
   de carga, cachear y evitar peticiones en ráfaga.
5. **Listas enormes:** históricos y registro exigen paginación y
   filtrado en la app; nunca descargarlos completos por defecto.
6. **Acciones destructivas a un clic:** reinicio, restablecer de
   fábrica, restaurar respaldo y actualizar firmware exigen
   confirmación reforzada en la app y verificación posterior.
7. **HTTP plano en red local:** las credenciales viajan cifradas en el
   login, pero el resto de la sesión va sin TLS dentro de la LAN. La
   app solo debe operar dentro de la red local del sitio.

— Lalo, Developer
