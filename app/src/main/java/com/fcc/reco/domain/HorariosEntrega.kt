package com.fcc.reco.domain

/** Días y horas en que un vendedor entrega. Cada horario se guarda como "Lun 11:00". */
object HorariosEntrega {
    val DIAS = listOf("Lun", "Mar", "Mié", "Jue", "Vie")
    /** Horario del campus: 10:00 a 18:00. */
    val HORAS = (10..18).map { "$it:00" }
    const val MAXIMO_HORAS = 3

    private const val HORA_MANANA = "11:00"
    private const val HORA_TARDE = "16:00"

    fun combinar(dias: Set<String>, horas: Set<String>): List<String> =
        DIAS.filter { it in dias }.flatMap { dia -> HORAS.filter { it in horas }.map { "$dia $it" } }

    fun dias(horarios: List<String>): Set<String> = horarios.map { it.substringBefore(' ') }.toSet()

    fun horas(horarios: List<String>): Set<String> = horarios.map { it.substringAfter(' ') }.toSet()

    /** Convierte los días y franjas de "Vende en Reco" en horarios concretos. */
    fun porFranjas(dias: List<String>, franjas: List<String>): List<String> {
        val horas = buildSet {
            if ("Mañana" in franjas) add(HORA_MANANA)
            if ("Tarde" in franjas) add(HORA_TARDE)
        }
        return combinar(dias.toSet(), horas)
    }

    /** Respuesta a "¿Dónde entregas?". */
    fun textoPuntos(puntos: List<String>): String = if (puntos.isEmpty()) "" else "En ${enumerar(puntos, "o")}"

    /** Respuesta a "¿En qué horario?". */
    fun texto(horarios: List<String>): String {
        val dias = DIAS.filter { it in dias(horarios) }
        val horas = HORAS.filter { it in horas(horarios) }
        val mismasHorasTodosLosDias = combinar(dias.toSet(), horas.toSet()).toSet() == horarios.toSet()
        return if (mismasHorasTodosLosDias && horarios.isNotEmpty()) "${enumerar(dias, "y")}: ${enumerar(horas, "y")}"
        else enumerar(horarios, "y")
    }

    private fun enumerar(partes: List<String>, ultimo: String): String =
        if (partes.size < 2) partes.joinToString() else partes.dropLast(1).joinToString(", ") + " $ultimo " + partes.last()
}
