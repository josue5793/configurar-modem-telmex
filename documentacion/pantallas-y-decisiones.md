# Pantallas y decisiones — Configurar Módem Telmex

## Cambio de nombre (26-dic-2026)
Josué renombró el proyecto: ya no es «Navaja Suiza», ahora es
**Configurar Módem Telmex**. Repo renombrado a
`josue5793/configurar-modem-telmex` (GitHub redirige el nombre anterior);
el actualizador apunta al repo nuevo. El paquete Android se conserva
(`com.josue.navajasuiza`) y la misma firma de desarrollo, para instalar
encima de la 0.1.2 sin perder datos.

## Logo
Josué eligió su imagen: módem azul oscuro con WiFi turquesa/verde y
palomita. Recortada al cuadrado sin el margen blanco, en mipmaps
mdpi/hdpi/xhdpi/xxhdpi/xxxhdpi (ic_launcher e ic_launcher_round) y en la
pantalla de bienvenida. No se usó la opción provisional de señal dorada.

## Bienvenida aprobada
Primera apertura: logo, «Configurar Módem Telmex», «Tu red, bajo control
desde el teléfono», tarjeta con fibra/dispositivos/bandas, botón grande
«Conectar con mi módem» y aviso «Solo funciona dentro de tu red local».
Identidad azul petróleo/dorado. En aperturas siguientes entra directo al
tablero si ya hay credenciales guardadas.

## Flujo de pantallas
1. Bienvenida (solo primera vez).
2. Conexión: dirección precargada 192.168.1.254, usuario y clave del
   panel guardados cifrados en el teléfono (no es la clave WiFi).
3. Tablero: semáforo de fibra/Internet, dispositivos por banda, historial.
4. Siguientes fases (issues #8–#12): lectura completa, WiFi, dispositivos
   y control parental, puertos, mantenimiento — escrituras solo tras
   capturar cada formulario, con confirmación y verificación.

## Actualizador
Al abrir consulta el último Release de
`josue5793/configurar-modem-telmex`; si hay versión nueva la descarga sola
en segundo plano, verifica tamaño y SHA-256, y muestra «Instalar
actualización» de un toque. Android no permite instalación silenciosa
fuera de la tienda: el toque final siempre es de Josué.

## Riesgos y prueba pendiente
- Login cifrado implementado según el diagnóstico, probado con vectores
  locales; NO probado contra el módem real desde desarrollo.
- Prueba de Josué en su WiFi: un toque en «Conectar y revisar»; si falla,
  copiar el diagnóstico sanitizado (sin contraseñas ni tokens).
- Un solo intento de login por toque para no arriesgar bloqueo de cuenta.
- HTTP plano en LAN: la app es solo para la red local.

— Lalo, Developer
