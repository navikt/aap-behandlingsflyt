package no.nav.aap.behandlingsflyt.behandling.brev

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.route
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.brev.BrevGrunnlag.Brev.Mottaker
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingGateway
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingService
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.Status
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoGateway
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.tilgang.TilgangGateway
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.brev.kontrakt.IdentType
import no.nav.aap.brev.kontrakt.MottakerDto
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.OidcToken
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.komponenter.server.auth.bruker
import no.nav.aap.komponenter.server.auth.token
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.tilgang.AuthorizationParamPathConfig
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.RelevanteIdenter
import no.nav.aap.tilgang.authorizedGet
import org.slf4j.LoggerFactory
import java.util.UUID
import javax.sql.DataSource

private val log = LoggerFactory.getLogger("BrevGrunnlagApi")

fun NormalOpenAPIRoute.brevGrunnlagApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider,
) {
    val brevbestillingGateway = gatewayProvider.provide<BrevbestillingGateway>()
    val personinfoGateway = gatewayProvider.provide<PersoninfoGateway>()

    route("/api/behandling") {
        route("/{referanse}/grunnlag/brev") {
            authorizedGet<BehandlingReferanse, BrevGrunnlag>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(
                        repositoryRegistry,
                        dataSource
                    ),
                    behandlingPathParam = BehandlingPathParam(
                        "referanse"
                    )
                )
            ) { behandlingReferanse ->
                class DataResultat(
                    val harIkkeGjortNoenVurderinger: Boolean,
                    val brevGrunnlag: List<Pair<Definisjon, BrevGrunnlag.Brev>>
                )

                val databasetilstand = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                    val avklaringsbehovRepository = repositoryProvider.provide<AvklaringsbehovRepository>()
                    val signaturService = SignaturService(repositoryProvider, gatewayProvider)
                    val brevbestillingService = BrevbestillingService(repositoryProvider, gatewayProvider)
                    val brevbestillinger = brevbestillingService.hentBrevbestillinger(behandlingReferanse)

                    val behandling = behandlingRepository.hent(behandlingReferanse)
                    val avklaringsbehovene = avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
                    val sak = SakService(repositoryProvider, gatewayProvider).hent(behandling.sakId)
                    val personIdent = sak.person.aktivIdent()
                    val personinfo = personinfoGateway.hentPersoninfoForIdent(personIdent, token())

                    val skrivBrevAvklaringsbehov = avklaringsbehovene
                        .hentBehovForDefinisjon(
                            listOf(
                                Definisjon.SKRIV_BREV,
                                Definisjon.SKRIV_VEDTAKSBREV,
                                Definisjon.SKRIV_VEDTAKSBREV_SAKSBEHANDLER,
                                Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV,
                                Definisjon.SKRIV_FORHÅNDSVARSEL_KLAGE_FORMKRAV_BREV
                            )
                        )
                        .filter { it.erÅpent() }

                    if (skrivBrevAvklaringsbehov.size > 1) {
                        log.warn(
                            "Fant flere åpne avklaringsbehov for å skrive brev for behandling ${behandling.id}: "
                                    + skrivBrevAvklaringsbehov.joinToString { it.toString() })
                    }

                    DataResultat(
                        harIkkeGjortNoenVurderinger = avklaringsbehovene
                            .alle()
                            .filter { it.erTotrinn() }
                            .none { bruker() in it.brukere() },
                        brevGrunnlag = brevbestillinger.map { brevbestilling ->
                            val brevbestillingResponse =
                                brevbestillingService.hentBrevbestilling(brevbestilling.referanse)

                            val signaturer = if (brevbestilling.status == Status.FORHÅNDSVISNING_KLAR) {
                                brevbestillingGateway.hentSignaturForhåndsvisning(
                                    signaturService.finnSignaturGrunnlag(brevbestilling, bruker()),
                                    personIdent.identifikator,
                                    brevbestilling.typeBrev
                                )
                            } else {
                                emptyList()
                            }
                            val definisjon = when {
                                brevbestilling.typeBrev.erVedtak() &&
                                        skrivBrevAvklaringsbehov.any { it.definisjon == Definisjon.SKRIV_VEDTAKSBREV }
                                    -> {
                                    Definisjon.SKRIV_VEDTAKSBREV
                                }

                                brevbestilling.typeBrev.erVedtak() &&
                                        skrivBrevAvklaringsbehov.any { it.definisjon == Definisjon.SKRIV_VEDTAKSBREV_SAKSBEHANDLER }
                                    -> {
                                    Definisjon.SKRIV_VEDTAKSBREV_SAKSBEHANDLER
                                }

                                brevbestilling.typeBrev == TypeBrev.FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT &&
                                        skrivBrevAvklaringsbehov.any { it.definisjon == Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV } -> {
                                    Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV
                                }

                                brevbestilling.typeBrev == TypeBrev.FORHÅNDSVARSEL_KLAGE_FORMKRAV && skrivBrevAvklaringsbehov.any { it.definisjon == Definisjon.SKRIV_FORHÅNDSVARSEL_KLAGE_FORMKRAV_BREV } -> {
                                    Definisjon.SKRIV_FORHÅNDSVARSEL_KLAGE_FORMKRAV_BREV
                                }

                                else -> {
                                    Definisjon.SKRIV_BREV
                                }
                            }

                            definisjon to BrevGrunnlag.Brev(
                                avklaringsbehovKode = definisjon.kode,
                                brevbestillingReferanse = brevbestillingResponse.referanse,
                                brev = brevbestillingResponse.brev,
                                brevmal = brevbestillingResponse.brevmal,
                                brevdata = brevbestillingResponse.brevdata,
                                opprettet = brevbestillingResponse.opprettet,
                                oppdatert = brevbestillingResponse.oppdatert,
                                brevtype = brevbestillingResponse.brevtype,
                                språk = brevbestillingResponse.språk,
                                status = when (brevbestillingResponse.status) {
                                    no.nav.aap.brev.kontrakt.Status.UNDER_ARBEID -> Status.FORHÅNDSVISNING_KLAR
                                    no.nav.aap.brev.kontrakt.Status.FERDIGSTILT -> Status.FULLFØRT
                                    no.nav.aap.brev.kontrakt.Status.AVBRUTT -> Status.AVBRUTT
                                },
                                bruker = BrevGrunnlag.Brev.IdentOgNavn(
                                    ident = personIdent.identifikator,
                                    navn = personinfo.fulltNavn()
                                ),
                                mottaker = brevbestillingResponse.mottaker?.tilMottaker() ?: Mottaker(
                                    navn = personinfo.fulltNavn(),
                                    ident = personIdent.identifikator,
                                    identType = IdentType.FNR,
                                ),
                                kopimottaker = brevbestillingResponse.kopimottaker?.tilMottaker(),
                                signaturer = signaturer,
                                harTilgangTilÅSendeBrev = false, // nb. settes utenfor transaksjonen pga kall til tilgang som vi ønsker skal være async
                            )
                        })
                }

                respond(BrevGrunnlag(databasetilstand.brevGrunnlag.map { (definisjon, grunnlag) ->
                    grunnlag.copy(
                        harTilgangTilÅSendeBrev = utledHarTilgangTilÅSendeBrev(
                            behandlingReferanse.referanse,
                            token(),
                            databasetilstand.harIkkeGjortNoenVurderinger,
                            bruker(),
                            definisjon,
                            gatewayProvider,
                            relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource).resolve(
                                behandlingReferanse.referanse.toString()
                            )
                        )
                    )
                }))
            }
        }
    }

}

private suspend fun utledHarTilgangTilÅSendeBrev(
    behandlingReferanse: UUID,
    token: OidcToken,
    harIkkeGjortNoenVurderinger: Boolean,
    bruker: Bruker,
    definisjon: Definisjon,
    gatewayProvider: GatewayProvider,
    relevanteIdenter: RelevanteIdenter
): Boolean {
    val tilgangGateway = gatewayProvider.provide<TilgangGateway>()
    val unleashGateway = gatewayProvider.provide<UnleashGateway>()

    suspend fun harTilgang(tilDefinisjon: Definisjon): Boolean =
        tilgangGateway.sjekkTilgangTilBehandling(behandlingReferanse, tilDefinisjon, token, relevanteIdenter)

    return when (definisjon) {
        Definisjon.SKRIV_VEDTAKSBREV -> {
            val harTilgang = harTilgang(definisjon)
            if (!unleashGateway.isEnabled(BehandlingsflytFeature.IngenValidering, bruker)) {
                harTilgang && harIkkeGjortNoenVurderinger
            } else {
                harTilgang
            }
        }

        Definisjon.SKRIV_VEDTAKSBREV_SAKSBEHANDLER,
        Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV,
        Definisjon.SKRIV_FORHÅNDSVARSEL_KLAGE_FORMKRAV_BREV -> harTilgang(definisjon)

        else -> harTilgang(Definisjon.SKRIV_BREV)
    }
}

private fun MottakerDto.tilMottaker(): Mottaker =
    Mottaker(
        navn = this.navnOgAdresse?.navn,
        ident = this.ident,
        identType = this.identType,
        navnOgAdresse = this.navnOgAdresse
    )
