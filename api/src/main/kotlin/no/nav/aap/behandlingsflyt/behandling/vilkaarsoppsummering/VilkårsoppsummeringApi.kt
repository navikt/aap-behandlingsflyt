package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.route
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.AnsattInfoGateway
import no.nav.aap.behandlingsflyt.behandling.ansattinfo.EnhetGateway
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.flate.BehandlingReferanseService
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoBulkGateway
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.getGrunnlag
import javax.sql.DataSource

fun NormalOpenAPIRoute.vilkaarsoppsummeringApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider
) {
    route("/api/behandling") {
        route("/{referanse}/vilkaarsoppsummering").getGrunnlag<BehandlingReferanse, VilkårsoppsummeringResponse>(
            relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
            behandlingPathParam = BehandlingPathParam("referanse"),
            påkrevdRolle = Definisjon.FORESLÅ_VEDTAK.løsesAv
        ) { behandlingReferanse ->
            if (!gatewayProvider.provide<UnleashGateway>().isEnabled(BehandlingsflytFeature.VilkaarsoppsummeringForeslaaVedtak)) {
                respond(VilkårsoppsummeringResponse(emptyList()))
                return@getGrunnlag
            }
            val (utkast, avklaringsbehovGrunnlag) = dataSource.transaction(readOnly = true) { connection ->
                val repositoryProvider = repositoryRegistry.provider(connection)
                val behandling = BehandlingReferanseService(repositoryProvider.provide<BehandlingRepository>())
                    .behandling(behandlingReferanse)
                val avklaringsbehovene = VilkårsoppsummeringService(repositoryProvider, gatewayProvider).utled(behandling)
                avklaringsbehovene to VilkårsoppsummeringAvklaringsbehovGrunnlag.hent(avklaringsbehovene, behandling, repositoryProvider, gatewayProvider)
            }

            // Navneoppslag mot eksterne tjenester skjer etter at databasetransaksjonen er lukket
            respond(
                avklaringsbehovGrunnlag.leggPå(
                    utkast.medBarnePersoninfo(gatewayProvider.provide<PersoninfoBulkGateway>()).tilResponse(
                        gatewayProvider.provide<AnsattInfoGateway>(),
                        gatewayProvider.provide<EnhetGateway>()
                    )
                )
            )
        }
    }
}
