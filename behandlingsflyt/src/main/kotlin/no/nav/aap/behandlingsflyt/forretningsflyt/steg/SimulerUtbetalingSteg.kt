package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.behandling.simulering.Simulering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringRepository
import no.nav.aap.behandlingsflyt.behandling.simulering.Simuleringsperiode
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertPostering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimulertUtbetaling
import no.nav.aap.behandlingsflyt.behandling.utbetaling.UtbetalingGateway
import no.nav.aap.behandlingsflyt.behandling.utbetaling.UtbetalingService
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderingerImpl
import no.nav.aap.behandlingsflyt.flyt.steg.BehandlingSteg
import no.nav.aap.behandlingsflyt.flyt.steg.FlytSteg
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.StegResultat
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.utbetal.simuleringv2.InfoDto
import no.nav.aap.utbetal.simuleringv2.SimuleringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringsresponseDto
import org.slf4j.LoggerFactory

private val VURDERINGSTYPER_FOR_SIMULERING = listOf(
    VurderingType.FØRSTEGANGSBEHANDLING, VurderingType.REVURDERING, VurderingType.OVERGANG_UFORE_STANS, VurderingType.EFFEKTUER_AKTIVITETSPLIKT
)

class SimulerUtbetalingSteg internal constructor(
    private val utbetalingService: UtbetalingService,
    private val utbetalingGateway: UtbetalingGateway,
    private val tidligereVurderinger: TidligereVurderinger,
    private val unleashGateway: UnleashGateway,
    private val simuleringRepository: SimuleringRepository
) : BehandlingSteg {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun utfør(kontekst: FlytKontekstMedPerioder): StegResultat {
        if (unleashGateway.isDisabled(BehandlingsflytFeature.SimuleringStegForNyttUtbetalingsgrensesnitt)) {
            return Fullført
        }
        if (tidligereVurderinger.girIngenBehandlingsgrunnlag(kontekst, type()) ||
            kontekst.vurderingType !in VURDERINGSTYPER_FOR_SIMULERING
        ) {
            simuleringRepository.deaktiver(kontekst.behandlingId)
            return Fullført
        }
        val behandlingId = kontekst.behandlingId
        val sakId = kontekst.sakId

        val tilkjentYtelseDto = utbetalingService.lagTilkjentYtelseForUtbetaling(sakId, behandlingId, simulering = true)
            ?: throw IllegalStateException("Ingen tilkjent ytelse på for siste utbetalingsjobb")

        val migrertTilNyUtbetalingsløsning =
            utbetalingGateway.erMigrert(tilkjentYtelseDto.personIdent, tilkjentYtelseDto.saksnummer)
        if (migrertTilNyUtbetalingsløsning) {
            log.info("Henter simulering for sakId $sakId og behandlingId $behandlingId")
            val simuleringsresponseDto = utbetalingGateway.simuleringV2(tilkjentYtelseDto)
            simuleringRepository.lagre(behandlingId, simuleringsresponseDto.tilSimulering())
        } else {
            simuleringRepository.deaktiver(behandlingId)
        }
        return Fullført
    }

    companion object : FlytSteg {
        override fun konstruer(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider): BehandlingSteg {
            return SimulerUtbetalingSteg(
                utbetalingService = UtbetalingService(repositoryProvider, gatewayProvider),
                utbetalingGateway = gatewayProvider.provide(),
                tidligereVurderinger = TidligereVurderingerImpl(repositoryProvider, gatewayProvider),
                unleashGateway = gatewayProvider.provide(),
                simuleringRepository = repositoryProvider.provide()
            )
        }

        override fun type(): StegType {
            return StegType.SIMULERING
        }
    }
}


private fun SimuleringsresponseDto.tilSimulering() =
    when(this) {
        is InfoDto -> {
            Simulering(
                feilStatus = this.status,
                feilmelding = this.message,
                perioder = emptyList(),
            )
        }
        is SimuleringDto -> {
            Simulering(
                perioder = this.perioder.map { periodeDto ->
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
                                        klassekode = posteringDto.klassekode,
                                    )
                                }
                            )
                        }
                    )
                }
            )
        }
    }

