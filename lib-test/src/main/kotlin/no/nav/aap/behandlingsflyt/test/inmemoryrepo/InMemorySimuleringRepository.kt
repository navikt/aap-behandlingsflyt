package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.simulering.Simulering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringRepository
import no.nav.aap.behandlingsflyt.behandling.simulering.Simuleringsperiode
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertPostering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertUtbetaling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.utbetal.simuleringv2.InfoDto
import no.nav.aap.utbetal.simuleringv2.SimuleringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringsresponseDto import java.time.LocalDateTime

object InMemorySimuleringRepository : SimuleringRepository {
    private data class Versjon(val resultat: Simulering, var aktiv: Boolean)

    private val resultater = mutableMapOf<BehandlingId, MutableList<Versjon>>()

    @Synchronized
    override fun lagre(behandlingId: BehandlingId, respons: SimuleringsresponseDto) {
        deaktiver(behandlingId)
        resultater.getOrPut(behandlingId) { mutableListOf() }
            .add(Versjon(respons.tilSimulering(), true))
    }

    @Synchronized
    override fun hentHvisEksisterer(behandlingId: BehandlingId): Simulering? =
        resultater[behandlingId]?.singleOrNull { it.aktiv }?.resultat

    @Synchronized
    override fun deaktiver(behandlingId: BehandlingId) {
        resultater[behandlingId]?.forEach { it.aktiv = false }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
    }

    @Synchronized
    override fun slett(behandlingId: BehandlingId) {
        resultater.remove(behandlingId)
    }
}


private fun SimuleringsresponseDto.tilSimulering(): Simulering {
    return when (this) {
        is InfoDto -> {
            Simulering(
                status = this.status.name,
                feilmelding = this.message,
                perioder = emptyList(),
                opprettetTid = LocalDateTime.now(),
            )
        }
        is SimuleringDto -> {
            Simulering(
                status = null,
                feilmelding = null,
                perioder = perioder.map { periodeDto ->
                    Simuleringsperiode(
                        periode = Periode(periodeDto.fom, periodeDto.tom),
                        utbetalinger = periodeDto.utbetalinger.map { utbetalingDto ->
                            SimulertUtbetaling(
                                fagsystem = utbetalingDto.fagsystem,
                                saksnummer = utbetalingDto.sakId,
                                utbetalesTil = utbetalingDto.utbetalesTil,
                                stønadstype = utbetalingDto.stønadstype,
                                tidligereUtbetalt = utbetalingDto.tidligereUtbetalt,
                                nyttBeløp = utbetalingDto.nyttBeløp,
                                posteringer = utbetalingDto.posteringer.map { posteringDto ->
                                    SimulertPostering(
                                        periode = Periode(posteringDto.fom, posteringDto.tom),
                                        beløp = posteringDto.beløp,
                                        type = posteringDto.type,
                                        klassekode = posteringDto.klassekode
                                    )
                                }
                            )
                        }
                    )
                },
                opprettetTid = LocalDateTime.now(),
            )
        }
    }
}
