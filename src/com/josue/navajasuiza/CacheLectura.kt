package com.josue.navajasuiza

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Caché de la última lectura buena, serializada para guardarse cifrada
 * con SecureStore. Lógica pura y probada con fixtures.
 */
object CacheLectura {
    private fun e(v: String?): String = URLEncoder.encode(v ?: "", "UTF-8")
    private fun d(v: String): String? =
        URLDecoder.decode(v, "UTF-8").ifEmpty { null }

    fun codificar(l: Lectura): String {
        val s = l.salud
        val cab = listOf(
            l.fechaEpochMs.toString(),
            s.internetOk?.toString() ?: "", s.rxDbm?.toString() ?: "",
            s.txDbm?.toString() ?: "", e(s.uptime), e(s.sesionPppoe),
            e(s.errores), e(s.modelo), e(s.firmware), e(s.wanEstado),
            e(s.wanTipo), e(s.wanIp), e(s.wanGateway), e(s.wanDns),
            s.wifiOk?.toString() ?: "", s.voipOk?.toString() ?: "",
            s.totalDispositivosPanel?.toString() ?: "", e(s.ssid24),
            e(s.ssid5), e(s.temperaturaOptica),
            s.umbralInferiorDbm?.toString() ?: "", s.umbralSuperiorDbm?.toString() ?: "",
            e(s.corrienteLaserUa), e(s.voltajeOpticoUv),
            e(s.estadoOptico), e(s.erroresOpticos),
            s.conteo24?.toString() ?: "", s.conteo5?.toString() ?: "",
            s.conteoCable?.toString() ?: "", e(s.dispositivosMotivo)
        ).joinToString("|")
        val disp = l.dispositivos.joinToString("\n") { x ->
            listOf(e(x.nombre), e(x.tipo), e(x.banda), e(x.ip),
                x.activo.toString(), e(x.interfaz), e(x.ssid)).joinToString("|")
        }
        return cab + "\n" + disp
    }

    fun decodificar(texto: String?): Lectura? {
        if (texto.isNullOrBlank()) return null
        return runCatching {
            val lineas = texto.lines()
            val c = lineas.first().split("|")
            fun bool(i: Int) = c.getOrNull(i)?.takeIf { it.isNotEmpty() }?.toBooleanStrictOrNull()
            val salud = Salud(
                internetOk = bool(1),
                rxDbm = c.getOrNull(2)?.toDoubleOrNull(),
                txDbm = c.getOrNull(3)?.toDoubleOrNull(),
                uptime = d(c.getOrElse(4) { "" }),
                sesionPppoe = d(c.getOrElse(5) { "" }),
                errores = d(c.getOrElse(6) { "" }),
                modelo = d(c.getOrElse(7) { "" }),
                firmware = d(c.getOrElse(8) { "" }),
                wanEstado = d(c.getOrElse(9) { "" }),
                wanTipo = d(c.getOrElse(10) { "" }),
                wanIp = d(c.getOrElse(11) { "" }),
                wanGateway = d(c.getOrElse(12) { "" }),
                wanDns = d(c.getOrElse(13) { "" }),
                wifiOk = bool(14), voipOk = bool(15),
                totalDispositivosPanel = c.getOrNull(16)?.toIntOrNull(),
                ssid24 = d(c.getOrElse(17) { "" }),
                ssid5 = d(c.getOrElse(18) { "" }),
                temperaturaOptica = d(c.getOrElse(19) { "" }),
                umbralInferiorDbm = c.getOrNull(20)?.toDoubleOrNull(),
                umbralSuperiorDbm = c.getOrNull(21)?.toDoubleOrNull(),
                corrienteLaserUa = d(c.getOrElse(22) { "" }),
                voltajeOpticoUv = d(c.getOrElse(23) { "" }),
                estadoOptico = d(c.getOrElse(24) { "" }),
                erroresOpticos = d(c.getOrElse(25) { "" }),
                conteo24 = c.getOrNull(26)?.toIntOrNull(),
                conteo5 = c.getOrNull(27)?.toIntOrNull(),
                conteoCable = c.getOrNull(28)?.toIntOrNull(),
                dispositivosMotivo = d(c.getOrElse(29) { "" })
            )
            val dispositivos = lineas.drop(1).filter { it.isNotBlank() }.map { linea ->
                val x = linea.split("|")
                Dispositivo(
                    nombre = d(x.getOrElse(0) { "" }) ?: "Dispositivo",
                    tipo = d(x.getOrElse(1) { "" }) ?: "Dispositivo",
                    banda = d(x.getOrElse(2) { "" }) ?: "WiFi",
                    ip = d(x.getOrElse(3) { "" }),
                    activo = x.getOrNull(4)?.toBooleanStrictOrNull() ?: true,
                    interfaz = d(x.getOrElse(5) { "" }),
                    ssid = d(x.getOrElse(6) { "" })
                )
            }
            Lectura(salud, dispositivos,
                listOf("Lectura guardada en caché local."),
                fechaEpochMs = c.firstOrNull()?.toLongOrNull() ?: 0L,
                desdeCache = true)
        }.getOrNull()
    }
}
