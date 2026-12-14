package no.nav.aap.behandlingsflyt.behandling.krav

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.route
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokumentRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.flate.BehandlingReferanseService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.tilgang.kanSaksbehandle
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.krav.KravOgAvslag11_27
import no.nav.aap.tilgang.getGrunnlag
import javax.sql.DataSource

fun NormalOpenAPIRoute.kravGrunnlagApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider
) {
    route("api/behandling/{referanse}/grunnlag/krav") {
        getGrunnlag<BehandlingReferanse, KravGrunnlagDto>(
            relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
            behandlingPathParam = BehandlingPathParam("referanse"),
            påkrevdRolle = Definisjon.VURDER_KRAV.løsesAv
        ) { req ->
            val response = dataSource.transaction(readOnly = true) { connection ->
                val repositoryProvider = repositoryRegistry.provider(connection)
                val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                val kravRepository: KravRepository = repositoryProvider.provide()
                val mottattDokumentRepository: MottattDokumentRepository = repositoryProvider.provide()
                val avslag11_27Repository: Avslag11_27Repository = repositoryProvider.provide()

                val behandling = BehandlingReferanseService(behandlingRepository).behandling(req)

                val kravGrunnlag = kravRepository.hentHvisEksisterer(behandlingId = behandling.id)
                val vedtattKravGrunnlag =
                    behandling.forrigeBehandlingId?.let { kravRepository.hentHvisEksisterer(behandlingId = it) }

                val kravOgAvslag = KravOgAvslag11_27(
                    kravGrunnlag ?: KravGrunnlag(emptySet()),
                    avslag11_27Repository.hentHvisEksisterer(behandling.id),
                )

                val gjeldendeVurderinger =
                    kravGrunnlag?.gjeldendeVurderinger().orEmpty().map { it.somDto(kravOgAvslag) }
                val nyeKrav = kravGrunnlag
                    ?.vurderinger?.filter { it.vurdertIBehandling == behandling.id }.orEmpty()
                    .sortedBy { it.journalpostId?.identifikator }

                val nyeVurderinger = nyeKrav.map { it.somDto(kravOgAvslag) }

                val sisteVedtatte =
                    vedtattKravGrunnlag?.gjeldendeVurderinger().orEmpty().map { it.somDto(kravOgAvslag) }

                val søknaderISak =   mottattDokumentRepository.hentDokumenterAvType(behandling.sakId, InnsendingType.SØKNAD)

                val søknaderUtenKravvurdering =
                    mottattDokumentRepository.hentDokumenterAvType(behandling.id, InnsendingType.SØKNAD)
                        .filter { søknad -> nyeKrav.none { krav -> krav.forJournalpostId(søknad.referanse.asJournalpostId) } }
                        .map { it.tilSøknadUtenKravDto() }
                
                val erManuellVurderingPåskrudd =
                    gatewayProvider.provide<UnleashGateway>().isEnabled(BehandlingsflytFeature.KravManuellVurdering)

                val erMigreringsbehandling = behandling.årsakTilOpprettelse === ÅrsakTilOpprettelse.MIGRERING_FRA_ARENA
                val harMigrertKravIGrunnlag = kravGrunnlag?.gjeldendeMigrertKrav() != null

                KravGrunnlagDto(
                    harTilgangTilÅSaksbehandle = kanSaksbehandle() && (erManuellVurderingPåskrudd || harMigrertKravIGrunnlag || erMigreringsbehandling),
                    nyeVurderinger = nyeVurderinger,
                    vedtatteVurderinger = sisteVedtatte,
                    gjeldendeVurderinger = gjeldendeVurderinger,
                    søknaderUtenKravvurdering = søknaderUtenKravvurdering,
                    søknader = søknaderISak.map { it.tilSøknadUtenKravDto() },
                    harFlereIkkeAvslåtteKrav = kravOgAvslag.harFlereIkkeAvslåtteKrav(),
                )

            }
            respond(response)

        }
    }
}

fun MottattDokument.tilSøknadUtenKravDto() = SøknadUtenKravDto(
    journalpostId = this.referanse.asJournalpostId,
    mottattTidspunkt = this.mottattTidspunkt
)