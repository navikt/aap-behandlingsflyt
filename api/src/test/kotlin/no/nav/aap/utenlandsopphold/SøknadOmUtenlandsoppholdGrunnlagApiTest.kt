package no.nav.aap.utenlandsopphold

import com.fasterxml.jackson.databind.JsonNode
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.time.LocalDate
import java.time.LocalDateTime
import no.nav.aap.behandlingsflyt.BaseApiTest
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehovene
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.GradBehov
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.StegTilstand
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.StegStatus
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.test.AzureTokenGen
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.MockDataSource
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySøknadOmUtenlandsoppholdRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryRegistry
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@Fakes
class SøknadOmUtenlandsoppholdGrunnlagApiTest : BaseApiTest() {

    @Test
    fun `skiller vedtatte opphold fra nye opphold og begrunnelsen i denne behandlingen`() {
        val sak = opprettInMemorySak()
        val forrige = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        val behandling = opprettBehandling(sak, TypeBehandling.Utenlandsopphold, forrigeBehandlingId = forrige.id)
        val vedtatt = SøknadOmUtenlandsoppholdGrunnlag(
            godkjente = listOf(opphold("SWE", 1, 10, forrige.id)),
            underkjente = emptyList(),
            begrunnelser = listOf(begrunnelse("Vedtatt", forrige.id)),
        )
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(forrige.id, vedtatt)
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(
            behandling.id,
            vedtatt.copy(
                underkjente = listOf(opphold("DNK", 20, 25, behandling.id)),
                begrunnelser = vedtatt.begrunnelser + begrunnelse("Ny", behandling.id),
            )
        )

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.at("/vedtatteGodkjente/0/land").asText()).isEqualTo("SWE")
        assertThat(respons.at("/vedtatteBegrunnelser").map { it.at("/begrunnelse").asText() }).containsExactly("Vedtatt")
        assertThat(respons.at("/nyeGodkjente").size()).isZero
        assertThat(respons.at("/nyeUnderkjente/0/land").asText()).isEqualTo("DNK")
        assertThat(respons.at("/nyeUnderkjente/0/fom").asText()).isEqualTo("2026-01-20")
        assertThat(respons.at("/begrunnelse/begrunnelse").asText()).isEqualTo("Ny")
        assertThat(respons.at("/begrunnelse/utfall").asText()).isEqualTo("UNDERKJENT")
    }

    @Test
    fun `viser slettede opphold og erstatningen blant de nye`() {
        val sak = opprettInMemorySak()
        val forrige = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        val behandling = opprettBehandling(sak, TypeBehandling.Utenlandsopphold, forrigeBehandlingId = forrige.id)
        val uendret = opphold("SWE", 1, 10, forrige.id)
        val vedtatt = SøknadOmUtenlandsoppholdGrunnlag(
            godkjente = listOf(uendret),
            underkjente = listOf(opphold("DNK", 20, 25, forrige.id)),
            begrunnelser = listOf(begrunnelse("Vedtatt", forrige.id)),
        )
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(forrige.id, vedtatt)
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(
            behandling.id,
            vedtatt.copy(
                godkjente = listOf(uendret, opphold("DNK", 21, 26, behandling.id)),
                underkjente = emptyList(),
                begrunnelser = vedtatt.begrunnelser + begrunnelse("Ny", behandling.id),
            )
        )

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.at("/nyeGodkjente").map { it.at("/fom").asText() }).containsExactly("2026-01-21")
        assertThat(respons.at("/slettedeUnderkjente/0/fom").asText()).isEqualTo("2026-01-20")
        assertThat(respons.at("/slettedeGodkjente").size()).isZero
    }

    @Test
    fun `ingen endring viser begrunnelsen fra avklaringsbehovet`() {
        val sak = opprettInMemorySak()
        val forrige = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        val behandling = opprettBehandling(sak, TypeBehandling.Utenlandsopphold, forrigeBehandlingId = forrige.id)
        val vedtatt = SøknadOmUtenlandsoppholdGrunnlag(
            godkjente = listOf(opphold("SWE", 1, 10, forrige.id)),
            underkjente = emptyList(),
            begrunnelser = listOf(begrunnelse("Vedtatt", forrige.id)),
        )
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(forrige.id, vedtatt)
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(behandling.id, vedtatt)
        Avklaringsbehovene(InMemoryAvklaringsbehovRepository, behandling.id).apply {
            opprett(
                Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD,
                StegType.VURDER_SØKNAD_UTENLANDSOPPHOLD,
                perioderSomIkkeErTilstrekkeligVurdert = null,
                perioderVedtaketBehøverVurdering = null,
                perioderVilkåretErRelevant = null,
                gradBehov = GradBehov.PÅKREVD,
            )
            løsAvklaringsbehov(Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD, "Ingen endring", Bruker("Z123456"))
        }

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.at("/begrunnelse/utfall").asText()).isEqualTo("INGEN_ENDRING")
        assertThat(respons.at("/begrunnelse/begrunnelse").asText()).isEqualTo("Ingen endring")
        assertThat(respons.at("/begrunnelse/vurderingerMeta/vurdertAv/ident").asText()).isEqualTo("Z123456")
        assertThat(respons.at("/slettedeGodkjente").size()).isZero
    }

    @Test
    fun `vedtatte opphold kan bare endres i manuelt opprettet behandling med vedtatte opphold`() {
        val sak = opprettInMemorySak()
        val forrige = opprettBehandling(sak, TypeBehandling.Utenlandsopphold)
        InMemorySøknadOmUtenlandsoppholdRepository.lagre(
            forrige.id,
            SøknadOmUtenlandsoppholdGrunnlag(listOf(opphold("SWE", 1, 10, forrige.id)), emptyList(), emptyList()),
        )
        val søknad = opprettBehandling(sak, TypeBehandling.Utenlandsopphold, forrigeBehandlingId = forrige.id)
        val manuell = opprettManuellBehandling(sak, forrigeBehandlingId = forrige.id)
        val manuellUtenVedtatte = opprettManuellBehandling(opprettInMemorySak(), forrigeBehandlingId = null)

        assertThat(hentGrunnlag(søknad.referanse.referanse.toString()).at("/kanEndreVedtatte").asBoolean()).isFalse
        assertThat(hentGrunnlag(manuell.referanse.referanse.toString()).at("/kanEndreVedtatte").asBoolean()).isTrue
        assertThat(
            hentGrunnlag(manuellUtenVedtatte.referanse.referanse.toString()).at("/kanEndreVedtatte").asBoolean()
        ).isFalse
    }

    @Test
    fun `uten grunnlag er listene tomme og begrunnelsen null`() {
        val behandling = opprettBehandling(opprettInMemorySak(), TypeBehandling.Utenlandsopphold)

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.at("/vedtatteGodkjente").size()).isZero
        assertThat(respons.at("/nyeGodkjente").size()).isZero
        assertThat(respons.at("/slettedeGodkjente").size()).isZero
        assertThat(respons.get("begrunnelse").isNull).isTrue
    }

    @Test
    fun `saksbehandler har tilgang til å saksbehandle når aktivt steg er vurder søknad om utenlandsopphold`() {
        val behandling = opprettBehandling(opprettInMemorySak(), TypeBehandling.Utenlandsopphold)
        InMemoryBehandlingRepository.leggTilNyttAktivtSteg(
            behandling.id,
            StegTilstand(
                stegType = StegType.VURDER_SØKNAD_UTENLANDSOPPHOLD,
                stegStatus = StegStatus.AVKLARINGSPUNKT
            )
        )

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.at("/harTilgangTilÅSaksbehandle").asBoolean()).isTrue
    }

    @Test
    fun `saksbehandler har ikke tilgang til å saksbehandle når behandlingen er vedtatt`() {
        val behandling = opprettBehandling(opprettInMemorySak(), TypeBehandling.Utenlandsopphold)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.IVERKSETTES)

        val respons = hentGrunnlag(behandling.referanse.referanse.toString())

        assertThat(respons.at("/harTilgangTilÅSaksbehandle").asBoolean()).isFalse
    }

    @Test
    fun `kall uten token gir 401`() {
        val behandling = opprettBehandling(opprettInMemorySak(), TypeBehandling.Utenlandsopphold)

        testApplication {
            installApplication { api() }

            val response = createClient().get(url(behandling.referanse.referanse.toString()))

            assertThat(response.status).isEqualTo(HttpStatusCode.Unauthorized)
        }
    }

    private fun hentGrunnlag(referanse: String): JsonNode {
        lateinit var respons: JsonNode
        testApplication {
            installApplication { api() }

            val response = createClient().get(url(referanse)) {
                bearerAuth(AzureTokenGen("behandlingsflyt").generate(false, "behandlingsflyt", "Z123456"))
            }

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)
            respons = response.body()
        }
        return respons
    }

    private fun com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute.api() =
        søknadOmUtenlandsoppholdGrunnlagApi(
            dataSource = MockDataSource(),
            repositoryRegistry = inMemoryRepositoryRegistry,
            gatewayProvider = testGatewayProvider(),
        )

    private fun opprettManuellBehandling(sak: Sak, forrigeBehandlingId: BehandlingId?) =
        InMemoryBehandlingRepository.opprettBehandling(
            sak.id,
            typeBehandling = TypeBehandling.Utenlandsopphold,
            forrigeBehandlingId = forrigeBehandlingId,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.SØKNAD_UTENLANDSOPPHOLD)),
                årsak = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
            ),
        )

    private fun url(referanse: String) = "/api/behandling/$referanse/grunnlag/soknad-om-utenlandsopphold"

    private fun opphold(land: String, fraDag: Int, tilDag: Int, behandlingId: BehandlingId) = Opphold(
        land,
        Periode(LocalDate.of(2026, 1, fraDag), LocalDate.of(2026, 1, tilDag)),
        Bruker("Z123456"),
        LocalDateTime.now(),
        behandlingId,
    )

    private fun begrunnelse(tekst: String, behandlingId: BehandlingId) =
        SøknadOmUtenlandsoppholdBegrunnelse(
            SøknadOmUtenlandsoppholdUtfall.UNDERKJENT,
            tekst,
            Bruker("Z123456"),
            LocalDateTime.now(),
            behandlingId,
        )
}
