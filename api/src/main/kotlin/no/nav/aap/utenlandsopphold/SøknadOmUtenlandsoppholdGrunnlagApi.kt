package no.nav.aap.utenlandsopphold

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.route
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehovene
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvService
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.flate.BehandlingReferanseService
import no.nav.aap.behandlingsflyt.tilgang.kanSaksbehandle
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.getGrunnlag
import javax.sql.DataSource

fun NormalOpenAPIRoute.søknadOmUtenlandsoppholdGrunnlagApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider
) {
    route("/api/behandling/{referanse}/grunnlag/soknad-om-utenlandsopphold") {
        getGrunnlag<BehandlingReferanse, SøknadOmUtenlandsoppholdGrunnlagResponse>(
            relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
            behandlingPathParam = BehandlingPathParam("referanse"),
            påkrevdRolle = Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD.løsesAv
        ) { req ->
            val respons = dataSource.transaction(readOnly = true) { connection ->
                val repositoryProvider = repositoryRegistry.provider(connection)
                val behandling = BehandlingReferanseService(repositoryProvider.provide<BehandlingRepository>())
                    .behandling(req)
                val repository = repositoryProvider.provide<SøknadOmUtenlandsoppholdRepository>()
                val vurdertAvService = VurdertAvService(repositoryProvider, gatewayProvider)

                val vedtatt = behandling.forrigeBehandlingId?.let { repository.hentHvisEksisterer(it) }
                val gjeldende = repository.hentHvisEksisterer(behandling.id)
                fun List<Opphold>.nye() = filter { it.vurdertIBehandling == behandling.id }
                // Uten gjeldende grunnlag er ingenting vurdert i behandlingen, og ingenting er slettet.
                fun List<Opphold>.slettede() = gjeldende?.let { g -> filterNot { it in g.alleOpphold() } }.orEmpty()

                SøknadOmUtenlandsoppholdGrunnlagResponse(
                    harTilgangTilÅSaksbehandle = kanSaksbehandle() && !behandling.status().erVedtatt(),
                    kanEndreVedtatte = behandling.årsakTilOpprettelse == ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE &&
                        !vedtatt?.alleOpphold().isNullOrEmpty(),
                    vedtatteGodkjente = vedtatt?.godkjente.orEmpty().map { it.tilResponse(vurdertAvService) },
                    vedtatteUnderkjente = vedtatt?.underkjente.orEmpty().map { it.tilResponse(vurdertAvService) },
                    vedtatteBegrunnelser = vedtatt?.begrunnelser.orEmpty().map { it.tilResponse(vurdertAvService) },
                    nyeGodkjente = gjeldende?.godkjente.orEmpty().nye().map { it.tilResponse(vurdertAvService) },
                    nyeUnderkjente = gjeldende?.underkjente.orEmpty().nye().map { it.tilResponse(vurdertAvService) },
                    slettedeGodkjente = vedtatt?.godkjente.orEmpty().slettede()
                        .map { it.tilResponse(vurdertAvService) },
                    slettedeUnderkjente = vedtatt?.underkjente.orEmpty().slettede()
                        .map { it.tilResponse(vurdertAvService) },
                    begrunnelse = gjeldende?.begrunnelser
                        ?.firstOrNull { it.vurdertIBehandling == behandling.id }
                        ?.tilResponse(vurdertAvService)
                        ?: repositoryProvider.provide<AvklaringsbehovRepository>()
                            .hentAvklaringsbehovene(behandling.id)
                            .ingenEndring(behandling.id, vurdertAvService),
                )
            }
            respond(respons)
        }
    }
}

/**
 * Ved ingen endring lagres ingenting i grunnlaget. Har avklaringsbehovet likevel en løsning, er utfallet ingen endring,
 * og begrunnelsen står på avklaringsbehovet.
 */
private fun Avklaringsbehovene.ingenEndring(
    behandlingId: BehandlingId,
    vurdertAvService: VurdertAvService,
): UtenlandsoppholdBegrunnelseResponse? {
    val løsning = hentBehovForDefinisjon(Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD)
        ?.aktivHistorikk
        ?.lastOrNull { it.status == Status.AVSLUTTET && it.endretAv != SYSTEMBRUKER }
        ?: return null
    return UtenlandsoppholdBegrunnelseResponse(
        utfall = SøknadOmUtenlandsoppholdUtfall.INGEN_ENDRING,
        begrunnelse = løsning.begrunnelse,
        vurderingerMeta = vurdertAvService.byggVurderingerMeta(
            definisjon = Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD,
            behandlingId = behandlingId,
            vurdertAv = vurdertAvService.medNavnOgEnhet(løsning.endretAv, løsning.tidsstempel),
        ),
    )
}
