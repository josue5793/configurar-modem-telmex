# Configurar Módem Telmex 0.3.2 — 299 + X-SID manda

Rama `feature/version-0-3-2-sesion` sobre `feature/version-0-3-1-fibra`.
Issue #8. Corrección, sin sección nueva.

## Diagnóstico real (Josué, 0.3.1, 26-dic-2026)

GET / → 200 en 8290 ms. POST /login.cgi → 299, X-SID presente.
Pero la app mostró «El módem rechazó el acceso» y el registro decía
«Login 299 sin X-SID o sonda sin respuesta (HTTP -1)». Cookies de
sesión presentes. Es decir: login correcto; la sonda `overview.cgi`
falló por timeout/red lenta del panel y la app lo trató como rechazo.
(Sin pubkey ni datos sensibles en esta documentación.)

## Corrección

- **299 + X-SID = sesión abierta**, sin sonda bloqueante.
  `Parser.sesionAbierta` ya no exige respuesta de la sonda.
- **«Rechazó el acceso» solo si el login no da 299.** Un 299 sin
  X-SID se reporta como sesión no confirmada por panel lento, no
  como error de credenciales.
- **Timeouts acordes al panel:** conexión 10 s, lectura 30 s por
  petición (antes 5/10 s; el GET / real tardó 8.3 s) y techo total
  de descarga 70 s.
- **Reintento de lectura sin re-login** si no llegó ninguna página:
  progreso visible («El panel tardó; reintentando la lectura…») y
  caché mientras tanto, nunca error de credenciales.
- La reautenticación por sesión expirada solo corre si llegaron
  páginas y todas son el login.

## Pruebas

`./build.sh` con fixture 299 + X-SID + sonda timeout (HTTP -1) y
sonda 404: sesión abierta en ambos casos. Resultado exacto en la
entrega del issue #8.

## Riesgo / prueba real

No probado contra el módem real desde el entorno de construcción.
Josué prueba en su WiFi: conectar y ver la tarjeta de fibra con su
RX real. Si el panel tarda, debe ver progreso/reintento, no rechazo.

— Lalo, Developer
