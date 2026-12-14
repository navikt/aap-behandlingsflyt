package no.nav.aap.behandlingsflyt.behandling.simulering

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.response.respondWithStatus
import com.papsign.ktor.openapigen.route.route
import io.ktor.http.HttpStatusCode
import no.nav.aap.behandlingsflyt.behandling.utbetaling.UtbetalingGateway
import no.nav.aap.behandlingsflyt.behandling.utbetaling.UtbetalingService
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.tilgang.AuthorizationParamPathConfig
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.Operasjon
import no.nav.aap.tilgang.authorizedGet
import no.nav.aap.utbetal.simulering.UtbetalingOgSimuleringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringStatus
import javax.sql.DataSource

fun NormalOpenAPIRoute.simuleringApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider,
) {
    val utbetalingGateway = gatewayProvider.provide(UtbetalingGateway::class)
    route("/api/behandling") {
        route("/{referanse}/utbetaling/simulering") {
            authorizedGet<BehandlingReferanse, List<UtbetalingOgSimuleringDto>>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    operasjon = Operasjon.SE,
                    behandlingPathParam = BehandlingPathParam("referanse")
                )
            ) { req ->
                val tilkjentYtelseDto = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryFactory = repositoryRegistry.provider(connection)
                    val behandlingRepo = repositoryFactory.provide<BehandlingRepository>()
                    val utbetalingService = UtbetalingService(
                        repositoryProvider = repositoryFactory,
                        gatewayProvider = gatewayProvider
                    )
                    val behandling = behandlingRepo.hent(req)
                    utbetalingService.lagTilkjentYtelseForUtbetaling(behandling.sakId, behandling.id, simulering = true)
                }
                val utbetalingGateway = utbetalingGateway
                if (tilkjentYtelseDto != null) {
                    val simuleringer = utbetalingGateway.simulering(tilkjentYtelseDto)
                    respond(simuleringer)
                } else {
                    respond(emptyList())
                }
            }
        }

        /**
         * Simulering på nytt utbetalingsgrensesnitt.
         */
        route("/{referanse}/utbetaling/simulering/v2") {
            authorizedGet<BehandlingReferanse, SimuleringDto>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    operasjon = Operasjon.SE,
                    behandlingPathParam = BehandlingPathParam("referanse")
                )
            ) { req ->

                val simulering = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryFactory = repositoryRegistry.provider(connection)
                    val simuleringRepo = repositoryFactory.provide<SimuleringRepository>()


                    val behandlingRepo = repositoryFactory.provide<BehandlingRepository>()

                    val behandling = behandlingRepo.hent(req)
                    simuleringRepo.hentHvisEksisterer(behandling.id)
                }
                if (simulering != null) {
                    respond(simulering.tilDto())
                } else {
                    respondWithStatus(HttpStatusCode.NotFound)
                }
            }
        }
    }
}

private fun Simulering.tilDto(): SimuleringDto {
    return SimuleringDto(
        feilStatus = this.feilStatus?.tilDtoSimuleringStatus(),
        feilmelding = this.feilmelding,
        perioder = this.perioder.map { simuleringsperiode ->
            SimuleringsperiodeDto(
                fom = simuleringsperiode.periode.fom,
                tom = simuleringsperiode.periode.tom,
                utbetalinger = simuleringsperiode.utbetalinger.map { simulertutbetaling ->
                    SimulertUtbetalingDto(
                        fagsystem = simulertutbetaling.fagsystem,
                        saksnummer = simulertutbetaling.saksnummer,
                        utbetalesTil = simulertutbetaling.utbetalesTil,
                        stønadstype = simulertutbetaling.stønadstype,
                        tidligereUtbetalt = simulertutbetaling.tidligereUtbetalt,
                        nyttBeløp = simulertutbetaling.nyttBeløp,
                        posteringer = simulertutbetaling.posteringer.map { simulertpostering ->
                            PosteringDto(
                                fom = simulertpostering.periode.fom,
                                tom = simulertpostering.periode.tom,
                                beløp = simulertpostering.beløp,
                                type = simulertpostering.type,
                                klassekode = simulertpostering.klassekode,
                            )
                        }
                    )
                }
            )
        }
    )
}

private fun SimuleringStatus.tilDtoSimuleringStatus() =
    when (this) {
        SimuleringStatus.OK_UTEN_ENDRING -> no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringStatus.OK_UTEN_ENDRING
        SimuleringStatus.FEILET -> no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringStatus.FEILET
        SimuleringStatus.UTILGJENGELIG -> no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringStatus.UTILGJENGELIG
        SimuleringStatus.UGYLDIG_REQUEST -> no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringStatus.UGYLDIG_REQUEST
    }