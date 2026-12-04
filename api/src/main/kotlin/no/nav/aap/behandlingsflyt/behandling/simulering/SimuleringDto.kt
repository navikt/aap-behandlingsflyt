package no.nav.aap.behandlingsflyt.behandling.simulering

import java.time.LocalDate

data class SimuleringDto(
    val feilStatus: SimuleringStatus?,
    val feilmelding: String?,
    val perioder: List<SimuleringsperiodeDto>
)

data class SimuleringsperiodeDto(
    val fom: LocalDate,
    val tom: LocalDate,
    val utbetalinger: List<SimulertUtbetalingDto>
)

data class SimulertUtbetalingDto(
    val fagsystem: String,
    val saksnummer: String,
    val utbetalesTil: String,
    val stønadstype: String,
    val tidligereUtbetalt: Int,
    val nyttBeløp: Int,
    val posteringer: List<PosteringDto>,
)

data class PosteringDto(
    val fom: LocalDate,
    val tom: LocalDate,
    val beløp: Int,
    val type: String,
    val klassekode: String,
)

enum class SimuleringStatus {
    OK_UTEN_ENDRING,
    FEILET,
    UTILGJENGELIG,
    UGYLDIG_REQUEST,
}
