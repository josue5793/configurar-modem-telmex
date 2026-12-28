package com.josue.navajasuiza

/** Parseo tolerante del HTML del panel Nokia G-1425G-A. Solo lectura. */
object Parser {

    fun textoPlano(html: String): String = html
        .replace(Regex("(?is)<script.*?</script>"), " ")
        .replace(Regex("(?is)<style.*?</style>"), " ")
        .replace(Regex("(?i)<br\\s*/?>"), "\n")
        .replace(Regex("(?i)</(tr|p|div|li|h\\d)>"), "\n")
        .replace(Regex("(?i)</t[dh]>"), " | ")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace(Regex("[ \\t]+"), " ")
        .lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")

    /** Literales de scripts: el Nokia mete datos en arreglos JS, no en tablas. */
    fun literalesScript(html: String): String =
        Regex("(?is)<script[^>]*>(.*?)</script>").findAll(html).flatMap { m ->
            Regex("[\"']([^\"'\\n]{1,120})[\"']").findAll(m.groupValues[1]).map { it.groupValues[1] }
        }.joinToString("\n")

    fun textoCompleto(html: String): String = textoPlano(html) + "\n" + literalesScript(html)

    private fun numeroCerca(texto: String, etiquetas: List<String>): Double? {
        for (et in etiquetas) {
            var desde = 0
            while (true) {
                val i = texto.lowercase().indexOf(et.lowercase(), desde)
                if (i < 0) break
                val ventana = texto.substring(i, minOf(texto.length, i + 160))
                val m = Regex("(-?\\d+[.,]\\d+|-?\\d+)\\s*dBm", RegexOption.IGNORE_CASE).find(ventana)
                    ?: Regex("(-\\d+[.,]\\d+)").find(ventana)
                if (m != null) return m.groupValues[1].replace(',', '.').toDoubleOrNull()
                desde = i + et.length
            }
        }
        return null
    }

    private fun valorTras(texto: String, etiquetas: List<String>): String? {
        for (et in etiquetas) {
            for (linea in texto.lines()) {
                if (linea.lowercase().contains(et.lowercase())) {
                    val resto = linea.substringAfter(et, "").trim(' ', '|', ':', '\t')
                    val limpio = resto.substringBefore("|").trim()
                    if (limpio.isNotEmpty() && limpio.length < 80) return limpio
                    val partes = linea.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                    val idx = partes.indexOfFirst { it.lowercase().contains(et.lowercase()) }
                    if (idx >= 0 && idx + 1 < partes.size) return partes[idx + 1]
                }
            }
        }
        return null
    }

    fun salud(htmls: List<String>): Salud {
        val texto = htmls.joinToString("\n") { textoCompleto(it) }
        val bajo = texto.lowercase()
        val internet = when {
            listOf("desconectado", "disconnected", "sin conexión", "sin conexion").any { bajo.contains(it) } -> false
            listOf("conectado", "connected", "ningún error", "ningun error").any { bajo.contains(it) } -> true
            else -> null
        }
        // Respaldo dBm: si hay valores con unidad, RX es el negativo
        // típico (-8..-30) y TX el positivo bajo, vengan donde vengan.
        val dbms = Regex("(-?\\d+[.,]\\d+)\\s*dBm", RegexOption.IGNORE_CASE)
            .findAll(texto).mapNotNull { it.groupValues[1].replace(',', '.').toDoubleOrNull() }.toList()
        return Salud(
            internetOk = internet,
            rxDbm = numeroCerca(texto, listOf("Nivel de Señal Óptica en Recepción Usando 1490 nm", "Nivel de Señal Óptica en Recepción", "Potencia óptica recibida", "Potencia optica recibida", "Potencia recibida", "Received Optical Power", "Rx Power", "RX", "Recepción", "Recepcion", "Nivel óptico recibido", "Nivel optico recibido"))
                ?: dbms.firstOrNull { it in -35.0..-5.0 },
            txDbm = numeroCerca(texto, listOf("Nivel de Señal Óptica en Transmisión Usando 1310 nm", "Nivel de Señal Óptica en Transmisión", "Potencia óptica transmitida", "Potencia optica transmitida", "Potencia enviada", "Transmitted Optical Power", "Tx Power", "TX", "Transmisión", "Transmision"))
                ?: dbms.firstOrNull { it in -5.0..10.0 },
            uptime = valorTras(texto, listOf("Tiempo de actividad", "Tiempo de funcionamiento", "System Up Time", "System Uptime", "Uptime", "Tiempo encendido")),
            sesionPppoe = valorTras(texto, listOf("Duración de la sesión", "Duracion de la sesion", "Tiempo de conexión PPPoE", "Tiempo de conexion PPPoE", "Sesión PPPoE", "Sesion PPPoE"))
                ?.takeIf { v -> v.any { it.isDigit() } },
            errores = valorTras(texto, listOf("Errores", "Errors", "CRC"))
                ?.takeIf { v -> v.any { it.isDigit() } },
            modelo = Regex("G-1425G-[A-Z]").find(texto)?.value
        )
    }

    fun dispositivos(htmls: List<String>): List<Dispositivo> {
        val resultado = linkedMapOf<String, Dispositivo>()
        val ipRe = Regex("\\b(192\\.168\\.\\d{1,3}\\.\\d{1,3})\\b")
        val macRe = Regex("(?i)\\b([0-9a-f]{2}[:-]){5}[0-9a-f]{2}\\b")
        val interfazRe = Regex("(?i)\\b(wlan\\d|eth\\d*|ssid\\d)\\b")
        val estados = listOf("activo", "inactivo", "active", "inactive", "conectado",
            "desconectado", "connected", "disconnected", "online", "offline")
        for (html in htmls) {
            var bandaSeccion: String? = null
            var ssidSeccion: String? = null
            for (linea in (textoPlano(html) + "\n" + literalesScript(html) + "\n" + html.replace(Regex("[,;]"), "\n")).lines()) {
                val lb = linea.lowercase()
                // Encabezados de tabla por banda en lan_status.cgi?wlan
                if (lb.contains("5 ghz") || lb.contains("5ghz")) bandaSeccion = "5 GHz"
                else if (lb.contains("2.4 ghz") || lb.contains("2.4ghz")) bandaSeccion = "2.4 GHz"
                else if (lb.contains("ethernet") && !ipRe.containsMatchIn(linea)) bandaSeccion = "Cable"
                Regex("(?i)ssid\\s*[:|]?\\s*([A-Za-z0-9_\\-]{2,32})").find(linea)
                    ?.groupValues?.get(1)?.let { if (!ipRe.containsMatchIn(linea)) ssidSeccion = it }
                val ip = ipRe.find(linea)?.value
                val mac = macRe.find(linea)?.value
                val interfaz = interfazRe.find(linea)?.value?.lowercase()
                if (ip == null && mac == null && interfaz == null) continue
                if (ip != null && (ip.endsWith(".254") || ip.endsWith(".1"))) continue
                val celdas = linea.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                if (celdas.size < 2) continue
                val nombre = celdas.firstOrNull { c ->
                    val cl = c.lowercase()
                    !ipRe.containsMatchIn(c) && !macRe.containsMatchIn(c) &&
                        !interfazRe.matches(c) && cl !in estados &&
                        c.length in 2..40 &&
                        !cl.contains("dispositivo") && !cl.contains("nombre") &&
                        !cl.contains("host") && !cl.contains("interfaz") &&
                        !cl.contains("interface") && !cl.contains("estado") &&
                        !cl.contains("status") && !cl.contains("dirección") &&
                        !cl.contains("direccion") && !cl.contains("mac")
                } ?: continue
                val bajo = linea.lowercase()
                val banda = when {
                    interfaz == "wlan1" || bajo.contains("5 ghz") || bajo.contains("5ghz") ||
                        bajo.contains("ssid5") || bajo.contains("5g") -> "5 GHz"
                    interfaz == "wlan0" || bajo.contains("2.4") || bajo.contains("ssid1") -> "2.4 GHz"
                    (interfaz != null && interfaz.startsWith("eth")) ||
                        bajo.contains("ethernet") || bajo.contains("cable") -> "Cable"
                    else -> bandaSeccion ?: "WiFi"
                }
                val activo = !listOf("inactivo", "inactive", "desconectado", "disconnected", "offline")
                    .any { bajo.contains(it) }
                val clave = (mac?.lowercase() ?: nombre.lowercase()) + (ip ?: "")
                val ssidFila = celdas.firstOrNull { Regex("(?i)^ssid\\d+$").matches(it) }
                resultado[clave] = Dispositivo(nombre, inferirTipo(nombre), banda, ip, activo,
                    interfaz = interfaz, ssid = ssidFila ?: ssidSeccion)
            }
        }
        return resultado.values.sortedWith(compareByDescending<Dispositivo> { it.activo }.thenBy { it.nombre.lowercase() })
    }


    private fun siNo(texto: String, etiquetas: List<String>): Boolean? {
        val v = valorTras(texto, etiquetas)?.lowercase() ?: return null
        return when {
            listOf("on", "activado", "activo", "conectado", "habilitado", "sí", "si").any { v.contains(it) } -> true
            listOf("off", "desactivado", "inactivo", "desconectado", "deshabilitado", "no").any { v.contains(it) } -> false
            else -> null
        }
    }

    private fun ipPublica(texto: String): String? =
        Regex("\\b(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})\\b").findAll(texto)
            .map { it.value }.firstOrNull { !it.startsWith("192.168.") && !it.startsWith("10.") && it != "0.0.0.0" && !it.endsWith(".255") }

    // ---- 0.3.3: valores en variables JS, etiquetas pintadas por translate.js ----
    // Diagnóstico real 0.3.2: wan_status.cgi?gpon 200 sin etiquetas,
    // vars gpon_status/rxsignal/txsignal/to_dbm/to_V/to_A/to_T/
    // rxPowLow/rxPowUp; WAN solo etiquetas BRAS, vars wan_conns/
    // uplink_status/bras_info. El HTML crudo no trae el español.

    /** Valor crudo asignado a una variable JS (objeto, arreglo, cadena,
     *  número o expresión), respetando comillas y llaves anidadas. */
    fun asignacionJs(html: String, nombre: String): String? {
        val re = Regex("(?i)\\b(?:var|let|const)\\s+" + Regex.escape(nombre) + "\\s*=\\s*")
        val m = re.find(html) ?: Regex("(?i)(?<![\\w.])" + Regex.escape(nombre) + "\\s*=\\s*(?!=)")
            .find(html) ?: return null
        var i = m.range.last + 1
        val inicio = i
        var nivel = 0
        var comilla: Char? = null
        while (i < html.length) {
            val c = html[i]
            if (comilla != null) {
                if (c == '\\') i++
                else if (c == comilla) comilla = null
            } else when (c) {
                '"', '\'' -> comilla = c
                '[', '{', '(' -> nivel++
                ']', '}', ')' -> if (nivel == 0) return html.substring(inicio, i).trim() else nivel--
                ';', '\n' -> if (nivel == 0) return html.substring(inicio, i).trim()
            }
            i++
        }
        return html.substring(inicio).trim().takeIf { it.isNotEmpty() }
    }

    private fun numerosJs(texto: String): List<Double> =
        Regex("-?\\d+(?:[.,]\\d+)?").findAll(texto)
            .mapNotNull { it.value.replace(',', '.').toDoubleOrNull() }.toList()

    private fun cadenasJs(texto: String): List<String> =
        Regex("[\"']([^\"'\\n]{0,120})[\"']").findAll(texto).map { it.groupValues[1] }.toList()

    /** Campo de objeto JS por clave: valor cadena o número tras `clave:`/`clave=`. */
    private fun campoJs(texto: String, claves: List<String>): String? {
        for (clave in claves) {
            // (?<![\w]) evita que SSID coincida dentro de BSSID o
            // Active dentro de LastActiveTime (0.5.0).
            val re = Regex("(?i)(?<![\\w])[\"']?" + Regex.escape(clave) +
                "[\"']?\\s*[:=]\\s*(?:[\"']([^\"']{1,80})[\"']|(-?\\d+(?:[.,]\\d+)?))")
            val m = re.find(texto) ?: continue
            return (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
        }
        return null
    }

    /**
     * dBm desde variable JS. Directo si ya viene en rango óptico
     * (-40..10). Solo convierte crudos cuando la expresión lo dice
     * (to_dbm(...)) o el crudo es inequívoco: centésimas/milésimas de
     * dB con signo, o potencia DDM en 0.1 µW (10·log10(raw·0.0001 mW)).
     * Si no reconoce, null: no se inventa el valor.
     */
    private fun dbmJs(crudo: String?): Double? {
        if (crudo.isNullOrBlank()) return null
        val conUnidad = Regex("(-?\\d+(?:[.,]\\d+)?)\\s*dBm", RegexOption.IGNORE_CASE)
            .find(crudo)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        if (conUnidad != null && conUnidad in -40.0..10.0) return conUnidad
        val n = numerosJs(crudo).firstOrNull() ?: return null
        val esConversion = crudo.contains("to_dbm", true)
        return when {
            n in -40.0..10.0 -> n
            esConversion && n in -40000.0..-4000.0 -> n / 1000.0
            esConversion && n in -4000.0..-400.0 -> n / 100.0
            esConversion && n in 11.0..1000.0 -> n / 100.0
            esConversion && n in 1000.0..100000.0 ->
                Math.round(10 * Math.log10(n * 0.0001) * 100) / 100.0
            else -> null
        }?.takeIf { it in -40.0..10.0 }
    }

    private fun temperaturaJs(crudo: String?): String? {
        if (crudo.isNullOrBlank()) return null
        val n = numerosJs(crudo).firstOrNull() ?: return null
        val celsius = when {
            n in -40.0..125.0 -> n
            crudo.contains("to_T", true) && n in 1000.0..32000.0 -> n / 256.0
            else -> return null
        }
        return String.format(java.util.Locale.US, "%.2f °C", celsius)
    }

    /** Entero escalado: voltaje a µV y corriente a µA según magnitud. */
    private fun enteroEscaladoJs(crudo: String?, factorCrudo: Double): String? {
        if (crudo.isNullOrBlank()) return null
        val n = numerosJs(crudo).firstOrNull() ?: return null
        // Voltaje ya convertido vive en millones de µV y corriente en
        // decenas de miles de µA; por debajo, es crudo DDM y se escala.
        val umbralConvertido = if (factorCrudo >= 100.0) 100000.0 else 10000.0
        val valor = when {
            n >= umbralConvertido -> n
            n in 1.0..umbralConvertido -> n * factorCrudo
            else -> return null
        }
        return valor.toLong().toString()
    }

    data class FibraJs(val rx: Double?, val tx: Double?, val temperatura: String?,
                       val corrienteUa: String?, val voltajeUv: String?,
                       val umbralInf: Double?, val umbralSup: Double?,
                       val estado: String? = null, val errores: String? = null)

    // ---- 0.3.4: parser exacto de gpon_status (evidencia de consola) ----
    // Josué aportó desde DevTools el objeto real: RXPower/TXPower son
    // potencia óptica en centésimas de µW, TransceiverTemperature va
    // en 1/256 °C, BiasCurrent en unidades de 2 µA y SupplyVottage
    // (typo del firmware) en centésimas de volt. Verificado contra la
    // tabla renderizada: 2180 -> -16.62 dBm, 171759 -> 2.35 dBm,
    // 11110/256 = 43.40 °C, 5217*2 = 10434 µA, 32500*100 = 3250000 µV.
    // rxsignal={rx_val:1490} y txsignal={tx_val:1310} son longitudes
    // de onda en nm, NO potencias: nunca se parsean como dBm.
    // SerialNumber y MACAddress no se leen ni se muestran.

    /** Potencia DDM en centésimas de µW -> dBm. */
    private fun potenciaDbm(crudo: String?): Double? {
        val n = crudo?.let { numerosJs(it).firstOrNull() } ?: return null
        if (n <= 0.0) return null
        val dbm = 10 * Math.log10(n / 100.0 / 1000.0)
        return (Math.round(dbm * 100) / 100.0).takeIf { it in -40.0..10.0 }
    }

    /** Umbral ya en dBm, con parte decimal separada (RXPowerLowerDec). */
    private fun umbralDbm(entero: String?, decimal: String?): Double? {
        val e = entero?.let { numerosJs(it).firstOrNull() } ?: return null
        val d = decimal?.let { numerosJs(it).firstOrNull() } ?: 0.0
        val signo = if (e < 0) -1.0 else 1.0
        return (e + signo * Math.abs(d) / 100.0).takeIf { it in -40.0..10.0 }
    }

    /** Fibra desde gpon_status/rxsignal/txsignal en objeto, arreglo
     *  posicional (orden de la tabla verificada, sin serie), cadena con
     *  separadores o variables sueltas. */
    fun fibraJs(html: String): FibraJs {
        val estado = asignacionJs(html, "gpon_status")
        // rxsignal/txsignal solo si traen dBm explícito o número en
        // rango óptico; el objeto {rx_val:1490} es longitud de onda.
        var rx = asignacionJs(html, "rxsignal")
            ?.takeUnless { it.contains("rx_val") }?.let { dbmJs(it) }
        var tx = asignacionJs(html, "txsignal")
            ?.takeUnless { it.contains("tx_val") }?.let { dbmJs(it) }
        var temp: String? = null
        var corriente: String? = null
        var voltaje: String? = null
        var estadoOptico: String? = null
        var erroresOpticos: String? = null
        var umbralInfExacto: Double? = null
        var umbralSupExacto: Double? = null
        if (estado != null) {
            // Exacto primero (0.3.4): nombres reales de gpon_status.
            rx = potenciaDbm(campoJs(estado, listOf("RXPower"))) ?: rx
            tx = potenciaDbm(campoJs(estado, listOf("TXPower"))) ?: tx
            temp = campoJs(estado, listOf("TransceiverTemperature"))
                ?.let { numerosJs(it).firstOrNull() }
                ?.let { String.format(java.util.Locale.US, "%.2f °C", it / 256.0) }
            corriente = campoJs(estado, listOf("BiasCurrent"))
                ?.let { numerosJs(it).firstOrNull() }
                ?.let { (it * 2).toLong().toString() }
            voltaje = campoJs(estado, listOf("SupplyVottage", "SupplyVoltage"))
                ?.let { numerosJs(it).firstOrNull() }
                ?.let { (it * 100).toLong().toString() }
            umbralInfExacto = umbralDbm(campoJs(estado, listOf("RXPowerLower")),
                campoJs(estado, listOf("RXPowerLowerDec")))
            umbralSupExacto = umbralDbm(campoJs(estado, listOf("RXPowerUpper")),
                campoJs(estado, listOf("RXPowerUpperDec")))
            estadoOptico = campoJs(estado, listOf("Status"))
            val fec = campoJs(estado, listOf("FECError"))
            val hec = campoJs(estado, listOf("HECError"))
            val drop = campoJs(estado, listOf("DropPackets"))
            if (fec != null || hec != null || drop != null)
                erroresOpticos = "FEC ${fec ?: "sin dato"} · HEC ${hec ?: "sin dato"}" +
                    " · descartados ${drop ?: "sin dato"}"
            rx = rx ?: dbmJs(campoJs(estado, listOf("rxsignal", "rxSignal", "rxPower",
                "rx_power", "rx", "receivePower", "receivedPower", "opticalRx")))
            tx = tx ?: dbmJs(campoJs(estado, listOf("txsignal", "txSignal", "txPower",
                "tx_power", "tx", "transmitPower", "transmittedPower", "opticalTx")))
            temp = temp ?: temperaturaJs(campoJs(estado, listOf("temperature", "temp", "temperatura")))
            corriente = corriente ?: enteroEscaladoJs(campoJs(estado,
                listOf("laserCurrent", "current", "corriente")), 2.0)
            voltaje = voltaje ?: enteroEscaladoJs(campoJs(estado,
                listOf("voltage", "voltaje", "vcc")), 100.0)
            if (rx == null && tx == null) {
                // Arreglo/cadena posicional: [serie, corriente, voltaje,
                // temperatura, RX, TX, umbralInf, umbralSup] según la
                // tabla real verificada. Solo si el patrón encaja.
                val tokens = if (estado.trimStart().startsWith("["))
                    estado.trim().removeSurrounding("[", "]")
                        .split(",").map { it.trim().trim('"', '\'') }
                else cadenasJs(estado).flatMap { it.split(Regex("[;|]")) }
                    .map { it.trim() }.filter { it.isNotEmpty() }
                if (tokens.size >= 6) {
                    val posRx = dbmJs(tokens.getOrNull(4))
                    val posTx = dbmJs(tokens.getOrNull(5))
                    if (posRx != null && posRx in -35.0..-5.0 && posTx != null) {
                        rx = posRx; tx = posTx
                        corriente = corriente ?: enteroEscaladoJs(tokens.getOrNull(1), 2.0)
                        voltaje = voltaje ?: enteroEscaladoJs(tokens.getOrNull(2), 100.0)
                        temp = temp ?: temperaturaJs(tokens.getOrNull(3))
                    }
                }
            }
        }
        return FibraJs(rx, tx, temp, corriente, voltaje,
            umbralInfExacto ?: dbmJs(asignacionJs(html, "rxPowLow")),
            umbralSupExacto ?: dbmJs(asignacionJs(html, "rxPowUp")),
            estadoOptico, erroresOpticos)
    }

    data class WanJs(val estado: String?, val tipo: String?, val ip: String?,
                     val gateway: String?, val dns: String?, val uptime: String?,
                     val internetOk: Boolean?)

    // ---- 0.4.0 sección 2: Internet/WAN ----
    // Diagnóstico real de Josué (0.3.4): wan_conns:arreglo[147]
    // posicional, uplink_status:objeto{ConnectionStat},
    // bras_info:arreglo[0]; el diagnóstico decía WAN Connected pero la
    // tarjeta Internet decía «sin conexión»: tablero() dejaba que un
    // falso negativo de literales del panel (disconnected/sin conexión
    // en scripts) pisara el estado WAN real. Ahora manda la variable.
    // Sin evidencia de posiciones concretas en el arreglo de 147, no
    // se asignan gateway/DNS por posición: solo campos con nombre o
    // tokens inequívocos (Connected/PPPoE/IP pública/tiempo).

    /** Tokens de primer nivel de un arreglo JS, respetando comillas. */
    private fun tokensArregloJs(texto: String): List<String> {
        val t = texto.trim()
        if (!t.startsWith("[")) return emptyList()
        val interior = t.removePrefix("[").removeSuffix("]")
        val salida = mutableListOf<String>(); val actual = StringBuilder()
        var nivel = 0; var comilla: Char? = null
        for (c in interior) {
            if (comilla != null) {
                actual.append(c)
                if (c == comilla) comilla = null
            } else when (c) {
                '"', '\'' -> { comilla = c; actual.append(c) }
                '[', '{', '(' -> { nivel++; actual.append(c) }
                ']', '}', ')' -> { nivel--; actual.append(c) }
                ',' -> if (nivel == 0) { salida.add(actual.toString().trim()); actual.clear() }
                       else actual.append(c)
                else -> actual.append(c)
            }
        }
        if (actual.isNotBlank()) salida.add(actual.toString().trim())
        return salida
    }

    private fun estadoWanDe(valor: String?): Pair<String?, Boolean?> {
        val v = valor?.trim()?.trim('"', '\'')?.lowercase() ?: return null to null
        return when (v) {
            "connected", "conectado", "activo", "active", "on", "up", "1", "true" ->
                "Conectado" to true
            "disconnected", "desconectado", "inactivo", "inactive", "off", "down", "0", "false" ->
                "Sin conexión" to false
            else -> null to null
        }
    }

    /** WAN desde uplink_status{ConnectionStat} y wan_conns posicional. */
    fun wanJs(html: String): WanJs {
        val uplink = asignacionJs(html, "uplink_status")
        val conns = asignacionJs(html, "wan_conns")
        if (uplink == null && conns == null)
            return WanJs(null, null, null, null, null, null, null)
        val texto = listOfNotNull(uplink, conns).joinToString("\n")
        // 1) ConnectionStat manda: es el estado del enlace.
        var (estado, ok) = estadoWanDe(uplink?.let {
            campoJs(it, listOf("ConnectionStat", "connectionStat", "ConnectionStatus"))
        })
        val tokens = conns?.let { tokensArregloJs(it) } ?: emptyList()
        val cadenas = tokens.map { it.trim().trim('"', '\'') }
        // 2) Token de estado inequívoco dentro del arreglo posicional.
        if (estado == null) {
            for (c in cadenas) {
                val (e, o) = estadoWanDe(c)
                if (e != null) { estado = e; ok = o; break }
            }
        }
        // 3) Campos con nombre en objeto (respaldo 0.3.3).
        if (estado == null) {
            val (e, o) = estadoWanDe(campoJs(texto, listOf("status", "estado",
                "state", "wanStatus", "connectionStatus", "serviceStatus")))
            estado = e; ok = o
        }
        val tipo = campoJs(texto, listOf("connectionType", "wanType", "type", "tipo"))
            ?.takeIf { it.contains("PPPoE", true) || it.contains("DHCP", true) }
            ?: cadenas.firstOrNull { it.equals("PPPoE", true) || it.equals("DHCP", true) }
                ?.uppercase()?.replace("PPPOE", "PPPoE")
            ?: when {
                texto.contains("PPPoE", true) -> "PPPoE"
                texto.contains("DHCP", true) -> "DHCP"
                else -> null
            }
        fun ipCampo(claves: List<String>) = campoJs(texto, claves)
            ?.let { Regex("\\d{1,3}(?:\\.\\d{1,3}){3}").find(it)?.value }
        // IP pública: primer token IP no privada del arreglo; gateway y
        // DNS solo con campo nombrado, nunca por posición adivinada.
        val ip = ipCampo(listOf("wanIp", "ipAddress", "ip", "address"))
            ?: cadenas.firstNotNullOfOrNull { c ->
                Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$").find(c)?.value
                    ?.takeIf { !it.startsWith("192.168.") && !it.startsWith("10.") &&
                        it != "0.0.0.0" && !it.endsWith(".255") }
            } ?: ipPublica(texto)
        val uptime = campoJs(texto, listOf("uptime", "upTime", "onlineTime",
            "connectionTime", "tiempoActividad"))
            ?.takeIf { v -> v.any { it.isDigit() } }
            ?: cadenas.firstOrNull { c ->
                c.contains("hora", true) || c.contains("minuto", true) ||
                Regex("^\\d+:\\d{2}(:\\d{2})?$").matches(c)
            }
        return WanJs(estado, tipo, ip,
            ipCampo(listOf("gateway", "defaultGateway", "puertaEnlace")),
            ipCampo(listOf("dns", "dns1", "primaryDns", "dnsPrimario")),
            uptime, ok)
    }

    // ---- 0.5.0 sección 3: dispositivos/WiFi desde device_cfg ----
    // Diagnóstico completo de Josué en 0.4.3 (26-dic-2026): las 4
    // páginas útiles llegaron rápidas, fibra -16.6 dBm e Internet
    // Conectado PPPoE, pero WiFi/dispositivos seguían en construcción.
    // La causa: devicelist es expresion(16) con 0 elementos, NO es la
    // lista. La lista real es device_cfg: arreglo[19] de objetos con
    // _oid, HostName, IPAddress, MACAddress, Active, InterfaceType,
    // AddressSource, LeaseTimeRemaining y X_ALU_COM_LastActiveTime;
    // interfaces wlan0×2 reconocidas en el diagnóstico. wlan_ssid son
    // 8 objetos {SSID, BSSID, ...} y lan_wlan_Name trae LAN0-3 y
    // WLAN0-9. Nombre/IP/SSID solo se muestran en el teléfono de
    // Josué: nunca en diagnóstico, documentación ni fixtures reales.

    data class DispositivosJs(val lista: List<Dispositivo>?, val motivo: String?,
                              val conteo24: Int?, val conteo5: Int?,
                              val conteoCable: Int?, val ssid: String?,
                              val ssid5: String? = null,
                              val conteoSinBanda: Int? = null)

    // 0.4.2: elementos de primer nivel de devicelist en sus formas
    // posibles (objetos, arreglos posicionales, cadenas con
    // separadores u objeto-mapa), sin exigir una sola forma.
    private fun elementosJs(crudo: String): List<String> {
        val t = crudo.trim()
        return when {
            t.startsWith("[") -> tokensArregloJs(t).filter { it.isNotBlank() }
            t.startsWith("{") -> {
                // Objeto-mapa: valores de primer nivel que sean objeto/arreglo
                val interior = t.removePrefix("{").removeSuffix("}")
                val partes = mutableListOf<String>(); val actual = StringBuilder()
                var nivel = 0; var comilla: Char? = null
                for (c in interior) {
                    if (comilla != null) { actual.append(c); if (c == comilla) comilla = null }
                    else when (c) {
                        '"', '\'' -> { comilla = c; actual.append(c) }
                        '[', '{', '(' -> { nivel++; actual.append(c) }
                        ']', '}', ')' -> { nivel--; actual.append(c) }
                        ',' -> if (nivel == 0) { partes.add(actual.toString()); actual.clear() }
                               else actual.append(c)
                        else -> actual.append(c)
                    }
                }
                if (actual.isNotBlank()) partes.add(actual.toString())
                val valores = partes.map { it.substringAfter(":", it).trim() }
                if (valores.any { it.startsWith("{") || it.startsWith("[") }) valores
                else listOf(t) // un solo dispositivo como objeto
            }
            t.startsWith("\"") || t.startsWith("'") ->
                cadenasJs(t).flatMap { it.split(Regex("[;\\n]")) }
                    .map { it.trim() }.filter { it.isNotEmpty() }
            else -> emptyList()
        }
    }

    /**
     * Banda exacta por InterfaceType (0.5.0): wlan0/wl0/SSID1 = 2.4
     * GHz, wlan1/wl1/SSID5 o 5 GHz/802.11ac = 5 GHz, eth/lan numerado
     * o Ethernet = Cable. Cualquier otra interfaz (wlan2+, rutas del
     * panel, vacío) queda «Sin banda»: se cuenta aparte y nunca se
     * inventa su banda.
     */
    private fun bandaExacta(interfaz: String?, tipoConexion: String = ""): String {
        val i = interfaz?.lowercase()?.trim()
            ?.replace(Regex("[\\s_-]+"), "") ?: ""
        val tc = tipoConexion.lowercase()
        fun es(vararg nombres: String) = nombres.any { i == it || i.endsWith(".$it") }
        return when {
            es("wlan1", "wl1", "ssid5") || i.contains("5ghz") ||
                i.contains("802.11ac") || tc.contains("5 ghz") ||
                tc.contains("5ghz") || tc.contains("802.11ac") -> "5 GHz"
            es("wlan0", "wl0", "ssid1") || i.contains("2.4ghz") ||
                i.contains("802.11b") || i.contains("802.11g") ||
                tc.contains("2.4") -> "2.4 GHz"
            i.matches(Regex("eth\\d*")) || i.matches(Regex("lan\\d+")) ||
                i.contains("ethernet") || tc.contains("ethernet") ||
                tc.contains("cable") -> "Cable"
            else -> "Sin banda"
        }
    }

    /** Respaldo devicelist (0.4.x): sin clasificar = WiFi genérico. */
    private fun bandaDe(interfaz: String?, tipoConexion: String): String =
        bandaExacta(interfaz, tipoConexion).let {
            if (it == "Sin banda") "WiFi" else it
        }

    private fun activoDe(estado: String?): Boolean =
        estado?.lowercase()?.trim() !in listOf("0", "false", "inactive", "inactivo",
            "disconnected", "desconectado", "offline", "down")

    /** Activo exacto de device_cfg: solo con Active positivo explícito. */
    private fun activoExacto(estado: String?): Boolean =
        estado?.lowercase()?.trim() in listOf("1", "true", "active", "activo",
            "connected", "conectado", "online", "up", "yes", "si", "sí")

    /**
     * SSID 2.4/5 desde wlan_ssid (0.5.0): 8 objetos {SSID, BSSID,...};
     * el primero es la red 2.4 principal y el quinto (SSID5, según el
     * mapa del panel: SSID1-4 en 2.4 y SSID5 en 5 GHz) la de 5 GHz.
     * Solo para mostrar en el teléfono; el diagnóstico nunca los trae.
     * Un valor con forma de MAC/IP no es SSID y se descarta.
     */
    private fun ssidsWlan(html: String): Pair<String?, String?> {
        val crudo = asignacionJs(html, "wlan_ssid") ?: return null to null
        fun limpio(v: String?): String? = v?.trim()?.takeIf { it.isNotBlank() }
            ?.takeUnless {
                Regex("(?i)^[0-9a-f]{2}([:-][0-9a-f]{2}){5}$").matches(it) ||
                    Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$").matches(it)
            }
        val elementos = elementosJs(crudo)
        val objetos = elementos.filter { it.trim().startsWith("{") }
        if (objetos.isNotEmpty()) {
            val ssids = objetos.map { limpio(campoJs(it, listOf("SSID", "Ssid", "ssid"))) }
            return ssids.firstOrNull { it != null } to
                if (ssids.size >= 5) ssids[4] else null
        }
        val cadenas = cadenasJs(crudo).mapNotNull { limpio(it) }
        return cadenas.firstOrNull() to
            if (cadenas.size >= 5) cadenas[4] else null
    }

    /**
     * Parser exacto de device_cfg (0.5.0). Devuelve null si la
     * variable no viene o ningún elemento trae claves de host (para
     * caer al respaldo devicelist); arreglo vacío es 0 real.
     * La MAC solo se usa en memoria para deduplicar: no se guarda en
     * el dispositivo, la caché ni el diagnóstico.
     */
    private fun dispositivosDeviceCfg(html: String, ssid24: String?,
                                      ssid5: String?): DispositivosJs? {
        val crudo = asignacionJs(html, "device_cfg") ?: return null
        val elementos = elementosJs(crudo)
        val objetos = elementos.filter { it.trim().startsWith("{") }
        if (objetos.isEmpty()) {
            return if (crudo.trim().startsWith("[") && elementos.isEmpty())
                DispositivosJs(emptyList(), null, 0, 0, 0, ssid24, ssid5, 0)
            else null
        }
        val clavesHost = listOf("_oid", "HostName", "IPAddress",
            "MACAddress", "Active", "InterfaceType")
        fun esHost(el: String) = clavesHost.any { clave ->
            Regex("(?i)[\"']?" + Regex.escape(clave) + "[\"']?\\s*[:=]")
                .containsMatchIn(el)
        }
        val hosts = objetos.filter { esHost(it) }
        if (hosts.isEmpty()) return null
        val porClave = linkedMapOf<String, Dispositivo>()
        hosts.forEachIndexed { indice, el ->
            val nombreCrudo = campoJs(el, listOf("HostName", "Hostname",
                "hostName"))?.trim()
            val nombre = nombreCrudo?.takeIf {
                it.isNotBlank() && !it.startsWith("Unknown", true)
            } ?: "Dispositivo"
            val ip = campoJs(el, listOf("IPAddress", "IpAddress"))
                ?.let { Regex("\\d{1,3}(?:\\.\\d{1,3}){3}").find(it)?.value }
            val interfaz = campoJs(el, listOf("InterfaceType",
                "interfaceType"))?.lowercase()?.trim()
            val banda = bandaExacta(interfaz)
            val disp = Dispositivo(nombre, inferirTipo(nombreCrudo ?: ""),
                banda, ip, activoExacto(campoJs(el, listOf("Active"))),
                interfaz = interfaz,
                ssid = when (banda) {
                    "2.4 GHz" -> ssid24; "5 GHz" -> ssid5; else -> null
                })
            val mac = campoJs(el, listOf("MACAddress"))
                ?.lowercase()?.takeIf { it.isNotBlank() }
            val clave = mac ?: ip?.let { "$it|${nombre.lowercase()}" }
                ?: campoJs(el, listOf("_oid")) ?: "indice-$indice"
            val previo = porClave[clave]
            if (previo == null || (disp.activo && !previo.activo))
                porClave[clave] = disp
        }
        val lista = porClave.values.sortedWith(
            compareByDescending<Dispositivo> { it.activo }
                .thenBy { it.nombre.lowercase() })
        val activos = lista.filter { it.activo }
        val sinBanda = activos.count { it.banda == "Sin banda" }
        val motivos = mutableListOf<String>()
        if (sinBanda > 0) {
            val interfaces = activos.filter { it.banda == "Sin banda" }
                .map { d -> d.interfaz?.takeIf {
                    it.matches(Regex("[a-z]{2,12}\\d{0,2}")) } ?: "otra" }
                .groupingBy { it }.eachCount().entries
                .joinToString(", ") { "${it.key}×${it.value}" }
            motivos.add("$sinBanda activo(s) sin banda clasificada " +
                "(interfaces: $interfaces); no se inventa su banda")
        }
        val noReconocidos = objetos.size - hosts.size
        if (noReconocidos > 0)
            motivos.add("$noReconocidos entrada(s) de device_cfg sin " +
                "claves de host reconocidas")
        return DispositivosJs(lista,
            motivos.joinToString("; ").ifEmpty { null },
            activos.count { it.banda == "2.4 GHz" },
            activos.count { it.banda == "5 GHz" },
            activos.count { it.banda == "Cable" },
            ssid24, ssid5, sinBanda)
    }

    fun dispositivosJs(html: String): DispositivosJs {
        val (ssid, ssid5) = ssidsWlan(html)
        // 0.5.0: device_cfg es la lista real; devicelist (expresión
        // vacía en el panel real) queda solo como respaldo.
        dispositivosDeviceCfg(html, ssid, ssid5)?.let { return it }
        val crudo = asignacionJs(html, "devicelist")
            ?: return DispositivosJs(null,
                "la página de dispositivos no entregó la lista " +
                "(device_cfg y devicelist ausentes)",
                null, null, null, ssid, ssid5)
        val elementos = elementosJs(crudo)
        val lista = mutableListOf<Dispositivo>()
        for (el in elementos) {
            val t = el.trim()
            if (t.startsWith("{")) {
                val nombre = campoJs(t, listOf("DeviceName", "deviceName", "HostName",
                    "hostName", "Hostname", "Name", "name", "Alias", "alias"))
                    ?.takeIf { it.isNotBlank() }
                val ip = campoJs(t, listOf("IPAddress", "ipAddress", "IpAddress",
                    "IPAddr", "ipAddr", "IP", "ip"))
                    ?.let { Regex("\\d{1,3}(?:\\.\\d{1,3}){3}").find(it)?.value }
                val interfaz = campoJs(t, listOf("src_intf", "srcIntf",
                    "source_interface", "SourceInterface", "Interface",
                    "interface", "InterfaceName", "interfaceName", "IfName",
                    "ifName", "AccessPoint", "accessPoint", "SSIDIndex",
                    "ssidIndex", "ConnectionInterface"))?.lowercase()
                val tipoConexion = campoJs(t, listOf("ConnectionType",
                    "connectionType", "ConnType", "Type", "type", "Band",
                    "band", "Radio", "radio"))?.lowercase() ?: ""
                // Sin nombre pero con IP/interfaz también es dispositivo;
                // el nombre se muestra genérico, no se inventa identidad.
                if (nombre == null && ip == null && interfaz == null) continue
                val estado = campoJs(t, listOf("Status", "status", "Active",
                    "active", "State", "state", "Online", "online"))
                lista.add(Dispositivo(nombre ?: "Dispositivo", inferirTipo(nombre ?: ""),
                    bandaDe(interfaz, tipoConexion), ip, activoDe(estado),
                    interfaz = interfaz, ssid = ssid))
            } else {
                // Arreglo posicional o cadena con separadores: se acepta
                // solo con interfaz wlan/eth reconocible o IP, para no
                // contar basura como dispositivos.
                val tokens = if (t.startsWith("[")) tokensArregloJs(t)
                    .map { it.trim().trim('"', '\'') }
                else t.trim('"', '\'').split(Regex("[,|\\t]")).map { it.trim() }
                val interfaz = tokens.firstOrNull {
                    it.lowercase() in listOf("wlan0", "wlan1", "wl0", "wl1",
                        "ssid1", "ssid5") || it.lowercase().matches(Regex("eth\\d+"))
                }?.lowercase()
                val ip = tokens.firstNotNullOfOrNull {
                    Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$").find(it)?.value }
                if (interfaz == null && ip == null) continue
                val mac = Regex("(?i)^[0-9a-f]{2}([:-][0-9a-f]{2}){5}$")
                val nombre = tokens.filter { tok ->
                    tok.isNotBlank() && tok.lowercase() != interfaz && tok != ip &&
                    !mac.matches(tok) && tok.lowercase() !in listOf(
                        "active", "inactive", "connected", "disconnected",
                        "ethernet", "wifi", "wireless", "1", "0", "true", "false")
                }.maxByOrNull { it.length } ?: "Dispositivo"
                val estado = tokens.firstOrNull { it.lowercase() in listOf(
                    "active", "inactive", "connected", "disconnected", "online", "offline") }
                lista.add(Dispositivo(nombre, inferirTipo(nombre),
                    bandaDe(interfaz, tokens.joinToString(" ")), ip,
                    activoDe(estado), interfaz = interfaz, ssid = ssid))
            }
        }
        if (lista.isEmpty()) return DispositivosJs(null,
            "device_cfg no trajo hosts y devicelist llegó " +
            "(${elementos.size} elementos) pero su formato aún no se reconoce",
            null, null, null, ssid, ssid5)
        val activos = lista.filter { it.activo }
        // Banda sin clasificar (WiFi genérico) impide conteo por banda
        // seguro: se reporta total en la lista y tarjetas en construcción.
        val sinBanda = activos.any { it.banda == "WiFi" }
        val interfaces = activos.groupingBy { it.interfaz ?: "sin interfaz" }
            .eachCount().entries.joinToString(", ") { "${it.key}×${it.value}" }
        return DispositivosJs(lista, if (sinBanda)
            "dispositivos leídos (${activos.size} activos), banda aún sin " +
            "clasificar; interfaces vistas: $interfaces" else null,
            if (sinBanda) null else activos.count { it.banda == "2.4 GHz" },
            if (sinBanda) null else activos.count { it.banda == "5 GHz" },
            if (sinBanda) null else activos.count { it.banda == "Cable" },
            ssid, ssid5,
            if (sinBanda) activos.count { it.banda == "WiFi" } else 0)
    }

    /** Tipo de una variable JS para diagnóstico, sin su valor. */
    private fun tipoJs(valor: String): String {
        val v = valor.trim()
        return when {
            v.startsWith("function") -> "funcion"
            v.startsWith("[") -> "arreglo[" + tokensArregloJs(v).size + "]"
            v.startsWith("{") -> "objeto{" + clavesJs(v).take(30)
                .joinToString(",") + "}"
            v.startsWith("\"") || v.startsWith("'") ->
                "cadena(" + v.trim('"', '\'').length + ")"
            v.matches(Regex("-?\\d+(?:[.,]\\d+)?")) -> "numero"
            v == "true" || v == "false" -> "booleano"
            v.contains("(") -> "expresion(" + v.length + ")"
            else -> "otro(" + v.length + ")"
        }
    }

    /**
     * Claves de un objeto JS, sin valores. Se descartan fragmentos
     * cortos hexadecimales (f, b4, fe80...): en el diagnóstico 0.4.3
     * eran pedazos de direcciones IPv6 dentro de cadenas, no claves,
     * y no deben salir del teléfono ni como fragmentos.
     */
    private fun clavesJs(objeto: String): List<String> =
        Regex("[\"']?([A-Za-z_]\\w{0,40})[\"']?\\s*:").findAll(objeto)
            .map { it.groupValues[1] }
            .filter { clave -> clave.length >= 3 &&
                !(clave.length <= 5 && clave.all { it in "0123456789abcdefABCDEF" }) }
            .distinct().toList()

    private fun conteoTipos(valores: List<String>): String =
        valores.groupingBy { tipoJs(it).substringBefore("[")
            .substringBefore("{").substringBefore("(") }
            .eachCount().entries.joinToString(", ") { "${it.key}×${it.value}" }
            .ifEmpty { "ninguno" }

    /** Categoría segura de un token WAN, sin revelar su valor. */
    private fun categoriaTokenWan(token: String): String {
        val t = token.trim().trim('"', '\'')
        val baja = t.lowercase()
        return when {
            t.isEmpty() -> "vacio"
            baja in listOf("connected", "conectado", "activo", "active") -> "estado-conectado"
            baja in listOf("disconnected", "desconectado", "inactivo") -> "estado-desconectado"
            baja == "pppoe" -> "PPPoE"
            baja == "dhcp" -> "DHCP"
            Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$").matches(t) -> when {
                t.startsWith("192.168.") || t.startsWith("10.") ||
                    t.startsWith("172.") -> "IP-privada"
                t == "255.255.255.0" || t.startsWith("255.") -> "mascara"
                else -> "IP-publica"
            }
            Regex("(?i)[0-9a-f]{2}([:-][0-9a-f]{2}){5}").matches(t) -> "MAC"
            baja.contains("hora") || baja.contains("minuto") ||
                Regex("^\\d+:\\d{2}(:\\d{2})?$").matches(t) -> "tiempo"
            t.startsWith("{") -> "objeto"
            t.startsWith("[") -> "arreglo"
            t.matches(Regex("-?\\d+(?:[.,]\\d+)?")) -> "numero"
            else -> "cadena(" + t.length + ")"
        }
    }

    /**
     * Estructura profunda sanitizada de las variables clave (0.4.2):
     * conteos, claves, tipos, longitudes e interfaces wlan0/wlan1/eth.
     * Nunca nombres, IP, MAC, SSID, serie ni valores de cadena.
     */
    fun estructuraProfunda(paginas: Map<String, String>): List<String> {
        val salida = mutableListOf<String>()
        for ((ruta, html) in paginas) {
            for (nombre in listOf("devicelist", "wlan_ssid", "device_cfg",
                "ethnum", "wlnum", "wan_conns", "uplink_status",
                "gpon_status", "DeviceStatus", "WanStatus", "device_info",
                "NetTopologyNum", "DevicesCartb", "NetTopologyCartb")) {
                val crudo = asignacionJs(html, nombre) ?: continue
                salida.add("Profunda $ruta $nombre: ${tipoJs(crudo)}")
                when (nombre) {
                    "devicelist" -> {
                        val elementos = elementosJs(crudo)
                        salida.add("Profunda $ruta devicelist elementos=" +
                            "${elementos.size} tipos: ${conteoTipos(elementos)}")
                        if (tipoJs(crudo).startsWith("expresion"))
                            salida.add("Profunda $ruta devicelist no es " +
                                "la lista (expresión); la lista real es " +
                                "device_cfg (0.5.0)")
                        val claves = elementos.filter { it.trim().startsWith("{") }
                            .flatMap { clavesJs(it) }
                        if (claves.isNotEmpty()) salida.add(
                            "Profunda $ruta devicelist claves: " +
                            claves.groupingBy { it }.eachCount().entries
                                .joinToString(", ") { "${it.key}×${it.value}" })
                        val interfaces = elementos.mapNotNull { el ->
                            campoJs(el, listOf("src_intf", "source_interface",
                                "Interface", "interface", "InterfaceName",
                                "IfName", "ifName", "AccessPoint"))
                                ?.lowercase()?.takeIf {
                                    it.matches(Regex("(wlan|wl|eth|lan|ssid)\\d+")) }
                                ?: Regex("(?i)\\b(wlan[01]|wl[01]|eth\\d+|ssid[15])\\b")
                                    .find(el)?.groupValues?.get(1)?.lowercase()
                        }
                        salida.add("Profunda $ruta devicelist interfaces: " +
                            interfaces.groupingBy { it }.eachCount().entries
                                .joinToString(", ") { "${it.key}×${it.value}" }
                                .ifEmpty { "ninguna reconocible" })
                        val conNombre = elementos.count {
                            campoJs(it, listOf("DeviceName", "HostName", "Name",
                                "name", "Alias")) != null }
                        val conIp = elementos.count {
                            Regex("\\d{1,3}(?:\\.\\d{1,3}){3}").containsMatchIn(it) }
                        val conMac = elementos.count {
                            Regex("(?i)[0-9a-f]{2}([:-][0-9a-f]{2}){5}")
                                .containsMatchIn(it) }
                        salida.add("Profunda $ruta devicelist con nombre=" +
                            "$conNombre, con IP=$conIp, con MAC=$conMac " +
                            "(solo conteos, sin valores)")
                        elementos.take(3).forEachIndexed { i, el ->
                            salida.add("Profunda $ruta devicelist[$i]: " +
                                tipoJs(el) + if (el.trim().startsWith("{"))
                                    " claves:tipo=" + clavesJs(el).joinToString(",") { k ->
                                        k + ":" + (campoJs(el, listOf(k))
                                            ?.let { v -> tipoJs("\"" + v + "\"")
                                                .replace("cadena", "valor") }
                                            ?: "presente")
                                    } else "")
                        }
                    }
                    "device_cfg" -> {
                        // 0.5.0: solo claves conocidas y conteos. Nada
                        // de clavesJs sobre el crudo: los fragmentos
                        // IPv6 de las cadenas se colaban como claves.
                        val elementos = elementosJs(crudo)
                            .filter { it.trim().startsWith("{") }
                        salida.add("Profunda $ruta device_cfg elementos=" +
                            "${elementos.size} objetos")
                        val conocidas = listOf("_oid", "HostName",
                            "IPAddress", "MACAddress", "Active",
                            "InterfaceType", "AddressSource",
                            "LeaseTimeRemaining",
                            "X_ALU_COM_LastActiveTime", "IPv6Address",
                            "isIpv6AddressExist",
                            "X_ALU_COM_NumberOfCurrentNATSession")
                        val presentes = conocidas.mapNotNull { clave ->
                            val n = elementos.count { el ->
                                Regex("(?i)[\"']?" + Regex.escape(clave) +
                                    "[\"']?\\s*[:=]").containsMatchIn(el) }
                            if (n > 0) "$clave×$n" else null
                        }
                        if (presentes.isNotEmpty()) salida.add(
                            "Profunda $ruta device_cfg claves conocidas: " +
                            presentes.joinToString(", "))
                        val disp = dispositivosDeviceCfg(html, null, null)
                        if (disp?.lista != null) {
                            val activos = disp.lista.count { it.activo }
                            salida.add("Profunda $ruta device_cfg " +
                                "reconocidos=${disp.lista.size} " +
                                "activos=$activos (2.4 GHz ${disp.conteo24}, " +
                                "5 GHz ${disp.conteo5}, cable " +
                                "${disp.conteoCable}, sin banda " +
                                "${disp.conteoSinBanda})")
                            val interfaces = disp.lista.map { d ->
                                d.interfaz?.takeIf {
                                    it.matches(Regex("[a-z]{2,12}\\d{0,2}"))
                                } ?: "otra" }
                                .groupingBy { it }.eachCount()
                            salida.add("Profunda $ruta device_cfg " +
                                "interfaces: " + interfaces.entries
                                    .joinToString(", ") { "${it.key}×${it.value}" })
                        } else salida.add("Profunda $ruta device_cfg " +
                            "sin hosts reconocidos")
                        salida.add("Profunda $ruta device_cfg con nombre=" +
                            elementos.count {
                                campoJs(it, listOf("HostName")) != null } +
                            ", con IP=" + elementos.count {
                                campoJs(it, listOf("IPAddress")) != null } +
                            ", con MAC=" + elementos.count {
                                campoJs(it, listOf("MACAddress")) != null } +
                            " (solo conteos, sin valores)")
                    }
                    "wlan_ssid" -> {
                        val elementos = elementosJs(crudo)
                        salida.add("Profunda $ruta wlan_ssid elementos=" +
                            "${elementos.size} tipos: " +
                            conteoTipos(elementos))
                        val conSsid = elementos.count {
                            campoJs(it, listOf("SSID")) != null }
                        val conBssid = elementos.count {
                            Regex("(?i)[\"']?BSSID[\"']?\\s*[:=]")
                                .containsMatchIn(it) }
                        salida.add("Profunda $ruta wlan_ssid con SSID=" +
                            "$conSsid, con BSSID=$conBssid " +
                            "(solo conteos, sin valores)")
                    }
                    "ethnum", "wlnum" -> {
                        val n = numerosJs(crudo).firstOrNull()
                        salida.add("Profunda $ruta $nombre valor=" +
                            if (n != null && n in 0.0..500.0 && n % 1.0 == 0.0)
                                n.toInt().toString() + " (conteo)"
                            else "no numérico pequeño")
                    }
                    "wan_conns" -> {
                        val tokens = tokensArregloJs(crudo)
                        salida.add("Profunda $ruta wan_conns tokens=${tokens.size} " +
                            "categorías por posición: " + tokens.mapIndexed { i, t ->
                                "$i:${categoriaTokenWan(t)}" }.joinToString(", "))
                    }
                    "uplink_status" -> {
                        val cs = campoJs(crudo, listOf("ConnectionStat",
                            "connectionStat", "ConnectionStatus"))
                        salida.add("Profunda $ruta uplink_status ConnectionStat=" +
                            when (estadoWanDe(cs).second) {
                                true -> "conectado"; false -> "desconectado"
                                null -> if (cs == null) "ausente" else "otro" })
                    }
                }
            }
        }
        return salida
    }

    /**
     * Estado por tarjeta para el diagnóstico (0.4.2): qué muestra cada
     * tarjeta y por qué quedó sin dato o en construcción.
     */
    fun estadoTarjetas(salud: Salud, dispositivos: List<Dispositivo>,
                       paginasUtiles: Set<String>,
                       fallos: Map<String, String>): List<String> {
        fun pagina(ruta: String): String = when {
            ruta in paginasUtiles -> "página útil"
            fallos[ruta] != null -> "página falló (${fallos[ruta]})"
            else -> "página no llegó"
        }
        val activos = dispositivos.count { it.activo }
        return listOf(
            "Tarjeta Fibra: " + (salud.rxDbm?.let { "RX %.1f dBm".format(it) }
                ?: "sin dato") + " · " + pagina("/wan_status.cgi?gpon") +
                if (salud.rxDbm == null && "/wan_status.cgi?gpon" in paginasUtiles)
                    " · RXPower no reconocido en gpon_status" else "",
            "Tarjeta Internet: " + when (salud.internetOk) {
                true -> "Conectado"; false -> "Sin conexión"; null -> "sin dato" } +
                (salud.wanTipo?.let { " · $it" } ?: "") + " · " +
                pagina("/show_wan_status.cgi?ipv4"),
            "Tarjeta WiFi 2.4 GHz: " + (salud.conteo24?.toString()
                ?: "en construcción") + " · " + pagina("/lan_status.cgi?wlan") +
                (salud.dispositivosMotivo?.let { " · $it" } ?: ""),
            "Tarjeta WiFi 5 GHz: " + (salud.conteo5?.toString()
                ?: "en construcción") + " · " + pagina("/lan_status.cgi?wlan") +
                (salud.dispositivosMotivo?.let { " · $it" } ?: ""),
            "Tarjeta Dispositivos: $activos activos de ${dispositivos.size} " +
                "reconocidos" +
                (salud.conteoSinBanda?.takeIf { it > 0 }
                    ?.let { " · $it sin banda" } ?: "") +
                " · " + pagina("/lan_status.cgi?wlan"),
            "Tarjeta Equipo: " + (salud.modelo ?: "modelo sin dato") +
                (salud.firmware?.let { " · firmware presente" } ?: "") +
                " · " + pagina("/overview.cgi") + " (opcional)")
    }

    /**
     * Redacción final del diagnóstico antes de copiarlo (0.4.2):
     * IP, MAC, serie y valores de password/token/nonce nunca salen.
     */
    fun sanitizarDiagnostico(lineas: List<String>): List<String> =
        lineas.map { linea ->
            var t = linea
            t = Regex("(?i)\\b[0-9a-f]{2}([:-][0-9a-f]{2}){5}\\b")
                .replace(t, "[MAC]")
            t = Regex("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b").replace(t, "[IP]")
            t = Regex("(?i)(password|passwd|pswd|token|nonce|csrf_token|csrf|session_id|sid)" +
                "(\\s*[:=]\\s*)(\"[^\"]*\"|'[^']*'|[^\\s,;\"']+)").replace(t, "$1$2***")
            t = Regex("(?i)(serialnumber|serial|serie)(\\s*[:=]\\s*)[^\\s,;\"']+")
                .replace(t, "$1$2***")
            // SSID con valor asignado nunca sale; «wlan_ssid elementos»
            // y «con SSID=3» (conteo) no se tocan.
            t = Regex("(?i)(?<![\\w])ssid(\\s*[:=]\\s*)[\"'][^\"']*[\"']")
                .replace(t, "SSID$1***")
            t
        }

    /**
     * Tablero Fase 2: cada página aporta lo suyo.
     * device_status=equipo, overview=visión general, gpon=fibra,
     * show_wan ipv4=WAN, lan_status?lan=SSID/estado LAN.
     */
    fun tablero(paginas: Map<String, String>): Salud {
        fun txt(ruta: String) = paginas[ruta]?.let { textoCompleto(it) } ?: ""
        val equipo = txt("/device_status.cgi")
        val general = txt("/overview.cgi")
        val gpon = txt("/wan_status.cgi?gpon")
        val wan = txt("/show_wan_status.cgi?ipv4")
        val lan = txt("/lan_status.cgi?lan")
        val todo = listOf(equipo, general, gpon, wan, lan).joinToString("\n")
        val base = salud(listOf(todo))
        // 0.3.1 etiquetas exactas verificadas en el panel real:
        // overview «Estado de Internet» = On; WAN «Estado del Servicio
        // WAN» = Activo. «Conectado» solo vive en el pie del marco y su
        // ausencia marcaba falso «sin conexión».
        val estadoInternet = valorTras(general, listOf("Estado de Internet"))?.lowercase()
        val estadoWanReal = valorTras(wan, listOf("Estado del Servicio WAN"))
        // 0.4.0: base.internetOk puede ser falso negativo por literales
        // de scripts (disconnected); solo etiquetas exactas aquí.
        val internetEtiquetas: Boolean? = when {
            estadoInternet == "on" || estadoWanReal?.lowercase() == "activo" -> true
            estadoInternet == "off" || estadoWanReal?.lowercase() in listOf("inactivo", "desactivado") -> false
            else -> null
        }
        val totalPanel = Regex("(?i)(?:dispositivos|devices)[^0-9]{0,30}(\\d{1,3})")
            .find(general)?.groupValues?.get(1)?.toIntOrNull()
        // 0.3.3: el HTML crudo no trae etiquetas; los valores viven en
        // variables JS y translate.js pinta el español en el navegador.
        val fibra = fibraJs(paginas["/wan_status.cgi?gpon"] ?: "")
        val wanVars = wanJs(paginas["/show_wan_status.cgi?ipv4"] ?: "")
        val dispJs = paginas["/lan_status.cgi?wlan"]?.let { dispositivosJs(it) }
        // La misma lectura que alimenta el diagnóstico alimenta la
        // tarjeta: WAN Connected nunca se muestra «sin conexión».
        val internetReal: Boolean? = wanVars.internetOk ?: internetEtiquetas
            ?: base.internetOk?.takeIf { it }
        return base.copy(
            rxDbm = fibra.rx ?: base.rxDbm,
            txDbm = fibra.tx ?: base.txDbm,
            internetOk = internetReal,
            firmware = valorTras(equipo, listOf("Versión de software", "Version de software",
                "Software Version", "Firmware", "Versión del firmware", "Version del firmware")),
            wanEstado = wanVars.estado ?: estadoWanReal ?: valorTras(wan, listOf("Estado de la conexión", "Estado de la conexion",
                "Connection Status", "Estado WAN")) ?: if (internetReal == true) "Conectado" else null,
            wanTipo = valorTras(wan, listOf("Modo de Conexión", "Modo de Conexion")) ?: wanVars.tipo ?: when {
                wan.contains("PPPoE", true) -> "PPPoE"
                wan.contains("DHCP", true) -> "DHCP"
                else -> null
            },
            wanIp = valorTras(wan, listOf("Dirección IP", "Direccion IP", "IP Address", "IP pública", "IP publica"))
                ?.let { Regex("\\d{1,3}(?:\\.\\d{1,3}){3}").find(it)?.value } ?: wanVars.ip ?: ipPublica(wan),
            wanGateway = valorTras(wan, listOf("Gateway", "Puerta de enlace", "Default Gateway"))
                ?.let { Regex("\\d{1,3}(?:\\.\\d{1,3}){3}").find(it)?.value } ?: wanVars.gateway,
            wanDns = valorTras(wan, listOf("DNS Primario", "DNS", "Servidor DNS", "DNS Server"))
                ?.let { Regex("\\d{1,3}(?:\\.\\d{1,3}){3}").find(it)?.value } ?: wanVars.dns,
            wifiOk = siNo(general, listOf("WiFi", "WLAN", "Inalámbrico", "Inalambrico")),
            voipOk = siNo(general, listOf("VoIP", "Voz", "Teléfono", "Telefono")),
            totalDispositivosPanel = totalPanel,
            ssid24 = valorTras(lan, listOf("SSID 2.4 GHz", "SSID 2.4GHz", "Red 2.4 GHz"))
                ?: dispJs?.ssid,
            ssid5 = valorTras(lan, listOf("SSID 5 GHz", "SSID 5GHz", "Red 5 GHz"))
                ?: dispJs?.ssid5,
            uptime = valorTras(wan, listOf("Tiempo de actividad")) ?: wanVars.uptime ?: base.uptime,
            temperaturaOptica = valorTras(gpon, listOf("Temperatura del Módulo Óptico", "Temperatura", "Temperature"))
                ?.let { Regex("-?\\d+[.,]\\d+|-?\\d+").find(it)?.value?.plus(" °C") } ?: fibra.temperatura,
            umbralInferiorDbm = numeroCerca(gpon, listOf("Valor Inferior del Umbral de Señal Óptica"))
                ?: fibra.umbralInf,
            umbralSuperiorDbm = numeroCerca(gpon, listOf("Valor Superior del Umbral de Señal Óptica"))
                ?: fibra.umbralSup,
            corrienteLaserUa = valorTras(gpon, listOf("Corriente del Láser del Módulo Óptico"))
                ?.let { Regex("\\d+").find(it)?.value } ?: fibra.corrienteUa,
            voltajeOpticoUv = valorTras(gpon, listOf("Voltaje del Módulo Óptico"))
                ?.let { Regex("\\d+").find(it)?.value } ?: fibra.voltajeUv,
            estadoOptico = fibra.estado,
            erroresOpticos = fibra.errores,
            conteo24 = dispJs?.conteo24,
            conteo5 = dispJs?.conteo5,
            conteoCable = dispJs?.conteoCable,
            conteoSinBanda = dispJs?.conteoSinBanda,
            dispositivosMotivo = dispJs?.motivo
                ?: "la página de dispositivos no respondió en esta lectura",
            errores = fibra.errores ?: base.errores
        )
    }

    /**
     * Estructura sanitizada por CGI para afinar el parser sin datos
     * sensibles: etiquetas de primera celda, títulos y nombres de
     * variables JS. Sin IP, MAC, SSID ni valores.
     */
    fun estructura(paginas: Map<String, String>): List<String> {
        val salida = mutableListOf<String>()
        val clave = listOf("gpon_status", "rxsignal", "txsignal", "rxPowLow",
            "rxPowUp", "wan_conns", "uplink_status", "bras_info",
            "devicelist", "wlan_ssid", "device_cfg", "ethnum", "wlnum",
            "DeviceStatus", "WanStatus", "device_info", "get_Nokia_WIFI",
            "NetTopologyNum", "DevicesCartb", "NetTopologyCartb")
        for ((ruta, html) in paginas) {
            // Etiquetas solo de primera celda de cada fila y sin
            // fragmentos de plantilla: reduce nombres de dispositivos.
            val etiquetas = linkedSetOf<String>()
            Regex("(?is)<tr[^>]*>(.*?)</tr>").findAll(html).forEach { fila ->
                Regex("(?is)<t[dh][^>]*>(.*?)</t[dh]>").find(fila.groupValues[1])
                    ?.let { m ->
                        val t = textoPlano(m.groupValues[1]).trim()
                        if (t.length in 2..60 && !t.any { it.isDigit() } &&
                            !t.contains("@") && !t.contains("+") &&
                            !t.contains("\"") && !t.contains("=") &&
                            etiquetas.size < 70) etiquetas.add(t)
                    }
            }
            salida.add("Estructura $ruta (${html.length} caracteres): etiquetas=" +
                etiquetas.joinToString(" | ").ifEmpty { "(ninguna en HTML crudo)" })
            val vars = Regex("(?i)\\bvar\\s+([A-Za-z_]\\w{1,40})").findAll(html)
                .map { it.groupValues[1] }.distinct().take(60).toList()
            if (vars.isNotEmpty()) {
                val conTipo = vars.map { n ->
                    n + ":" + (asignacionJs(html, n)?.let { tipoJs(it) } ?: "?") }
                conTipo.chunked(12).forEach { trozo ->
                    salida.add("Estructura $ruta vars JS: " + trozo.joinToString(", "))
                }
            }
            val presentes = clave.filter { asignacionJs(html, it) != null }
            val ausentes = clave.filter { it !in presentes }
            salida.add("Estructura $ruta vars clave presentes: " +
                presentes.joinToString(", ").ifEmpty { "ninguna" } +
                " · ausentes: " + ausentes.joinToString(", "))
        }
        salida.addAll(estructuraProfunda(paginas))
        return salida
    }

    /** Extrae el formulario de login: acción y nombres de campos usuario/contraseña y ocultos. */
    data class Formulario(val accion: String, val campoUsuario: String, val campoContrasena: String, val ocultos: Map<String, String>)

    fun formularioLogin(html: String): Formulario? {
        val formRe = Regex("(?is)<form[^>]*>(.*?)</form>")
        for (f in formRe.findAll(html)) {
            val bloque = f.value
            if (!bloque.lowercase().contains("password")) continue
            val accion = Regex("(?i)action\\s*=\\s*[\"']([^\"']*)[\"']").find(bloque)?.groupValues?.get(1) ?: ""
            var usuario: String? = null
            var contrasena: String? = null
            val ocultos = mutableMapOf<String, String>()
            for (input in Regex("(?is)<input[^>]*>").findAll(bloque)) {
                val tag = input.value
                val nombre = Regex("(?i)name\\s*=\\s*[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1) ?: continue
                val tipo = Regex("(?i)type\\s*=\\s*[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1)?.lowercase() ?: "text"
                val valor = Regex("(?i)value\\s*=\\s*[\"']([^\"']*)[\"']").find(tag)?.groupValues?.get(1) ?: ""
                when {
                    tipo == "password" -> contrasena = nombre
                    tipo == "hidden" -> ocultos[nombre] = valor
                    tipo == "text" || tipo == "email" -> if (usuario == null) usuario = nombre
                }
            }
            if (contrasena != null) return Formulario(accion, usuario ?: "name", contrasena, ocultos)
        }
        return null
    }

    /** Formulario de acción (p. ej. reinicio): destino, método y campos a enviar tal cual. */
    data class FormularioAccion(val accion: String, val metodo: String, val campos: Map<String, String>)

    /**
     * Reinicio exacto (evidencia de consola de Josué, 0.5.1):
     * reboot.cgi NO tiene formulario; botón INPUT#do_reboot.buttonX
     * «Reiniciar» sin onclick, listener jQuery con window.confirm y
     * $.ajax POST a pathname+"?reboot" con data:'data'. Respuesta
     * JSON con data.msg; "qtnupgrading" = placa WiFi QTN
     * actualizando, esperar 2 minutos. Solo se reconoce si la
     * página trae esas tres marcas; si no, null y no se envía nada.
     */
    fun reinicioExacto(html: String): Boolean {
        val bajo = html.lowercase()
        return bajo.contains("do_reboot") &&
            (bajo.contains("?reboot") || bajo.contains("pathname")) &&
            bajo.contains("qtnupgrading")
    }

    /** msg de la respuesta JSON del reinicio, o null si no viene. */
    fun msgReinicio(respuesta: String): String? =
        Regex(""""msg"\s*:\s*"([^"]*)"""").find(respuesta)
            ?.groupValues?.get(1)?.trim()?.ifBlank { null }

    /**
     * Diagnóstico de la respuesta del reinicio (0.5.2): Josué probó la
     * 0.5.1 y el POST devolvió HTTP 200 con 113 bytes, sin `msg`, y el
     * módem no se reinició. Sin ver ese cuerpo no se sabe si fue un
     * error, una página de sesión o un JSON con otra clave. Se captura
     * sanitizado: claves con valores cortos no sensibles, extracto
     * redactado y cabeceras relevantes. Nunca salen contraseñas,
     * tokens, serie, MAC, IP, SSID ni valores largos.
     */
    fun diagnosticoRespuestaReinicio(
        codigo: Int, cuerpo: String,
        headers: Map<String?, List<String>>
    ): List<String> {
        val sensible = Regex("(?i)password|passwd|pswd|token|nonce|csrf|" +
            "sid|cookie|serial|serie|mac|ssid|secret|auth|session|clave|" +
            "hostname|username|usuario")
        fun valorSeguro(clave: String, valor: String): String {
            val v = valor.trim().trim('"', '\'')
            val peligroso = sensible.containsMatchIn(clave) ||
                Regex("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b").containsMatchIn(v) ||
                Regex("(?i)\\b[0-9a-f]{2}([:-][0-9a-f]{2}){5}\\b")
                    .containsMatchIn(v) ||
                Regex("[A-Za-z0-9+/=_-]{24,}").containsMatchIn(v)
            return if (peligroso) "***" else v.take(48)
        }
        val pares = linkedMapOf<String, String>()
        Regex(""""([A-Za-z_][\w.-]{0,40})"\s*:\s*("(?:[^"\\]|\\.)*"|[^,}\]\s]+)""")
            .findAll(cuerpo).forEach { m ->
                pares.putIfAbsent(m.groupValues[1],
                    valorSeguro(m.groupValues[1], m.groupValues[2]))
            }
        if (pares.isEmpty()) {
            Regex("""(?:^|[?&;\s])([A-Za-z_][\w.-]{0,40})=([^&\s<]{1,80})""")
                .findAll(cuerpo).forEach { m ->
                    pares.putIfAbsent(m.groupValues[1],
                        valorSeguro(m.groupValues[1], m.groupValues[2]))
                }
        }
        var extracto = cuerpo.replace(Regex("\\s+"), " ").trim()
        extracto = Regex("(?i)(\"(?:[^\"]*(?:password|passwd|pswd|token|" +
            "nonce|csrf|sid|cookie|serial|serie|mac|ssid|secret|auth|" +
            "session|clave|hostname|username|usuario)[^\"]*)\"\\s*:\\s*)" +
            "\"[^\"]*\"").replace(extracto, "$1\"***\"")
        extracto = Regex("(?i)\\b(password|passwd|pswd|token|nonce|" +
            "csrf_token|sid|serialnumber|serial|serie|ssid|hostname)" +
            "(\\s*[:=]\\s*)[^\\s,;\"'<]+").replace(extracto, "$1$2***")
        extracto = Regex("(?i)\\b[0-9a-f]{2}([:-][0-9a-f]{2}){5}\\b")
            .replace(extracto, "[MAC]")
        extracto = Regex("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b")
            .replace(extracto, "[IP]")
        extracto = Regex("[A-Za-z0-9+/=_-]{24,}")
            .replace(extracto, "[valor largo]")
        if (extracto.length > 600)
            extracto = extracto.take(600) + "… (recortado)"
        val porNombre = headers.entries
            .filter { it.key != null }
            .associate { it.key!!.lowercase() to it.value }
        fun cabecera(nombre: String): String? =
            porNombre[nombre]?.firstOrNull()?.take(120)
        val relevantes = listOf("content-type", "content-length",
            "server", "cache-control", "expires", "pragma")
            .mapNotNull { n -> cabecera(n)?.let { "$n=$it" } }
        val location = cabecera("location")?.let {
            "location=" + it.replace(
                Regex("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b"), "[IP]")
                .replace(Regex("(?i)(token|sid|nonce)=[^&\\s]+"), "$1=***")
        }
        val cookies = porNombre["set-cookie"]?.map {
            it.substringBefore("=").trim() }?.distinct().orEmpty()
        val otros = porNombre.keys
            .filter { it !in listOf("content-type", "content-length",
                "server", "cache-control", "expires", "pragma",
                "location", "set-cookie", "x-sid", "date") }
            .sorted()
        return listOf(
            "Respuesta del reinicio: HTTP $codigo, " +
                "${cuerpo.toByteArray(Charsets.UTF_8).size} bytes, " +
                "msg=${msgReinicio(cuerpo) ?: "(sin msg)"}, " +
                "Content-Type recibido=" +
                (cabecera("content-type") ?: "(sin cabecera)") + ".",
            "Respuesta del reinicio claves: " +
                if (pares.isEmpty()) "(ninguna reconocida)"
                else pares.entries.take(20)
                    .joinToString(", ") { "${it.key}=${it.value}" },
            "Respuesta del reinicio extracto sanitizado: " +
                extracto.ifEmpty { "(cuerpo vacío)" },
            "Respuesta del reinicio cabeceras: " +
                (relevantes + listOfNotNull(location) +
                    listOf("X-SID=" + if ("x-sid" in porNombre)
                        "presente" else "ausente",
                        "Set-Cookie nombres=" +
                            cookies.joinToString(",")
                                .ifEmpty { "(ninguna)" },
                        "otras=" + otros.joinToString(",")
                            .ifEmpty { "(ninguna)" }))
                    .joinToString("; "))
    }


    /** Diagnóstico sanitizado de reboot.cgi (0.5.3): estructura, scripts,
     * marcas de cifrado/sesión y fragmento AJAX sin valores secretos. */
    fun diagnosticoPaginaReinicio(html: String): List<String> {
        val scripts = scriptsEn(html)
        val bajo = html.lowercase()
        val marcas = listOf("pubkey","session_id","csrf","nonce","crypto_page",
            "ajaxsetup","encrypt_post_data","do_reboot","qtnupgrading")
            .filter { bajo.contains(it) }
        val idx = listOf(bajo.indexOf("do_reboot"), bajo.indexOf("$.ajax"))
            .filter { it >= 0 }.minOrNull() ?: -1
        val fragmento = if (idx >= 0) sanitizarDiagnostico(listOf(sanitizarJs(
            html.substring(maxOf(0, idx - 300), minOf(html.length, idx + 1400))))).first()
            else "(sin fragmento AJAX localizado)"
        return listOf(
            "Página reinicio scripts: " + scripts.joinToString(", ")
                .ifEmpty { "(ninguno externo)" },
            "Página reinicio marcas: " + marcas.joinToString(", ")
                .ifEmpty { "(ninguna)" },
            "Página reinicio fragmento AJAX sanitizado: $fragmento"
        ) + estructura(mapOf("/reboot.cgi" to html))
    }

    fun formularioReinicio(html: String): FormularioAccion? {
        for (f in Regex("(?is)<form[^>]*>(.*?)</form>").findAll(html)) {
            val bloque = f.value; val bajo = bloque.lowercase()
            if (!bajo.contains("reboot") && !bajo.contains("reinici")) continue
            val accion = Regex("(?i)action\\s*=\\s*[\"' ]([^\"' >]+)").find(bloque)?.groupValues?.get(1)
                ?: Regex("(?i)action\\s*=\\s*[\"']([^\"']*)[\"']").find(bloque)?.groupValues?.get(1) ?: ""
            val metodo = Regex("(?i)method\\s*=\\s*[\"']?(\\w+)").find(bloque)?.groupValues?.get(1)?.uppercase() ?: "POST"
            val campos = linkedMapOf<String, String>()
            for (input in Regex("(?is)<input[^>]*>").findAll(bloque)) {
                val tag = input.value
                val nombre = Regex("(?i)name\\s*=\\s*[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1) ?: continue
                val tipo = Regex("(?i)type\\s*=\\s*[\"']([^\"']+)[\"']").find(tag)?.groupValues?.get(1)?.lowercase() ?: "text"
                val valor = Regex("(?i)value\\s*=\\s*[\"']([^\"']*)[\"']").find(tag)?.groupValues?.get(1) ?: ""
                if (tipo in listOf("hidden", "submit", "button", "checkbox", "radio", "text")) campos[nombre] = valor
            }
            return FormularioAccion(accion.ifBlank { "/reboot.cgi" }, metodo, campos)
        }
        // Sin form: botón/script que apunta a reboot.cgi (captura, no adivinanza de campos)
        val destino = Regex("(?i)[\"'](/?[\\w./-]*reboot[\\w./-]*\\.cgi[^\"']*)[\"']").find(html)?.groupValues?.get(1)
        if (destino != null && html.lowercase().let { it.contains("reinici") || it.contains("reboot") })
            return FormularioAccion(destino, "POST", emptyMap())
        return null
    }

    fun pareceLogin(html: String): Boolean {
        // Estricto: una página autenticada puede mencionar contraseña o
        // traer campos de clave (p. ej. cambio de clave) sin ser el login.
        // Solo es login si hay formulario de acceso del panel: campo pswd
        // junto a submit()/login.cgi, o el título Terminal Óptica con clave.
        val bajo = html.lowercase()
        val tienePswd = bajo.contains("name=\"pswd\"") || bajo.contains("name='pswd'") ||
            bajo.contains("id=\"password\"") || bajo.contains("id='password'")
        val claveGenerica = bajo.contains("type=\"password\"") || bajo.contains("type='password'")
        if (!tienePswd && !claveGenerica) return false
        return bajo.contains("javascript:submit") || bajo.contains("login.cgi") ||
            bajo.contains("terminal óptica") || bajo.contains("terminal optica")
    }

    /**
     * 299 + X-SID es sesión abierta, punto (0.3.2). La sonda es solo
     * lectura posterior: si tarda o falla por red lenta del panel
     * (diagnóstico Josué: GET / 8.3 s, sonda HTTP -1) nunca convierte
     * un login correcto en «rechazó el acceso». Los parámetros de sonda
     * se conservan por compatibilidad de firma, no deciden.
     */
    fun sesionAbierta(codigoLogin: Int, xSid: String?, codigoSonda: Int, sondaHtml: String): Boolean =
        codigoLogin == 299 && !xSid.isNullOrBlank()

    /** Reautenticar solo si no llegó ninguna página útil autenticada. */
    fun debeReautenticar(paginas: Collection<String>): Boolean =
        paginas.isEmpty() || paginas.all { pareceLogin(it) }

    fun pareceAutenticado(html: String): Boolean {
        if (pareceLogin(html)) return false
        val bajo = html.lowercase()
        return listOf("device_status.cgi", "overview.cgi", "lan_status.cgi", "wan_status.cgi",
            "cerrar sesión", "cerrar sesion", "logout", "salir").any { bajo.contains(it) }
    }

    // ---- Análisis del JavaScript de login (form action="javascript:submit();") ----

    fun scriptsEn(html: String): List<String> =
        Regex("(?i)<script[^>]+src\\s*=\\s*[\"']([^\"']+)[\"']")
            .findAll(html).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }
            .distinct().toList()

    fun scriptsEnLinea(html: String): List<String> =
        Regex("(?is)<script(?![^>]+src\\s*=)[^>]*>(.*?)</script>")
            .findAll(html).map { it.groupValues[1] }.filter { it.isNotBlank() }.toList()

    data class PlanLogin(val destino: String?, val transformacion: String, val fragmento: String,
                         val submitCompleto: String = "")

    private fun cuerpoFuncion(js: String, nombre: String): String? {
        val patrones = listOf(
            Regex("(?i)function\\s+$nombre\\s*\\([^)]*\\)\\s*\\{"),
            Regex("(?i)\\b$nombre\\s*=\\s*function\\s*\\([^)]*\\)\\s*\\{")
        )
        for (p in patrones) {
            val m = p.find(js) ?: continue
            var nivel = 1
            var i = m.range.last + 1
            while (i < js.length && nivel > 0) {
                when (js[i]) { '{' -> nivel++; '}' -> nivel-- }
                i++
            }
            return js.substring(m.range.first, minOf(i, js.length))
        }
        return null
    }

    /**
     * Redacta valores de contraseña, token CSRF y nonce conservando nombres
     * de variables y estructura. La clave pública (pubkey) no es secreta y
     * se conserva. El lookbehind evita tocar concatenaciones tipo
     * '&password=' + password, que no contienen el valor real.
     */
    fun sanitizarCompleto(js: String, maximo: Int = 24000): String {
        var s = js.replace(
            Regex("(?i)(?<![\\w'\"&])(csrf_token|token|nonce|pswd|password|passwd|clave|enckey|enciv)(\\.value)?(\\s*[:=]\\s*)(\"[\\s\\S]*?\"|\'[\\s\\S]*?\')"),
            "$1$2$3\"***\"")
        s = s.trim()
        return if (s.length > maximo) s.substring(0, maximo) + "\n…(truncado)" else s
    }

    fun sanitizarJs(js: String): String {
        var s = sanitizarCompleto(js, Int.MAX_VALUE)
        s = s.replace(Regex("\\s+"), " ").trim()
        return if (s.length > 700) s.substring(0, 700) + "…" else s
    }

    /**
     * Extrae la definición de pubkey tal como aparece en la página o sus
     * scripts (clave pública RSA, no secreta), incluida concatenación de
     * cadenas o bloque PEM si viene así.
     */
    fun extraerPubkey(textos: List<String>): String? {
        val todo = textos.joinToString("\n")
        Regex("(?is)-----BEGIN PUBLIC KEY-----.*?-----END PUBLIC KEY-----")
            .find(todo)?.let { return it.value.trim() }
        val asignacion = Regex(
            "(?is)\\b(?:var\\s+|let\\s+|const\\s+)?pubkey\\s*=\\s*" +
            "((?:\"[\\s\\S]*?\"|\'[\\s\\S]*?\')(?:\\s*\\+\\s*(?:\"[\\s\\S]*?\"|\'[\\s\\S]*?\'))*|\\[[\\s\\S]*?\\]|\\{[\\s\\S]*?\\})\\s*;?")
        return asignacion.find(todo)?.value?.trim()?.let { sanitizarCompleto(it) }
    }

    /**
     * Busca submit() en los scripts del login y extrae el destino real del
     * POST y si la clave se transforma (md5/sha1/sha256/base64) antes.
     */
    fun analizarSubmit(scripts: List<String>): PlanLogin {
        val todo = scripts.joinToString("\n")
        val cuerpo = cuerpoFuncion(todo, "submit")
        val zona = cuerpo ?: todo
        val destino = listOf(
            Regex("(?i)\\.action\\s*=\\s*[\"']([^\"']+)[\"']"),
            Regex("(?i)action\\s*=\\s*[\"']([^\"']+\\.cgi[^\"']*)[\"']"),
            Regex("(?i)(?:fetch|ajax|open)\\s*\\(\\s*[\"'](?:POST|GET)[\"']\\s*,\\s*[\"']([^\"']+)[\"']"),
            Regex("(?i)(?:fetch|url)\\s*[:=(]\\s*[\"']([^\"']+\\.cgi[^\"']*)[\"']"),
            Regex("(?i)location(?:\\.href)?\\s*=\\s*[\"']([^\"']+\\.cgi[^\"']*)[\"']")
        ).firstNotNullOfOrNull { re ->
            re.find(zona)?.groupValues?.get(1)?.takeIf {
                !it.startsWith("javascript:", ignoreCase = true) && it.isNotBlank()
            }
        } ?: Regex("(?i)[\"'](/?[\\w./-]*login[\\w./-]*\\.cgi[^\"']*)[\"']")
            .find(zona)?.groupValues?.get(1)

        val bajo = zona.lowercase()
        val transformacion = when {
            listOf("encrypt_post_data", "jsencrypt", "sjcl.encrypt", "crypto_page")
                .any { bajo.contains(it) } -> "cifrado"
            listOf("md5(", "hex_md5", "calc_md5", "md5hash").any { bajo.contains(it) } -> "md5"
            listOf("sha1(", "hex_sha1", "calc_sha1").any { bajo.contains(it) } -> "sha1"
            listOf("sha256(", "hex_sha256", "calc_sha256").any { bajo.contains(it) } -> "sha256"
            bajo.contains("btoa(") -> "base64"
            else -> "plano"
        }
        val fragmento = when {
            cuerpo != null -> sanitizarJs(cuerpo)
            todo.isNotBlank() -> "(no se encontró submit(); scripts revisados: ${scripts.size})"
            else -> "(sin scripts en la página de login)"
        }
        val completo = if (cuerpo != null) sanitizarCompleto(cuerpo) else ""
        return PlanLogin(destino, transformacion, fragmento, completo)
    }
}
