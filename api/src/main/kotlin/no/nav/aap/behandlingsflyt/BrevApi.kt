package no.nav.aap.behandlingsflyt

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.route
import io.ktor.http.HttpStatusCode
import no.nav.aap.behandlingsflyt.behandling.brev.SignaturService
import no.nav.aap.behandlingsflyt.behandling.brev.VarselOmBestilling
import no.nav.aap.behandlingsflyt.behandling.brev.VarselOmBrevbestillingDto
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingGateway
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingRepository
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingService
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.mdc.LogKontekst
import no.nav.aap.behandlingsflyt.mdc.LoggingKontekst
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate.BrevResponsDTO
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate.BrevmalPreviewResponsDTO
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate.DokumentResponsDTO
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate.SaksnummerParameter
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForSakResolver
import no.nav.aap.brev.kontrakt.Brev
import no.nav.aap.brev.kontrakt.BrevdataDto
import no.nav.aap.brev.kontrakt.ForenkletBrevbestillingResponse
import no.nav.aap.brev.kontrakt.KanDistribuereBrevReponse
import no.nav.aap.brev.kontrakt.KanDistribuereBrevRequest
import no.nav.aap.brev.kontrakt.KanDistribuereBrevV2Request
import no.nav.aap.brev.kontrakt.OppdaterMottakereRequest
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.VerdiIkkeFunnetException
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.komponenter.server.auth.bruker
import no.nav.aap.komponenter.server.auth.token
import no.nav.aap.tilgang.AuthorizationBodyPathConfig
import no.nav.aap.tilgang.AuthorizationParamPathConfig
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.Operasjon
import no.nav.aap.tilgang.SakPathParam
import no.nav.aap.tilgang.authorizedGet
import no.nav.aap.tilgang.authorizedPost
import no.nav.aap.tilgang.authorizedPut
import java.util.UUID
import javax.sql.DataSource

fun NormalOpenAPIRoute.brevApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider,
) {
    val authorizationParamPathConfig = AuthorizationParamPathConfig(
        relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
        operasjon = Operasjon.SAKSBEHANDLE,
        påkrevdRolle = Definisjon.SKRIV_BREV.løsesAv,
        behandlingPathParam = BehandlingPathParam(
            param = "brevbestillingReferanse",
            resolver = {
                val brevbestillingReferanse = BrevbestillingReferanse(UUID.fromString(it))
                dataSource.transaction { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val brevbestillingRepository = repositoryProvider.provide<BrevbestillingRepository>()
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                    val bestilling = brevbestillingRepository.hent(brevbestillingReferanse)
                        ?: throw VerdiIkkeFunnetException("Fant ikke brevbestilling med referanse $brevbestillingReferanse")

                    behandlingRepository.hentReferanse(bestilling.behandlingId).referanse
                }
            })
    )

    val brevbestillingGateway = gatewayProvider.provide<BrevbestillingGateway>()

    route("/api") {
        route("/brev") {
            route("/bestillingvarsel") {
                authorizedPost<Unit, String, VarselOmBrevbestillingDto>(
                    AuthorizationBodyPathConfig(
                        operasjon = Operasjon.SAKSBEHANDLE,
                        applicationRole = "bestill-varselbrev",
                        applicationsOnly = true
                    )
                ) { _, req ->
                    dataSource.transaction { connection ->
                        val repositoryProvider = repositoryRegistry.provider(connection)

                        LoggingKontekst(
                            repositoryProvider.provide(),
                            LogKontekst(referanse = req.behandlingsReferanse)
                        ).use {
                            val behandlingRepository =
                                repositoryProvider.provide<BehandlingRepository>()

                            val behandling =
                                behandlingRepository.hent(req.behandlingsReferanse)

                            val brevbestillingService = BrevbestillingService(repositoryProvider, gatewayProvider)

                            brevbestillingService.bestill(
                                behandlingId = behandling.id,
                                brevBehov = VarselOmBestilling,
                                unikReferanse = req.dialogmeldingUuid.toString(),
                                ferdigstillAutomatisk = true,
                                vedlegg = req.vedlegg
                            )
                        }
                    }
                    respond("{}", HttpStatusCode.Accepted)
                }
            }
            route("/{brevbestillingReferanse}/oppdater") {
                authorizedPut<BrevbestillingReferanse, String, Brev>(authorizationParamPathConfig) { brevbestillingReferanse, brev ->
                    brevbestillingGateway.oppdater(brevbestillingReferanse, brev)
                    respond("{}", HttpStatusCode.Accepted)
                }
            }
            route("/{brevbestillingReferanse}/oppdater-mottakere") {
                authorizedPut<BrevbestillingReferanse, String, OppdaterMottakereRequest>(authorizationParamPathConfig) { brevbestillingReferanse, request ->
                    brevbestillingGateway.oppdaterMottakere(
                        brevbestillingReferanse,
                        request.mottaker,
                        request.kopimottaker
                    )
                    respond("{}", HttpStatusCode.Accepted)
                }
            }
            route("/{brevbestillingReferanse}/oppdater-brevdata") {
                authorizedPut<BrevbestillingReferanse, String, BrevdataDto>(authorizationParamPathConfig) { brevbestillingReferanse, brev ->
                    brevbestillingGateway.oppdaterV3(brevbestillingReferanse, brev)
                    respond("{}", HttpStatusCode.Accepted)
                }
            }
            route("/{brevbestillingReferanse}/oppdater-brevmal") {
                authorizedPut<BrevbestillingReferanse, String, Unit>(authorizationParamPathConfig) { brevbestillingReferanse, _ ->
                    brevbestillingGateway.oppdaterBrevmal(brevbestillingReferanse)
                    respond("{}", HttpStatusCode.Accepted)
                }
            }
            route("/{brevbestillingReferanse}/forhandsvis") {
                authorizedGet<BrevbestillingReferanse, DokumentResponsDTO>(authorizationParamPathConfig) { brevbestillingReferanse ->
                    val pdf = dataSource.transaction { connection ->
                        val repositoryProvider = repositoryRegistry.provider(connection)
                        val brevbestillingRepository =
                            repositoryProvider.provide<BrevbestillingRepository>()

                        val brevbestilling = brevbestillingRepository.hent(brevbestillingReferanse)
                            ?: throw VerdiIkkeFunnetException("Fant ikke brevbestilling med referanse $brevbestillingReferanse")

                        val signaturService = SignaturService(repositoryProvider, gatewayProvider)
                        brevbestillingGateway.forhåndsvis(
                            bestillingReferanse = brevbestillingReferanse,
                            signaturer = signaturService.finnSignaturGrunnlag(brevbestilling, bruker()),
                        )
                    }
                    respond(DokumentResponsDTO(pdf))
                }
            }

            route("/{brevbestillingReferanse}/forhandsvis-html") {
                authorizedGet<BrevbestillingReferanse, BrevResponsDTO>(authorizationParamPathConfig) { brevbestillingReferanse ->
                    val html = dataSource.transaction { connection ->
                        val repositoryProvider = repositoryRegistry.provider(connection)
                        val brevbestillingRepository =
                            repositoryProvider.provide<BrevbestillingRepository>()

                        val brevbestilling = brevbestillingRepository.hent(brevbestillingReferanse)
                            ?: throw VerdiIkkeFunnetException("Fant ikke brevbestilling med referanse $brevbestillingReferanse")

                        val signaturService = SignaturService(repositoryProvider, gatewayProvider)
                        brevbestillingGateway.forhåndsvisHtml(
                            bestillingReferanse = brevbestillingReferanse,
                            signaturer = signaturService.finnSignaturGrunnlag(brevbestilling, bruker()),
                        )
                    }
                    respond(BrevResponsDTO(html))
                }
            }

            route("/{brevbestillingReferanse}/brevmal-preview") {
                authorizedGet<BrevbestillingReferanse, BrevmalPreviewResponsDTO>(authorizationParamPathConfig) { brevbestillingReferanse ->
                    val json = dataSource.transaction { connection ->
                        val repositoryProvider = repositoryRegistry.provider(connection)
                        val brevbestillingRepository =
                            repositoryProvider.provide<BrevbestillingRepository>()

                        val brevbestilling = brevbestillingRepository.hent(brevbestillingReferanse)
                            ?: throw VerdiIkkeFunnetException("Fant ikke brevbestilling med referanse $brevbestillingReferanse")

                        val signaturService = SignaturService(repositoryProvider, gatewayProvider)
                        brevbestillingGateway.brevbyggerPreview(
                            bestillingReferanse = brevbestillingReferanse,
                            signaturer = signaturService.finnSignaturGrunnlag(brevbestilling, bruker()),
                        )
                    }

                    respond(BrevmalPreviewResponsDTO(json))
                }
            }

            route("/sak/{saksnummer}").authorizedGet<SaksnummerParameter, List<ForenkletBrevbestillingResponse>>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForSakResolver(repositoryRegistry, dataSource),
                    sakPathParam = SakPathParam("saksnummer"),
                    operasjon = Operasjon.SE,
                )
            ) { params ->
                val brevListe = brevbestillingGateway.hentBrevForSak(Saksnummer(params.saksnummer), token())

                respond(brevListe)
            }
        }
        route("/{brevbestillingReferanse}/kan-distribuere-brev") {
            authorizedPost<BrevbestillingReferanse, KanDistribuereBrevReponse, KanDistribuereBrevRequest>(
                authorizationParamPathConfig
            ) { brevbestillingReferanse, request ->
                val response = KanDistribuereBrevReponse(
                    mottakereDistStatus = brevbestillingGateway.kanDistribuereBrev(
                        request.brukerIdent,
                        request.mottakerIdentListe,
                        brevbestillingReferanse
                    )
                )
                respond(response, HttpStatusCode.Accepted)
            }
        }
        route("/{brevbestillingReferanse}/v2/kan-distribuere-brev") {
            authorizedPost<BrevbestillingReferanse, Boolean, KanDistribuereBrevV2Request>(
                authorizationParamPathConfig
            ) { brevbestillingReferanse, request ->
                val response = brevbestillingGateway.kanDistribuereBrevV2(brevbestillingReferanse, request.mottakerId)
                respond(response, HttpStatusCode.Accepted)
            }
        }
    }
}
