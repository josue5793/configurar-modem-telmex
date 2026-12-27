# Releases

Configurar Módem Telmex 0.3.4 — fibra exacta con evidencia de
consola: parser por campos reales de `gpon_status`
(`RXPower`/`TXPower` centésimas de µW a dBm,
`TransceiverTemperature`/256, `BiasCurrent`×2, `SupplyVottage`×100,
umbrales, `Status`, errores FEC/HEC), porque no hay API y los
valores viven en variables JS del panel. `rxsignal`/`txsignal` son
longitudes de onda, no potencias.
El APK también se publica en GitHub Releases como latest.
Misma firma de desarrollo que 0.1.x–0.3.3: se instala encima.
Detalle en `documentacion/version-0-3-4-fibra-consola.md`.
