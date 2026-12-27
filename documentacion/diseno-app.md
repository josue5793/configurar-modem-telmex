# Diseño de la app Navaja Suiza

App móvil (Android, Kotlin) para administrar el módem de casa desde el
teléfono, dentro de la red local. Se conecta al panel web del equipo
(ver `mapa-interfaz-modem.md`) y presenta la información y los ajustes
en una interfaz propia, segura y clara.

## Principios

1. **Lectura primero.** Cada capacidad se entrega primero en solo
   lectura y se prueba en la red real antes de habilitar su escritura.
2. **Escrituras por fases, con confirmación y verificación.** Ningún
   cambio se envía sin confirmación explícita del usuario; después de
   escribir, la app vuelve a leer el estado y verifica que el cambio
   quedó como se pidió. Si no cuadra, lo reporta, no lo oculta.
3. **Nada de secretos en el repo ni en registros.** Contraseñas del
   panel, WiFi, PPPoE y DDNS nunca se guardan en código, issues ni
   diagnósticos. En el teléfono van cifradas con Android Keystore.
4. **Solo red local.** La app opera dentro de la LAN del sitio. El
   acceso remoto, si llega, será una fase posterior con VPN o puente,
   nunca exponiendo el panel a Internet.
5. **Un adaptador por modelo.** El panel cambia entre equipos; cada
   modelo tiene su adaptador y la interfaz de la app no depende de
   rutas CGI concretas.

## Arquitectura

```
┌─────────────────────────────────────────────┐
│ Interfaz (pantallas por sección)            │
│ Tablero · Dispositivos · WiFi · Red ·       │
│ Seguridad · Puertos · Mantenimiento         │
├─────────────────────────────────────────────┤
│ Casos de uso                                │
│ Leer estado · Aplicar cambio confirmado ·   │
│ Verificar tras escritura · Historial local  │
├─────────────────────────────────────────────┤
│ Adaptador del modelo (Nokia G-1425G-A)      │
│ Login cifrado · Sesión · Lectura CGI/HTML   │
│ Escritura de formularios (por fase)         │
├─────────────────────────────────────────────┤
│ Perfiles por sitio (Casa, Escuela…)         │
│ Dirección · Credenciales cifradas · PIN/    │
│ huella para abrir la app                    │
└─────────────────────────────────────────────┘
```

### Perfiles por sitio

- Cada sitio (Casa primero; Escuela después, con permiso de quien
  administre esa red) guarda: nombre, dirección del panel
  (`192.168.1.254` en casa), modelo y credenciales cifradas en el
  teléfono.
- La app se abre con PIN o huella; las credenciales del módem solo se
  descifran en memoria al conectar.
- Fuera de la red del sitio, la app lo dice claro y muestra el último
  estado guardado con su fecha, sin inventar datos.

### Adaptador Nokia G-1425G-A

- **Login cifrado:** replicar el transform exacto de `crypto_page.js`
  (RSA con la clave pública del equipo + SJCL, token CSRF, nonce y
  clave/IV aleatorios) hacia `/login.cgi`. Nada de intentos en plano
  o MD5: no funcionan y podrían bloquear la cuenta.
- **Sesión:** cookies del panel, con renovación al detectar expiración
  y reintento único tras re-login.
- **Lectura:** peticiones a las rutas CGI del mapa, parseo de tablas
  HTML, caché con fecha y paginación para listas grandes.
- **Escritura:** solo formularios cuya captura real se haya verificado
  en prueba autorizada (método, campos y token). Cada escritura sigue
  el ciclo: leer estado actual → mostrar cambio → confirmar →
  enviar → volver a leer → verificar → registrar en historial local.
- **Enmascarado:** cualquier clave que el panel devuelva en un
  formulario se enmascara en pantalla y no se persiste.

### Seguridad local

- Credenciales cifradas con Android Keystore; PIN/huella para abrir.
- Sin tokens de repositorios en el APK: el actualizador usa los
  Releases públicos de este repo (ya implementado en Fase 1).
- Diagnósticos sin contraseñas, tokens, series completas ni datos de
  dispositivos con nombres; listos para pegar en un issue.
- Acciones destructivas (reinicio, fábrica, restaurar, firmware) con
  confirmación reforzada: escribir una palabra o mantener presionado,
  según la acción, y aviso de consecuencias.

## Fases

| Fase | Alcance | Estado |
|---|---|---|
| 1 | Perfil Casa, tablero de salud (fibra, WAN), dispositivos por banda, historial local, actualizador | Construida (0.1.x); login cifrado pendiente de diagnóstico en casa |
| 1.1 | Login cifrado exacto (0.1.3) a partir del diagnóstico 0.1.2 | Bloqueada por prueba de Josué en su WiFi |
| 2 | Lectura completa: WiFi 2.4/5, DHCP/reservas, DNS, firewall, puertos, DDNS, horarios | Por construir |
| 2.1 | Aviso de dispositivo nuevo (comparando contra historial local) | Issue #5 |
| 3 | Escrituras seguras: canal/SSID WiFi, horario WiFi, reinicio manual | Por construir, tras captura verificada de formularios |
| 4 | Dispositivos y control parental: filtro MAC, horarios por dispositivo | Por construir |
| 5 | Puertos y aplicaciones: port forwarding, DDNS, UPnP | Por construir |
| 6 | Mantenimiento: respaldo de configuración, reinicio programado, diagnósticos | Por construir; fábrica/firmware solo con confirmación reforzada |

## Fuera de alcance por ahora

- Acceso remoto fuera de la LAN.
- Otros modelos de módem (el adaptador se diseña para agregarlos).
- Cambios en WAN/PPPoE, LOID/SLID y aprovisionamiento: son del
  proveedor; la app los muestra enmascarados, no los edita.


## Comparación: lo que ya hay (0.1.2) contra el mapa completo

| Capacidad | 0.1.2 hoy | Mapa completo | Falta |
|---|---|---|---|
| Perfil Casa y credenciales cifradas | Sí | — | Perfil Escuela (después, con permiso) |
| Actualizador desde Releases | Sí | — | Nada |
| Diagnóstico de login cifrado | Sí, captura `crypto_page.js` | Login RSA + SJCL a `/login.cgi` | Ejecutarlo en casa y construir la 0.1.3; no a ciegas |
| Rutas CGI de estado/dispositivos/fibra | Conocidas y en el adaptador | Estado completo (9 rutas) | VoIP y estadísticas en pantalla |
| Lectura WiFi/DHCP/DNS/firewall/puertos/DDNS | No | Red, Seguridad y Aplicaciones completas | Fase 2 |
| Escrituras (WiFi, reinicio, filtros, puertos) | No | Formularios en todo el panel | Captura verificada + Fases 3-5 |
| Mantenimiento (respaldo, diagnósticos, registro) | No | Sección completa | Fase 6 |

**Orden de construcción propuesto:** 1) diagnóstico en casa → login cifrado 0.1.3 (Fase 1 funcional); 2) lectura completa Fase 2; 3) aviso de dispositivo nuevo (#5); 4) escrituras WiFi/reinicio Fase 3; 5) dispositivos/control parental Fase 4; 6) puertos Fase 5; 7) mantenimiento Fase 6.

Este diseño queda como **propuesta para aprobación de Josué** antes de construir escrituras. Lo ya preparado: mapa, diseño e issues por fase (#8 a #12, más #4 actualizado).

## Siguiente paso

Josué ejecuta la 0.1.2 en su WiFi, toca «Conectar y revisar» y pega el
diagnóstico completo. Con eso se implementa el login cifrado exacto en
la 0.1.3 y la Fase 1 queda funcional de punta a punta.

— Lalo, Developer
