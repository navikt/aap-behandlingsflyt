package no.nav.aap.behandlingsflyt.flyt

import no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringRepository
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.test.LokalUnleash
import no.nav.aap.komponenter.dbconnect.transaction
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SimuleringFlytTest : AbstraktFlytOrkestratorTest(LokalUnleash::class) {
    @Test
    fun `simuleringssteget lagrer simuleringsresultatet på behandlingen`() {
        val sak = happyCaseFørstegangsbehandling(sendMeldekort = false)
        val behandling = hentSisteOpprettedeBehandlingForSak(sak.id)

        val resultat = dataSource.transaction(readOnly = true) { connection ->
            postgresRepositoryRegistry.provider(connection)
                .provide<SimuleringRepository>()
                .hentHvisEksisterer(behandling.id)
        }

        assertThat(resultat).isNotNull()
    }
}
