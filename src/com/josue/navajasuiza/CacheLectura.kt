package com.josue.navajasuiza

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Caché de la última lectura buena, serializada para guardarse cifrada
 * con SecureStore. Lógica pura y probada con fixtures.
 */
object CacheLectura {
    private const val MARCADOR_DIAGNOSTICO = "__DIAGNOSTICO_COMPLETO_0_4_3__"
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
            s.conteoCable?.toString() ?: "", e(s.dispositivosMotivo),
            // 0.5.0 al final: la caché 0.4.3 se sigue leyendo.
            s.conteoSinBanda?.toString() ?: ""
        ).joinToString("|")
        val disp = l.dispositivos.joinToString("\n") { x ->
            listOf(e(x.nombre), e(x.tipo), e(x.banda), e(x.ip),
                x.activo.toString(), e(x.interfaz), e(x.ssid)).joinToString("|")
        }
        // 0.4.3: el diagnóstico completo sanitizado viaja dentro de la
        // misma caché cifrada y con la misma fecha de la lectura. Cada
        // línea va URL-codificada para conservar saltos internos sin
        // confundirlos con dispositivos. Antes decodificar() inventaba
        // una sola línea («Lectura guardada…») y el botón copiaba eso.
        val diag = Parser.sanitizarDiagnostico(l.diagnostico)
            .joinToString("\n") { e(it) }
        return cab + "\n" + disp + "\n" + MARCADOR_DIAGNOSTICO +
            if (diag.isEmpty()) "" else "\n" + diag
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
                dispositivosMotivo = d(c.getOrElse(29) { "" }),
                conteoSinBanda = c.getOrNull(30)?.toIntOrNull()
            )
            val indiceDiag = lineas.indexOf(MARCADOR_DIAGNOSTICO)
            val lineasDispositivos = if (indiceDiag >= 0)
                lineas.subList(1, indiceDiag) else lineas.drop(1)
            val diagnostico = if (indiceDiag >= 0)
                lineas.drop(indiceDiag + 1).mapNotNull { d(it) }
            else emptyList()
            val dispositivos = lineasDispositivos.filter { it.isNotBlank() }.map { linea ->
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
            Lectura(salud, dispositivos, diagnostico,
                fechaEpochMs = c.firstOrNull()?.toLongOrNull() ?: 0L,
                desdeCache = true)
        }.getOrNull()
    }
}


/**
 * Último diagnóstico completo (0.4.3), persistido cifrado aparte para
 * que también sobreviva un error o un reinicio sin lectura buena.
 * La lectura buena además lo lleva dentro de CacheLectura, con su
 * fecha, para que caché y diagnóstico nunca se separen.
 */
object DiagnosticoPersistente {
    data class Guardado(val fechaEpochMs: Long, val lineas: List<String>)

    private fun e(v: String): String =
        java.net.URLEncoder.encode(v, "UTF-8")
    private fun d(v: String): String? = runCatching {
        java.net.URLDecoder.decode(v, "UTF-8")
    }.getOrNull()?.ifEmpty { null }

    fun codificar(fechaEpochMs: Long, lineas: List<String>): String {
        val limpias = Parser.sanitizarDiagnostico(lineas)
            .filter { it.isNotBlank() }
        return (listOf(fechaEpochMs.toString()) +
            limpias.map { e(it) }).joinToString("\n")
    }

    fun decodificar(texto: String?): Guardado? {
        if (texto.isNullOrBlank()) return null
        val lineas = texto.lines()
        val fecha = lineas.firstOrNull()?.toLongOrNull() ?: return null
        val diag = lineas.drop(1).mapNotNull { d(it) }
            .filter { it.isNotBlank() }
        if (diag.isEmpty()) return null
        return Guardado(fecha, Parser.sanitizarDiagnostico(diag))
    }

    /** El más reciente entre el guardado aparte y el de la caché. */
    fun masReciente(a: Guardado?, b: Guardado?): Guardado? = when {
        a == null -> b
        b == null -> a
        a.fechaEpochMs >= b.fechaEpochMs -> a
        else -> b
    }

    /**
     * Texto exacto que copia el botón. «Líneas» cuenta las líneas
     * físicas reales del texto completo que sale del teléfono,
     * encabezado incluido; sin diagnóstico lo dice claro.
     */
    fun textoParaCopiar(version: String, fechaCopia: String,
                        guardado: Guardado?,
                        fechaGuardado: String?): String {
        val cuerpo = if (guardado == null || guardado.lineas.isEmpty())
            listOf(
                "Aún no hay un diagnóstico completo guardado.",
                "Toca «Conectar y revisar» en tu WiFi y vuelve a copiar: " +
                    "se guardará el diagnóstico completo de esa lectura.")
        else Parser.sanitizarDiagnostico(guardado.lineas)
        val origen = if (guardado == null || guardado.lineas.isEmpty())
            "Sin lectura guardada todavía."
        else "Diagnóstico completo guardado" +
            (fechaGuardado?.let { " el $it" } ?: "") + "."
        val total = 2 + cuerpo.joinToString("\n").lines().size
        return (listOf(
            "Configurar Módem Telmex v$version · diagnóstico " +
                "sanitizado · copiado $fechaCopia",
            "Sin contraseñas, tokens, serie, MAC, IP ni SSID. " +
                "$origen Líneas: $total") + cuerpo).joinToString("\n")
    }
}
