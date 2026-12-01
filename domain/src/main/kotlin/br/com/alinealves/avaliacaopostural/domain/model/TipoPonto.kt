package br.com.alinealves.avaliacaopostural.domain.model

/**
 * Pontos anatômicos usados pelo app.
 *
 * Lados (D/E) são sempre do ALUNO, não de quem olha a foto.
 *
 * [indiceMediaPipe] != null → ponto estimado pela IA (PoseLandmarker, 33 landmarks).
 * ATENÇÃO: os "ombros" e "quadris" do MediaPipe são o CENTRO ARTICULAR, não o acrômio nem a EIAS.
 * Por isso os nomes trazem o sufixo `_CENTRO_ARTICULAR`, e o relatório deve dizer "aproximado por IA".
 *
 * [indiceMediaPipe] == null → o MediaPipe não detecta; marcação manual guiada pelo profissional.
 */
enum class TipoPonto(val indiceMediaPipe: Int?, val multiplo: Boolean = false) {
    // --- Estimados pela IA ---
    NARIZ(0),
    OLHO_E(2),
    OLHO_D(5),
    ORELHA_E(7),
    ORELHA_D(8),
    OMBRO_E_CENTRO_ARTICULAR(11),
    OMBRO_D_CENTRO_ARTICULAR(12),
    COTOVELO_E(13),
    COTOVELO_D(14),
    PUNHO_E(15),
    PUNHO_D(16),
    QUADRIL_E_CENTRO_ARTICULAR(23),
    QUADRIL_D_CENTRO_ARTICULAR(24),
    JOELHO_E(25),
    JOELHO_D(26),
    TORNOZELO_E(27),
    TORNOZELO_D(28),
    CALCANHAR_E(29),
    CALCANHAR_D(30),
    PONTA_PE_E(31),
    PONTA_PE_D(32),

    // --- Marcação manual ---
    C7(null),
    EIAS_D(null),
    EIAS_E(null),
    EIPS_D(null),
    EIPS_E(null),
    ESCAPULA_ANGULO_INFERIOR_D(null),
    ESCAPULA_ANGULO_INFERIOR_E(null),
    /** Vários pontos ao longo da coluna (desvio lateral). */
    PROCESSO_ESPINHOSO(null, multiplo = true),
    /** Teste de Adams: ponto mais alto do tronco de cada lado. */
    TRONCO_ADAMS_D(null),
    TRONCO_ADAMS_E(null),
    ;

    val detectadoPorIa: Boolean get() = indiceMediaPipe != null
}
