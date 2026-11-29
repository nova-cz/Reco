package com.fcc.reco.domain

/** Reglas del formulario de reporte y de la revisión por reportes. */
object ReglasReporte {
    const val OTRO = "Otro"
    const val LARGO_COMENTARIO = 500
    private const val PERSONAS_PARA_REVISION = 3

    val MOTIVOS = listOf(
        "No es como se describió", "No funciona", "No se presentó a la entrega",
        "Pide pagar fuera de Reco", "Parece robado o falso", OTRO
    )

    val MOTIVOS_CONVERSACION = listOf(
        "Pide datos personales", "Pide pagar fuera de Reco", "Quiere verse fuera de un punto seguro", "Acoso o insultos", OTRO
    )

    /** Hace falta un motivo; con "Otro" también hay que explicar qué pasó. */
    fun completo(motivo: String?, comentario: String): Boolean =
        motivo != null && comentario.length <= LARGO_COMENTARIO && (motivo != OTRO || comentario.isNotBlank())

    /** Con reportes de 3 personas distintas el anuncio vuelve a revisión (la base aplica la misma regla). */
    fun vuelveARevision(reportantes: List<String>): Boolean = reportantes.distinct().size >= PERSONAS_PARA_REVISION
}
