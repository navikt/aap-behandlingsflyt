package no.nav.aap.behandlingsflyt.behandling.vedtakslengde

import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.testing.*
import no.nav.aap.behandlingsflyt.BaseApiTest
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendringstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.integrasjon.organisasjon.NomInfoGateway
import no.nav.aap.behandlingsflyt.integrasjon.organisasjon.NorgGateway
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.AzureTokenGen
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.MockDataSource
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryVedtakslengdeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryRegistry
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

@Fakes
class VedtakslengdeGrunnlagApiTest : BaseApiTest() {

    @Test
    fun `henter vedtakslengde grunnlag uten vurderinger`() {
        val sak = opprettInMemorySak(søknadsdato = LocalDate.of(2024, 1, 1))
        val behandling = opprettBehandling(sak, TypeBehandling.Førstegangsbehandling)

        testApplication {
            installApplication {
                vedtakslengdeGrunnlagApi(MockDataSource(), inMemoryRepositoryRegistry, createGatewayProvider {
                    register<NomInfoGateway>()
                    register<NorgGateway>()
                    register<AlleAvskruddUnleash>()
                })
            }

            val response = createClient().get("/api/behandling/${behandling.referanse.referanse}/grunnlag/vedtakslengde") {
                header("Authorization", "Bearer ${getToken().token()}")
            }

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)

            val body = response.body<VedtakslengdeGrunnlagResponse>()
            assertThat(body.sisteVedtatteVurderinger).isEmpty()
            assertThat(body.nyeVurderinger).isEmpty()
        }
    }

    @Test
    fun `henter vedtakslengde grunnlag med nye vurderinger`() {
        val sak = opprettInMemorySak(søknadsdato = LocalDate.of(2024, 1, 1))
        val behandling = opprettBehandling(sak, TypeBehandling.Førstegangsbehandling)
        val sluttdato = LocalDate.of(2025, 1, 1)

        InMemoryVedtakslengdeRepository.lagre(
            behandlingId = behandling.id,
            vurderinger = listOf(
                VedtakslengdeVurdering(
                    sluttdato = sluttdato,
                    utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
                    årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
                    vurdertAv = SYSTEMBRUKER,
                    vurdertIBehandling = behandling.id,
                    opprettet = Instant.parse("2024-01-01T12:00:00Z"),
                    begrunnelse = "Automatisk vurdert",
                )
            )
        )

        testApplication {
            installApplication {
                vedtakslengdeGrunnlagApi(MockDataSource(), inMemoryRepositoryRegistry, createGatewayProvider {
                    register<NomInfoGateway>()
                    register<NorgGateway>()
                    register<AlleAvskruddUnleash>()
                })
            }

            val response = createClient().get("/api/behandling/${behandling.referanse.referanse}/grunnlag/vedtakslengde") {
                header("Authorization", "Bearer ${getToken().token()}")
            }

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)

            val body = response.body<VedtakslengdeGrunnlagResponse>()
            assertThat(body.sisteVedtatteVurderinger).isEmpty()
            assertThat(body.nyeVurderinger).hasSize(1)
            assertThat(body.nyeVurderinger.first().sluttdato).isEqualTo(sluttdato)
            assertThat(body.nyeVurderinger.first().fom).isEqualTo(sak.rettighetsperiode.fom)
        }
    }

    @Test
    fun `viser ny manuell vurdering med samme sluttdato som tidligere vedtak`() {
        val søknadsdato = LocalDate.of(2024, 1, 1)
        val sak = opprettInMemorySak(søknadsdato = søknadsdato)
        val førstegangsbehandling = opprettBehandling(sak, TypeBehandling.Førstegangsbehandling)
        val revurdering = opprettBehandling(sak, TypeBehandling.Revurdering, førstegangsbehandling.id)
        val nesteRevurdering = opprettBehandling(sak, TypeBehandling.Revurdering, revurdering.id)
        val sluttdato = LocalDate.of(2025, 1, 1)
        val vedtatt = VedtakslengdeVurdering(
            sluttdato = sluttdato,
            utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
            årsaker = listOf(VedtakslengdeÅrsak.AUTOMATISK),
            vurdertAv = SYSTEMBRUKER,
            vurdertIBehandling = førstegangsbehandling.id,
            opprettet = Instant.parse("2024-01-01T12:00:00Z"),
            begrunnelse = "Automatisk vurdert"
        )
        val manuell = vedtatt.copy(
            årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
            vurdertAv = Bruker("Saksbehandler"),
            vurdertIBehandling = revurdering.id,
            opprettet = vedtatt.opprettet.plusSeconds(1),
            begrunnelse = "Beholder vedtatt sluttdato"
        )
        InMemoryVedtakslengdeRepository.lagre(førstegangsbehandling.id, listOf(vedtatt))
        InMemoryVedtakslengdeRepository.lagre(revurdering.id, listOf(vedtatt, manuell))

        testApplication {
            installApplication {
                vedtakslengdeGrunnlagApi(MockDataSource(), inMemoryRepositoryRegistry, createGatewayProvider {
                    register<NomInfoGateway>()
                    register<NorgGateway>()
                    register<AlleAvskruddUnleash>()
                })
            }

            val klient = createClient()
            val tilgangstoken = AzureTokenGen("behandlingsflyt").generate(false, "behandlingsflyt", "Z123456")
            val response = klient.get("/api/behandling/${revurdering.referanse.referanse}/grunnlag/vedtakslengde") {
                bearerAuth(tilgangstoken)
            }

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)

            val body = response.body<VedtakslengdeGrunnlagResponse>()
            val historiskVurdering = body.sisteVedtatteVurderinger.single()
            assertThat(historiskVurdering.fom).isEqualTo(søknadsdato)
            assertThat(historiskVurdering.tom).isEqualTo(sluttdato)
            assertThat(historiskVurdering.begrunnelse).isEqualTo(vedtatt.begrunnelse)

            val nyVurdering = body.nyeVurderinger.single()
            assertThat(nyVurdering.fom).isEqualTo(sluttdato)
            assertThat(nyVurdering.tom).isEqualTo(sluttdato)
            assertThat(nyVurdering.sluttdato).isEqualTo(sluttdato)
            assertThat(nyVurdering.manuellVurdering).isTrue()
            assertThat(nyVurdering.begrunnelse).isEqualTo(manuell.begrunnelse)

            val nesteRespons = klient.get(
                "/api/behandling/${nesteRevurdering.referanse.referanse}/grunnlag/vedtakslengde"
            ) {
                bearerAuth(tilgangstoken)
            }
            assertThat(nesteRespons.status).isEqualTo(HttpStatusCode.OK)
            assertThat(nesteRespons.body<VedtakslengdeGrunnlagResponse>().sisteVedtatteVurderinger)
                .containsExactly(historiskVurdering)
        }
    }

    @Test
    fun `returnerer beslutninger bare når toggelen er på`() {
        val søknadsdato = LocalDate.of(2024, 1, 1)
        val vedtattSluttdato = LocalDate.of(2025, 1, 1)
        val sak = opprettInMemorySak(søknadsdato = søknadsdato)
        val førstegangsbehandling = opprettBehandling(sak, TypeBehandling.Førstegangsbehandling)
        val revurdering = opprettBehandling(sak, TypeBehandling.Revurdering, førstegangsbehandling.id)
        val vedtatt = VedtakslengdeVurdering(
            sluttdato = vedtattSluttdato,
            utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
            årsaker = listOf(VedtakslengdeÅrsak.AUTOMATISK),
            vurdertAv = SYSTEMBRUKER,
            vurdertIBehandling = førstegangsbehandling.id,
            opprettet = Instant.parse("2024-01-01T12:00:00Z"),
            begrunnelse = "Automatisk vurdert"
        )
        val forlenget = vedtatt.copy(
            sluttdato = LocalDate.of(2025, 6, 1),
            vurdertAv = Bruker("Saksbehandler"),
            vurdertIBehandling = revurdering.id,
            opprettet = Instant.parse("2024-06-01T12:00:00Z"),
            begrunnelse = "Forlenger"
        )
        InMemoryVedtakslengdeRepository.lagre(førstegangsbehandling.id, listOf(vedtatt))
        InMemoryVedtakslengdeRepository.lagre(revurdering.id, listOf(vedtatt, forlenget))

        val av = hentGrunnlag<AlleAvskruddUnleash>(revurdering)
        val på = hentGrunnlag<VedtakslengdeBeslutningerPåskrudd>(revurdering)

        assertThat(av.beslutninger).isNull()
        assertThat(på.copy(beslutninger = null)).isEqualTo(av)

        val beslutninger = på.beslutninger!!
        assertThat(beslutninger.vedtattSluttdato).isEqualTo(vedtattSluttdato)
        assertThat(beslutninger.vedtatte.map { Triple(it.endring, it.sluttdato, it.forrigeSluttdato) })
            .containsExactly(Triple(Vedtakslengdeendringstype.FØRSTE, vedtattSluttdato, null))
        assertThat(beslutninger.nye.map { Triple(it.endring, it.sluttdato, it.forrigeSluttdato) })
            .containsExactly(Triple(Vedtakslengdeendringstype.FORLENGET, forlenget.sluttdato, vedtattSluttdato))
    }

    @Test
    fun `beslutninger viser vurderinger som beholder sluttdatoen, både som nye og vedtatte`() {
        val sluttdato = LocalDate.of(2025, 1, 1)
        val sak = opprettInMemorySak(søknadsdato = LocalDate.of(2024, 1, 1))
        val førstegangsbehandling = opprettBehandling(sak, TypeBehandling.Førstegangsbehandling)
        val revurdering = opprettBehandling(sak, TypeBehandling.Revurdering, førstegangsbehandling.id)
        val nesteRevurdering = opprettBehandling(sak, TypeBehandling.Revurdering, revurdering.id)
        val vedtatt = VedtakslengdeVurdering(
            sluttdato = sluttdato,
            utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
            årsaker = listOf(VedtakslengdeÅrsak.AUTOMATISK),
            vurdertAv = SYSTEMBRUKER,
            vurdertIBehandling = førstegangsbehandling.id,
            opprettet = Instant.parse("2024-01-01T12:00:00Z"),
            begrunnelse = "Automatisk vurdert"
        )
        val beholdt = vedtatt.copy(
            vurdertAv = Bruker("Saksbehandler"),
            vurdertIBehandling = revurdering.id,
            opprettet = Instant.parse("2024-06-01T12:00:00Z"),
            begrunnelse = "Beholder sluttdatoen"
        )
        InMemoryVedtakslengdeRepository.lagre(førstegangsbehandling.id, listOf(vedtatt))
        InMemoryVedtakslengdeRepository.lagre(revurdering.id, listOf(vedtatt, beholdt))

        val nye = hentGrunnlag<VedtakslengdeBeslutningerPåskrudd>(revurdering).beslutninger!!.nye
        assertThat(nye.map { it.endring to it.begrunnelse })
            .containsExactly(Vedtakslengdeendringstype.BEHOLDT to "Beholder sluttdatoen")

        val vedtatte = hentGrunnlag<VedtakslengdeBeslutningerPåskrudd>(nesteRevurdering).beslutninger!!.vedtatte
        assertThat(vedtatte.map { it.endring })
            .containsExactly(Vedtakslengdeendringstype.FØRSTE, Vedtakslengdeendringstype.BEHOLDT)
    }

    private inline fun <reified T : UnleashGateway> hentGrunnlag(behandling: Behandling): VedtakslengdeGrunnlagResponse {
        lateinit var grunnlag: VedtakslengdeGrunnlagResponse
        testApplication {
            installApplication {
                vedtakslengdeGrunnlagApi(MockDataSource(), inMemoryRepositoryRegistry, createGatewayProvider {
                    register<NomInfoGateway>()
                    register<NorgGateway>()
                    register<T>()
                })
            }
            val response = createClient().get("/api/behandling/${behandling.referanse.referanse}/grunnlag/vedtakslengde") {
                header("Authorization", "Bearer ${getToken().token()}")
            }
            assertThat(response.status).isEqualTo(HttpStatusCode.OK)
            grunnlag = response.body()
        }
        return grunnlag
    }

    @Test
    fun `henter vedtakslengde grunnlag med vedtatte vurderinger og nye vurderinger`() {
        val søknadsDato = LocalDate.of(2024, 1, 1)
        val sak = opprettInMemorySak(søknadsdato = søknadsDato)
        val førstegangsbehandling = opprettBehandling(sak, TypeBehandling.Førstegangsbehandling)

        val sluttdatoFørstegangsbehandling = LocalDate.of(2025, 1, 1)
        val sluttdatoFørstegangsbehandlingManuell = LocalDate.of(2025, 5, 1)

        InMemoryVedtakslengdeRepository.lagre(
            behandlingId = førstegangsbehandling.id,
            vurderinger = listOf(
                VedtakslengdeVurdering(
                    sluttdato = sluttdatoFørstegangsbehandling,
                    utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
                    årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
                    vurdertAv = SYSTEMBRUKER,
                    vurdertIBehandling = førstegangsbehandling.id,
                    opprettet = Instant.parse("2024-01-01T12:00:00Z"),
                    begrunnelse = "Automatisk vurdert",
                ),
                VedtakslengdeVurdering(
                    sluttdato = sluttdatoFørstegangsbehandlingManuell,
                    utvidetMed = ÅrMedHverdager.FØRSTE_ÅR,
                    årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
                    vurdertAv = Bruker("Saksbehandler"),
                    vurdertIBehandling = førstegangsbehandling.id,
                    opprettet = Instant.parse("2024-01-01T12:30:00Z"),
                    begrunnelse = "Den automatiske vurderingen var ikke god nok",
                )
            )
        )

        // Opprett revurdering
        val revurdering = InMemoryBehandlingRepository.opprettBehandling(
            sakId = sak.id,
            typeBehandling = TypeBehandling.Revurdering,
            forrigeBehandlingId = førstegangsbehandling.id,
            vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.MOTTATT_SØKNAD)),
                årsak = ÅrsakTilOpprettelse.SØKNAD,
            ),
        )

        val sluttdatoRevurdering = LocalDate.of(2026, 1, 1)
        val sluttdatoRevurderingManuell = LocalDate.of(2026, 5, 1)

        InMemoryVedtakslengdeRepository.lagre(
            behandlingId = revurdering.id,
            vurderinger = listOf(
                VedtakslengdeVurdering(
                    sluttdato = sluttdatoRevurdering,
                    utvidetMed = ÅrMedHverdager.ANDRE_ÅR,
                    årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
                    vurdertAv = SYSTEMBRUKER,
                    vurdertIBehandling = revurdering.id,
                    opprettet = Instant.parse("2025-01-01T12:00:00Z"),
                    begrunnelse = "Automatisk vurdert",
                ),
                VedtakslengdeVurdering(
                    sluttdato = sluttdatoRevurderingManuell,
                    årsaker = listOf(VedtakslengdeÅrsak.MAKS_ETT_ÅR),
                    utvidetMed = ÅrMedHverdager.ANDRE_ÅR,
                    vurdertAv = Bruker("Saksbehandler"),
                    vurdertIBehandling = revurdering.id,
                    opprettet = Instant.parse("2025-01-01T12:30:00Z"),
                    begrunnelse = "Vurdert manuelt",
                )
            )
        )

        testApplication {
            installApplication {
                vedtakslengdeGrunnlagApi(MockDataSource(), inMemoryRepositoryRegistry, createGatewayProvider {
                    register<NomInfoGateway>()
                    register<NorgGateway>()
                    register<AlleAvskruddUnleash>()
                })
            }

            val response = createClient().get("/api/behandling/${revurdering.referanse.referanse}/grunnlag/vedtakslengde") {
                header("Authorization", "Bearer ${getToken().token()}")
            }

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)

            val body = response.body<VedtakslengdeGrunnlagResponse>()

            // Vedtatte vurderinger blir redusert ned til kun en "gjeldende" vurdering (den manuelle overstyrer automatisk)
            assertThat(body.sisteVedtatteVurderinger).hasSize(1)
            assertThat(body.sisteVedtatteVurderinger[0].fom).isEqualTo(søknadsDato)
            assertThat(body.sisteVedtatteVurderinger[0].tom).isEqualTo(sluttdatoFørstegangsbehandlingManuell)

            // Nye vurderinger fra revurderingen
            assertThat(body.nyeVurderinger).hasSize(2)
            assertThat(body.nyeVurderinger[0].sluttdato).isEqualTo(sluttdatoRevurdering)
            assertThat(body.nyeVurderinger[0].fom).isEqualTo(sluttdatoFørstegangsbehandlingManuell.plusDays(1))
            assertThat(body.nyeVurderinger[1].sluttdato).isEqualTo(sluttdatoRevurderingManuell)
            assertThat(body.nyeVurderinger[1].fom).isEqualTo(sluttdatoFørstegangsbehandlingManuell.plusDays(1))
        }
    }
}

object VedtakslengdeBeslutningerPåskrudd :
    FakeUnleashBaseWithDefaultDisabled(listOf(BehandlingsflytFeature.VedtakslengdeBeslutninger))
