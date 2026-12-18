package no.nav.aap.behandlingsflyt.behandling.grunnlag.avslag_11_27

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.route
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvService
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.tilgang.kanSaksbehandle
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.krav.KravOgAvslag11_27
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.getGrunnlag
import java.time.ZoneId
import javax.sql.DataSource

fun NormalOpenAPIRoute.avslag11_27GrunnlagApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider,
) {
    route("/api/behandling/{referanse}/grunnlag/avslag-11-27") {
        getGrunnlag<BehandlingReferanse, Avslag11_27GrunnlagDto>(
            relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
            behandlingPathParam = BehandlingPathParam("referanse"),
            påkrevdRolle = Definisjon.VURDER_AVSLAG_11_27.løsesAv
        ) { req ->
            val avslag11_27grunnlagDto = dataSource.transaction(readOnly = true) { connection ->
                val repositoryProvider = repositoryRegistry.provider(connection)
                val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                val avslag_11_27Repository = repositoryProvider.provide<Avslag11_27Repository>()
                val kravRepository = repositoryProvider.provide<KravRepository>()
                val vurdertAvService = VurdertAvService(repositoryProvider, gatewayProvider)

                val behandling = behandlingRepository.hent(BehandlingReferanse(req.referanse))
                val kravGrunnlag = kravRepository.hentHvisEksisterer(behandling.id)

                val kravMedDatoListe = kravGrunnlag?.let(Avslag11_27Grunnlag::kravSomSkalVurderes).orEmpty()

                val kravListeDto = Avslag11_27KravDto.avslag11_27TilDto(kravMedDatoListe)

                val avslag11_27Grunnlag = avslag_11_27Repository.hentHvisEksisterer(behandling.id)
                val alleVurderinger = avslag11_27Grunnlag?.vurderinger.orEmpty()

                val kravSomMåAvslås = kravGrunnlag
                    ?.let { KravOgAvslag11_27(it, avslag11_27Grunnlag).kravSomMåAvslås() }
                    .orEmpty()
                    .map { it.referanse.verdi }

                val nyVurderinger = alleVurderinger.filter { it.vurdertIBehandling == behandling.id }

                val vedtatteVurderinger = alleVurderinger.filter { it.vurdertIBehandling != behandling.id }

                Avslag11_27GrunnlagDto(
                    harTilgangTilÅSaksbehandle = kanSaksbehandle(),
                    krav = kravListeDto,
                    vurderinger = mapVurderingerTilDto(nyVurderinger, vurdertAvService),
                    vedtatteVurdering = mapVurderingerTilDto(vedtatteVurderinger, vurdertAvService),
                    kravSomMåAvslås = kravSomMåAvslås,
                )
            }
            respond(avslag11_27grunnlagDto)
        }
    }
}

private fun mapVurderingerTilDto(
    vurderinger: List<Avslag11_27Vurdering>,
    vurdertAvService: VurdertAvService
): List<Avslag11_27VurderingDto> {
    return vurderinger.map { vurdering ->
        Avslag11_27VurderingDto(
            referanse = vurdering.referanse.verdi.toString(),
            begrunnelse = vurdering.begrunnelse,
            harAnnenFullYtelse = vurdering.harAnnenFullYtelse,
            brukersYtelse = vurdering.brukersYtelse,
            brukersYtelseTom = vurdering.brukersYtelseTom,
            harSykepengegrunnlagOver2G = vurdering.harSykepengegrunnlagOver2G,
            harArbeidsgiverSykepengerUtbetaling = vurdering.harArbeidsgiverSykepengerUtbetaling,
            skalAvslås1127 = vurdering.skalAvslås1127,
            vurderingerMeta = vurdertAvService.byggVurderingerMeta(
                definisjon = Definisjon.VURDER_AVSLAG_11_27,
                behandlingId = vurdering.vurdertIBehandling,
                vurdertAv = vurdertAvService.medNavnOgEnhet(
                    ident = vurdering.vurdertAv,
                    dato = vurdering.opprettet.atZone(ZoneId.systemDefault()).toLocalDate(),
                )
            )
        )
    }
}
