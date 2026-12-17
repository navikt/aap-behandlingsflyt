package no.nav.aap.behandlingsflyt.behandling.fattevedtak

import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import no.nav.aap.behandlingsflyt.BaseApiTest
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryRegistry
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test

@Fakes
@Tag("db")
class FatteVedtakGrunnlagApiTest : BaseApiTest() {
    @Test
    fun `endretSidenSist viser hvilke behov saksbehandler har løst siden siste beslutterrunde`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        val behovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        val sykdom = Definisjon.AVKLAR_SYKDOM
        val bistand = Definisjon.AVKLAR_BISTANDSBEHOV
        val fatteVedtak = Definisjon.FATTE_VEDTAK
        val foreslåVedtak = Definisjon.FORESLÅ_VEDTAK
        val saksbehandler = Bruker("S123456")
        val beslutter = Bruker("B123456")
        listOf(sykdom, bistand, foreslåVedtak, fatteVedtak).forEach {
            InMemoryAvklaringsbehovRepository.opprett(behandling.id, it, it.løsesISteg)
        }
        behovene.løsAvklaringsbehov(sykdom, "Oppfylt", saksbehandler)
        behovene.løsAvklaringsbehov(bistand, "Oppfylt", saksbehandler)
        behovene.løsAvklaringsbehov(foreslåVedtak, "", saksbehandler)

        TestDataSource().use { dataSource ->
            testApplication {
                installApplication {
                    fatteVedtakGrunnlagApi(dataSource, inMemoryRepositoryRegistry, testGatewayProvider())
                }
                val klient = createClient()
                val token = getToken().token()
                suspend fun hentFlagg(): Map<AvklaringsbehovKode, Boolean?> {
                    val svar = klient.get("/api/behandling/${behandling.referanse.referanse}/grunnlag/fatte-vedtak") {
                        header("Authorization", "Bearer $token")
                    }
                    assertThat(svar.status).isEqualTo(HttpStatusCode.OK)
                    return svar.body<FatteVedtakGrunnlagResponse>().vurderinger.associate {
                        it.definisjon to it.endretSidenSist
                    }
                }

                assertThat(hentFlagg()).isEqualTo(mapOf(sykdom.kode to null, bistand.kode to null))

                behovene.vurderTotrinn(sykdom, false, "Vurder på nytt", beslutter)
                behovene.løsAvklaringsbehov(fatteVedtak, "", beslutter)
                behovene.løsAvklaringsbehov(sykdom, "", SYSTEMBRUKER)
                behovene.løsAvklaringsbehov(bistand, "Oppfylt", saksbehandler)
                assertThat(hentFlagg()).isEqualTo(mapOf(sykdom.kode to false, bistand.kode to true))

                behovene.løsAvklaringsbehov(sykdom, "Oppfylt", saksbehandler)
                behovene.løsAvklaringsbehov(foreslåVedtak, "", saksbehandler)
                assertThat(hentFlagg()).isEqualTo(mapOf(sykdom.kode to true, bistand.kode to true))

                behovene.vurderTotrinn(bistand, false, "Vurder på nytt", beslutter)
                behovene.løsAvklaringsbehov(fatteVedtak, "", beslutter)
                assertThat(hentFlagg()).isEqualTo(mapOf(sykdom.kode to false, bistand.kode to false))
            }
        }
    }
}
