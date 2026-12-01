package no.nav.aap.behandlingsflyt.flyt

import com.papsign.ktor.openapigen.route.TagModule
import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.path.normal.get
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.response.respondWithStatus
import com.papsign.ktor.openapigen.route.route
import com.papsign.ktor.openapigen.route.tag
import io.ktor.http.HttpStatusCode
import no.nav.aap.behandlingsflyt.Tags
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.AnsattInfoService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.egenskaper.BehandlingEgenskaperGrunnlagService
import no.nav.aap.behandlingsflyt.behandling.egenskaper.BehandlingEgenskaperService
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.VirkningstidspunktService
import no.nav.aap.behandlingsflyt.behandling.vedtak.VedtakService
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.dokument.KlagedokumentInformasjonUtleder
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.pip.PipService
import no.nav.aap.behandlingsflyt.prosessering.ProsesserBehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.flate.BehandlingReferanseService
import no.nav.aap.behandlingsflyt.sakogbehandling.lås.TaSkriveLåsRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoBulkGateway
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate.HentAntallSakerDTO
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.miljo.Miljø
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.tilgang.AuthorizationParamPathConfig
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.authorizedGet
import org.slf4j.LoggerFactory
import java.time.LocalDate
import javax.sql.DataSource

private val log = LoggerFactory.getLogger("behandlingApi")

fun NormalOpenAPIRoute.behandlingApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider,
) {
    route("/api/behandling").tag(Tags.Behandling) {
        route("/siste/{antall}").get<HentAntallSakerDTO, List<ForenkletBehandlingDTO>>(TagModule(listOf(Tags.Sak))) { req ->
            if (Miljø.erProd()) {
                respondWithStatus(HttpStatusCode.NotFound)
                return@get
            }

            val behandlinger = dataSource.transaction(readOnly = true) { connection ->
                val repositoryProvider = repositoryRegistry.provider(connection)
                val sakRepository = repositoryProvider.provide<SakRepository>()
                val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()

                val antall = if (req.antall !in 0..50) 30 else req.antall

                behandlingRepository.hentSiste(antall)
                    .map { behandling ->
                        ForenkletBehandlingDTO(
                            referanse = behandling.referanse.referanse,
                            saksnummer = sakRepository.hentSaksnummer(behandling.sakId),
                            type = behandling.typeBehandling(),
                            status = behandling.status(),
                            aktivtSteg = behandling.aktivtSteg(),
                            årsakTilOpprettelse = behandling.årsakTilOpprettelse,
                            opprettet = behandling.opprettetTidspunkt,
                        )
                    }
            }

            respond(behandlinger)
        }

        route("/{referanse}") {
            authorizedGet<BehandlingReferanse, DetaljertBehandlingDTO>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    behandlingPathParam = BehandlingPathParam(
                        "referanse"
                    )
                )
            ) { req ->
                val dto = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                    val sakRepository = repositoryProvider.provide<SakRepository>()
                    val avklaringsbehovRepository =
                        repositoryProvider.provide<AvklaringsbehovRepository>()
                    val vilkårsresultatRepository =
                        repositoryProvider.provide<VilkårsresultatRepository>()
                    val virkningstidspunktService = VirkningstidspunktService(repositoryProvider, gatewayProvider)

                    val behandling = behandling(behandlingRepository, req)
                    val sak = sakRepository.hent(behandling.sakId)
                    val virkningstidspunkt =
                        runCatching {
                            virkningstidspunktService.finnVirkningstidspunkt(behandling)
                        }.getOrElse {
                            log.warn("Feil ved utleding av virkningstidspunkt for behandling ${behandling.id}", it)
                            null
                        }

                    val kravMottatt = finnKravMottatt(repositoryProvider, behandling)
                    val tilhørendeKlagebehandling = tilhørendeKlagebehandling(
                        repositoryProvider,
                        behandling
                    )

                    val vurderingsbehovOgÅrsaker = run {
                        val vurderingsbehovOgÅrsaker = behandlingRepository.hentVurderingsbehovOgÅrsaker(behandling.id)
                        val identer = vurderingsbehovOgÅrsaker.mapNotNull { it.opprettetAv }.distinct()
                        val navnPerIdent = if (identer.isEmpty()) emptyMap()
                        else AnsattInfoService(gatewayProvider).hentAnsatteVisningsnavn(identer)
                            .filterNotNull()
                            .associateBy({ it.navident }, { Bruker(it.visningsnavn) /* hacky. burde ha DTO */})
                        vurderingsbehovOgÅrsaker.map { it.copy(opprettetAv = it.opprettetAv?.let { ident -> navnPerIdent[ident] ?: ident }) }
                    }

                    val legacyFrivillige = Definisjon.legacyAutomatiskFrivillgeAvklaringsbehov

                    DetaljertBehandlingDTO(
                        referanse = behandling.referanse.referanse,
                        type = BehandlingService(repositoryProvider, gatewayProvider).utledFaktiskBehandlingstype(behandling),
                        status = behandling.status(),
                        opprettet = behandling.opprettetTidspunkt,
                        skalForberede = behandling.harIkkeVærtAktivitetIDetSiste() && !behandling.status()
                            .erAvsluttet(),
                        avklaringsbehov =
                            avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
                                .allePlussFrivillige(behandling, legacyFrivillige)
                                .map { avklaringsbehov ->
                                    AvklaringsbehovDTO(
                                        avklaringsbehov = avklaringsbehov,
                                        kravdato = sak.rettighetsperiode.fom
                                    )
                                },
                        vilkår = vilkårResultat(vilkårsresultatRepository, behandling.id).alle()
                            .map { vilkår ->
                                VilkårDTO(
                                    vilkårtype = vilkår.type,
                                    perioder = vilkår.vilkårsperioder()
                                        .map { vp ->
                                            VilkårsperiodeDTO(
                                                periode = vp.periode,
                                                utfall = vp.utfall,
                                                manuellVurdering = vp.manuellVurdering,
                                                begrunnelse = vp.begrunnelse,
                                                avslagsårsak = vp.avslagsårsak,
                                                innvilgelsesårsak = vp.innvilgelsesårsak
                                            )
                                        },
                                    vurdertDato = vilkår.vurdertTidspunkt?.toLocalDate()
                                )
                            },
                        aktivtSteg = behandling.aktivtSteg(),
                        versjon = behandling.versjon,
                        virkningstidspunkt = virkningstidspunkt,
                        kravMottatt = kravMottatt,
                        tilhørendeKlagebehandling = tilhørendeKlagebehandling?.referanse,
                        vedtaksdato = VedtakService(repositoryProvider, gatewayProvider).vedtakstidspunkt(behandling)?.toLocalDate(),
                        vurderingsbehovOgÅrsaker = vurderingsbehovOgÅrsaker,
                    )
                }
                respond(dto)
            }
        }
        route("/{referanse}/egenskaper") {
            authorizedGet<BehandlingReferanse, BehandlingEgenskaperDTO>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    behandlingPathParam = BehandlingPathParam(
                        "referanse"
                    )
                )
            ) { req ->
                val grunnlag = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandling = behandling(repositoryProvider.provide(), req)
                    BehandlingEgenskaperGrunnlagService(repositoryProvider).hentGrunnlag(behandling)
                }
                val egenskaper = BehandlingEgenskaperService(gatewayProvider).hentEgenskaper(grunnlag)
                respond(
                    BehandlingEgenskaperDTO(
                        erMigrertFraArena = egenskaper.erMigrertFraArena,
                        harArenaHistorikk = egenskaper.harArenaHistorikk,
                        erKantIKantMedArena = egenskaper.erKantIKantMedArena,
                    )
                )
            }
        }
        route("/{referanse}/forbered") {
            authorizedGet<BehandlingReferanse, DetaljertBehandlingDTO>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    behandlingPathParam = BehandlingPathParam(
                        "referanse"
                    )
                )
            ) { req ->
                dataSource.transaction { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandling = behandling(repositoryProvider.provide(), req)
                    
                    // Optimistisk sjekk, uten lås, på om behandling er avsluttet
                    if (behandling.status() == Status.AVSLUTTET) {
                        return@transaction
                    }
                    val taSkriveLåsRepository = repositoryProvider.provide<TaSkriveLåsRepository>()
                    val lås = taSkriveLåsRepository.lås(req.referanse)

                    // Sjekk på nytt at behandlingen ikke er avsluttet nå som vi har lås den
                    if (behandling.status() != Status.AVSLUTTET
                        && behandling.harIkkeVærtAktivitetIDetSiste()
                    ) {
                        ProsesserBehandlingService(repositoryProvider, gatewayProvider).triggProsesserBehandling(
                            behandling.sakId,
                            behandling.id
                        )
                    }
                    taSkriveLåsRepository.verifiserSkrivelås(lås)
                }
                respondWithStatus(HttpStatusCode.Accepted)
            }
        }
        route("/{referanse}/personinformasjon") {
            authorizedGet<BehandlingReferanse, BehandlingPersoninfo>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    behandlingPathParam = BehandlingPathParam("referanse")
                ),
                null, modules = arrayOf(TagModule(listOf(Tags.Behandling)))
            ) { req ->

                val referanse = req.referanse

                val identer = dataSource.transaction(readOnly = true) { connection ->
                    PipService(repositoryRegistry.provider(connection))
                        .finnIdenterPåBehandling(BehandlingReferanse(referanse))
                }

                val response = HashMap<String, String>()
                val personInfoListe = gatewayProvider.provide(PersoninfoBulkGateway::class)
                    .hentPersoninfoForIdenter(identer.map { Ident(it.ident) })
                personInfoListe.forEach { personinfo ->
                    response[personinfo.ident.identifikator] = personinfo.fulltNavn()
                }

                respond(
                    BehandlingPersoninfo(response)
                )
            }
        }
    }

}

private fun behandling(behandlingRepository: BehandlingRepository, req: BehandlingReferanse): Behandling {
    return BehandlingReferanseService(behandlingRepository).behandling(req)
}

private fun vilkårResultat(
    vilkårsResultatRepository: VilkårsresultatRepository,
    behandlingId: BehandlingId
): Vilkårsresultat {
    return vilkårsResultatRepository.hent(behandlingId)
}

private fun finnKravMottatt(
    repositoryProvider: RepositoryProvider, 
    behandling: Behandling
): LocalDate? {
    if (behandling.typeBehandling() != TypeBehandling.Klage) return null
    return KlagedokumentInformasjonUtleder(repositoryProvider)
        .utledKravMottattDatoForKlageBehandling(behandling.id)
}

private fun tilhørendeKlagebehandling(
    repositoryProvider: RepositoryProvider,
    behandling: Behandling
): BehandlingReferanse? {
    if (behandling.typeBehandling() != TypeBehandling.SvarFraAndreinstans) return null
    return KlagedokumentInformasjonUtleder(repositoryProvider)
        .utledKlagebehandlingForSvar(behandling.id)
}