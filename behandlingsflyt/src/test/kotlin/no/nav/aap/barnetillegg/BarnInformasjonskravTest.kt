package no.nav.aap.barnetillegg

import io.mockk.mockk
import no.nav.aap.behandlingsflyt.help.FakePdlGateway
import no.nav.aap.behandlingsflyt.help.flytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.FakeTidligereVurderinger
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class BarnInformasjonskravTest {
    @Test
    fun `oppslag etter registerbarn er relevant ved Arena-migrering`() {
        val gatewayProvider = createGatewayProvider { register<AlleAvskruddUnleash>() }
        val informasjonskrav = BarnInformasjonskrav(
            barnRepository = inMemoryRepositoryProvider.provide(),
            personRepository = inMemoryRepositoryProvider.provide(),
            barnGateway = mockk(),
            identGateway = FakePdlGateway,
            tidligereVurderinger = FakeTidligereVurderinger(),
            sakService = SakService(inMemoryRepositoryProvider, gatewayProvider),
            behandlingService = BehandlingService(inMemoryRepositoryProvider, gatewayProvider)
        )
        val (sak, migrering) = opprettInMemorySakOgBehandling(
            vurderingsbehov = listOf(Vurderingsbehov.MIGRERING_FRA_ARENA),
            årsakTilOpprettelse = ÅrsakTilOpprettelse.MIGRERING_FRA_ARENA,
            medKrav = false
        )
        val kontekst = flytKontekstMedPerioder {
            behandling = migrering
            rettighetsperiode = sak.rettighetsperiode
            vurderingType = VurderingType.MIGERING_FRA_ARENA
            vurderingsbehovRelevanteForSteg = setOf(Vurderingsbehov.MIGRERING_FRA_ARENA)
        }

        assertThat(informasjonskrav.erRelevant(kontekst, StegType.START_BEHANDLING, oppdatert = null)).isTrue()
    }
}
