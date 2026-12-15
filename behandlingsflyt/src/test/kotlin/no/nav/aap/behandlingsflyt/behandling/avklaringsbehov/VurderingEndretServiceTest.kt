package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.opprettSak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class VurderingEndretServiceTest {
    @Test
    fun `alle totrinnsbehov med bevart grunnlag har en faglig sammenligning`() {
        val tjeneste = VurderingEndretService(inMemoryRepositoryProvider)
        val runde = LocalDateTime.now().minusDays(1)
        val løsning = Endring(Status.AVSLUTTET, runde.plusHours(1), "", endretAv = Bruker("S123456"))
        Definisjon.entries.filter { it.kreverToTrinn }.forEach { definisjon ->
            val behov = Avklaringsbehov(1, definisjon, listOf(løsning), definisjon.løsesISteg, true)
            val endret = tjeneste.endretSidenSisteBeslutterrunde(BehandlingId(1), behov, runde)
            // V1.192 fjernet grunnlaget for det utgåtte behovet. Det må gi ukjent, ikke uendret.
            val forventet = if (definisjon == Definisjon.EFFEKTUER_11_7) null else true
            assertThat(endret).describedAs(definisjon.name).isEqualTo(forventet)
        }
    }

    @Test
    @Tag("db")
    fun `alle sammenligninger kan lese både historisk og aktivt grunnlag i Postgres`() {
        TestDataSource().use { dataSource ->
            dataSource.transaction { connection ->
                val id = finnEllerOpprettBehandling(connection, opprettSak(connection, LocalDate.now())).id
                val tjeneste = VurderingEndretService(postgresRepositoryRegistry.provider(connection))
                val runde = LocalDateTime.now()
                val løsning = Endring(Status.AVSLUTTET, runde.minusHours(1), "", endretAv = Bruker("S123456"))
                for (definisjon in Definisjon.entries.filter { it.kreverToTrinn } - Definisjon.EFFEKTUER_11_7) {
                    val behov = Avklaringsbehov(1, definisjon, listOf(løsning), definisjon.løsesISteg, true)
                    assertThat(tjeneste.endretSidenSisteBeslutterrunde(id, behov, runde))
                        .describedAs(definisjon.name).isFalse()
                }
            }
        }
    }
}
