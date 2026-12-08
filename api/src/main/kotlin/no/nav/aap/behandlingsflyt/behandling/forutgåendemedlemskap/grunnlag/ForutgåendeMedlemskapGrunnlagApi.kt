package no.nav.aap.behandlingsflyt.behandling.forutgåendemedlemskap.grunnlag

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.route
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovMetadataService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.lovvalg.ForutgåendeMedlemskapRegisterOgSøknadGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeMedlemskapVurderingService
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.utenlandsopphold.OppgittUtenlandsopplysningerRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningForutgåendeRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.komponenter.repository.RepositoryProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingRepository
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvService
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.ForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.gjeldendeVurderinger
import no.nav.aap.behandlingsflyt.forretningsflyt.steg.VurderForutgåendeMedlemskapSteg
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.flate.BehandlingReferanseService
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.tilgang.kanSaksbehandle
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.getGrunnlag
import java.time.LocalDate
import javax.sql.DataSource

fun NormalOpenAPIRoute.forutgåendeMedlemskapApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider,
) {
    route("/api/behandling") {
        route("/{referanse}/grunnlag/forutgaaendemedlemskap") {
            getGrunnlag<BehandlingReferanse, PeriodisertForutgåendeMedlemskapGrunnlagResponse>(
                relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                behandlingPathParam = BehandlingPathParam("referanse"),
                påkrevdRolle =  Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP.løsesAv
            ) { req ->
                val grunnlag = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                    val medlemskapRepository =
                        repositoryProvider
                            .provide<ForutgåendeMedlemskapRepository>()
                    val sakRepository = repositoryProvider.provide<SakRepository>()
                    val avklaringsbehovRepository = repositoryProvider.provide<AvklaringsbehovRepository>()
                    val vurderForutgåendeMedlemskapSteg = VurderForutgåendeMedlemskapSteg.konstruer(repositoryProvider, gatewayProvider)
                    val avklaringsbehovMetadataService = AvklaringsbehovMetadataService(repositoryProvider, gatewayProvider)

                    val behandling = BehandlingReferanseService(behandlingRepository).behandling(req)
                    val sak = sakRepository.hent(behandling.sakId)
                    val vurdertAvService = VurdertAvService(repositoryProvider, gatewayProvider)
                    val delvurderingRepository = repositoryProvider.provide<ForutgåendeDelvurderingRepository>()
                    val delvurderingerPerBehandling = mutableMapOf<BehandlingId, List<ForutgåendeDelvurderingerGrunnlag>>()
                    fun delvurderingerFor(vurdertIBehandling: BehandlingId, vurderingFom: LocalDate) =
                        delvurderingerPerBehandling
                            .getOrPut(vurdertIBehandling) { delvurderingRepository.hentAlle(vurdertIBehandling) }
                            .delvurderingForVurdering(vurderingFom)

                    val grunnlag = medlemskapRepository.hentHvisEksisterer(behandling.id)
                    val delvurderinger = hentDelvurderinger(repositoryProvider, behandling, sak.rettighetsperiode)
                    val nyeVurderinger = grunnlag?.vurderinger?.filter { it.vurdertIBehandling == behandling.id }
                    val gjeldendeVedtatteVurderinger =
                        grunnlag?.vurderinger?.filter { it.vurdertIBehandling != behandling.id }?.gjeldendeVurderinger()
                            ?: Tidslinje()

                    val avklaringsbehov = avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
                    val behøverVurderinger =
                        avklaringsbehov.hentBehovForDefinisjon(Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP)
                            ?.perioderVedtaketBehøverVurdering()
                            .orEmpty()

                    // Dersom steget behøver en vurdering, skal det ikke lenger være overstyrt i denne behandlingen
                    val overstyrt = nyeVurderinger?.any { it.overstyrt } ?: false && behøverVurderinger.isEmpty()

                    PeriodisertForutgåendeMedlemskapGrunnlagResponse(
                        harTilgangTilÅSaksbehandle = kanSaksbehandle(),
                        overstyrt = overstyrt,
                        behøverVurderinger = behøverVurderinger.toList(),
                        kanVurderes = listOf(sak.rettighetsperiode),
                        delvurderinger = delvurderinger,
                        nyeVurderinger = nyeVurderinger?.map {
                            it.toResponse(vurdertAvService, delvurderinger = delvurderingerFor(it.vurdertIBehandling, it.fom))
                        } ?: emptyList(),
                        sisteVedtatteVurderinger = gjeldendeVedtatteVurderinger
                            .komprimer()
                            .segmenter()
                            .map { segment ->
                                val verdi = segment.verdi
                                verdi.toResponse(
                                    vurdertAvService = vurdertAvService,
                                    fom = segment.fom(),
                                    tom = if (segment.tom().isEqual(Tid.MAKS)) null else segment.tom(),
                                    delvurderinger = delvurderingerFor(verdi.vurdertIBehandling, segment.fom())
                                )
                            },
                        ikkeRelevantePerioder = avklaringsbehovMetadataService.perioderSomSkalFremhevesSomIkkeRelevant(vurderForutgåendeMedlemskapSteg, behandling)
                    )
                }

                respond(grunnlag)
            }
        }
    }
}

internal fun hentDelvurderinger(
    repositoryProvider: RepositoryProvider,
    behandling: Behandling,
    rettighetsperiode: Periode
): List<ForutgåendeDelvurderingForKravResponse> {
    val lagrede = repositoryProvider.provide<ForutgåendeDelvurderingRepository>().hentAlle(behandling.id)
    if (lagrede.isNotEmpty()) {
        return lagrede.map { it.tilDelvurderingForKrav() }
    }

    val personopplysning = repositoryProvider.provide<PersonopplysningForutgåendeRepository>()
        .hentHvisEksisterer(behandling.id) ?: return emptyList()
    val medlemskap = repositoryProvider.provide<ForutgåendeMedlemskapRepository>()
        .hentHvisEksisterer(behandling.id)
    val utenlandsopplysninger = repositoryProvider.provide<OppgittUtenlandsopplysningerRepository>()
    val utenlandsopphold = utenlandsopplysninger.hentOppgittUtenlandsOppholdHvisEksisterer(behandling.id)
        ?: utenlandsopplysninger.hentSistRelevanteOppgitteUtenlandsOppholdHvisEksisterer(behandling.sakId)

    val grunnlag = ForutgåendeMedlemskapRegisterOgSøknadGrunnlag.fra(
        medlemskap, personopplysning, utenlandsopphold
    )
    return listOf(ForutgåendeDelvurderingForKravResponse(
        relevantDato = rettighetsperiode.fom,
        delvurdering = ForutgåendeMedlemskapVurderingService.vurderTilhørighet(grunnlag, rettighetsperiode)
    ))
}
