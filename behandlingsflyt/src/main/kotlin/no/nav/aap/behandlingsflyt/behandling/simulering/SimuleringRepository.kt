package no.nav.aap.behandlingsflyt.behandling.simulering

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.Repository
import no.nav.aap.utbetal.simuleringv2.SimuleringsresponseDto
import java.time.LocalDateTime

interface SimuleringRepository : Repository {
    fun lagre(behandlingId: BehandlingId, respons: SimuleringsresponseDto)
    fun hentHvisEksisterer(behandlingId: BehandlingId): Simulering?
    fun deaktiver(behandlingId: BehandlingId)
}

data class Simulering(
    val status: String?,
    val feilmelding: String?,
    val perioder: List<Simuleringsperiode>,
    val opprettetTid: LocalDateTime,
)

data class Simuleringsperiode(
    val periode: Periode,
    val utbetalinger: List<SimulertUtbetaling>,
)

data class SimulertUtbetaling(
    val fagsystem: String,
    val saksnummer: String,
    val utbetalesTil: String,
    val stønadstype: String,
    val tidligereUtbetalt: Int,
    val nyttBeløp: Int,
    val posteringer: List<SimulertPostering>,
)

data class SimulertPostering(
    val periode: Periode,
    val beløp: Int,
    val type: String,
    val klassekode: String,
)
