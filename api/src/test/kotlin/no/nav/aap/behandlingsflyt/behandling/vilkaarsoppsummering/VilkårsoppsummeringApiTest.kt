package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import com.fasterxml.jackson.databind.JsonNode
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import no.nav.aap.behandlingsflyt.BaseApiTest
import no.nav.aap.behandlingsflyt.behandling.fattevedtak.fatteVedtakGrunnlagApi
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdomsvurderingbrev.SykdomsvurderingForBrev
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.integrasjon.createGatewayProvider
import no.nav.aap.behandlingsflyt.integrasjon.ident.PdlPersoninfoBulkGateway
import no.nav.aap.behandlingsflyt.integrasjon.organisasjon.NomInfoGateway
import no.nav.aap.behandlingsflyt.integrasjon.organisasjon.NorgGateway
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.FakeUnleashBaseWithDefaultDisabled
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.FakeServers
import no.nav.aap.behandlingsflyt.test.MockDataSource
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryAvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySykdomsvurderingForBrevRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryRegistry
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.json.DefaultJsonMapper
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.tilgang.Operasjon
import no.nav.aap.tilgang.TilgangResponse
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.util.UUID

@Fakes
class VilkårsoppsummeringApiAutentiseringTest : BaseApiTest() {
    @Test
    fun `krever autentisering`() {
        testApplication {
            installApplication {
                vilkaarsoppsummeringApi(MockDataSource(), inMemoryRepositoryRegistry, gatewayProvider())
            }
            val svar = client.get("/api/behandling/${UUID.randomUUID()}/vilkaarsoppsummering")
            assertThat(svar.status).isEqualTo(HttpStatusCode.Unauthorized)
        }
    }

    @Test
    fun `endepunkt og alle responsfelter finnes i OpenAPI`() {
        testApplication {
            installApplication {
                vilkaarsoppsummeringApi(MockDataSource(), inMemoryRepositoryRegistry, gatewayProvider())
            }
            val svar = client.get("/openapi.json")
            assertThat(svar.status).isEqualTo(HttpStatusCode.OK)
            val json = svar.bodyAsText()
            assertThat(json).contains(
                "/api/behandling/{referanse}/vilkaarsoppsummering",
                "VilkårsoppsummeringResponse",
                "avklaringsbehovKode",
                "tidligereVurderinger",
                "enhetsnavn",
                "OPPFYLT_VED_ARSAKSSAMMENHENG"
            )
            val skjema = DefaultJsonMapper.fromJson<JsonNode>(json).at("/components/schemas")
            val prefiks = "no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering."
            val nyeVarianter = listOf(
                "FormkravInnhold", "KlagevurderingKontorInnhold", "KlagevurderingNayInnhold",
                "Aktivitetsplikt11_7Innhold", "Aktivitetsplikt11_9Innhold"
            )
            val innhold = skjema.at("/${prefiks}PeriodevurderingDto/properties/innhold/\$ref").asText()
            assertThat(innhold).endsWith("/${prefiks}VurderingInnhold")
            val mapping = skjema.at("/${prefiks}VurderingInnhold/discriminator/mapping")
            nyeVarianter.forEach { variant ->
                assertThat(mapping[variant]?.asText()).describedAs(variant)
                    .isEqualTo("#/components/schemas/$prefiks$variant")
                assertThat(skjema.at("/$prefiks$variant/properties/type/enum").map { it.asText() })
                    .describedAs(variant).containsExactly(variant)
            }
        }
    }
}

@Fakes
@Tag("db")
class VilkårsoppsummeringApiTest : BaseApiTest() {
    @Test
    fun `fatte vedtak viser samme avklaringsbehov som vilkårsoppsummeringen`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        val saksbehandler = Bruker("Z123456")
        val behovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        listOf(
            Definisjon.FORESLÅ_VEDTAK,
            Definisjon.FORESLÅ_VEDTAK_VEDTAKSLENGDE,
            Definisjon.KVALITETSSIKRING,
            Definisjon.AVKLAR_BISTANDSBEHOV,
            Definisjon.SKRIV_SYKDOMSVURDERING_BREV
        ).forEach { definisjon ->
            behovene.opprett(definisjon, definisjon.løsesISteg, null, null, null, gradBehov = null)
            behovene.løsAvklaringsbehov(definisjon, "", saksbehandler)
        }
        InMemorySykdomsvurderingForBrevRepository.lagre(
            behandling.id,
            SykdomsvurderingForBrev(
                behandling.id, "Individuell begrunnelse", saksbehandler, LocalDateTime.of(2026, 11, 18, 12, 0)
            )
        )

        TestDataSource().use { dataSource ->
            testApplication {
                installApplication {
                    val gatewayProvider = gatewayProvider()
                    vilkaarsoppsummeringApi(dataSource, inMemoryRepositoryRegistry, gatewayProvider)
                    fatteVedtakGrunnlagApi(dataSource, inMemoryRepositoryRegistry, gatewayProvider)
                }
                val klient = createClient()
                val token = getToken().token()
                val sti = "/api/behandling/${behandling.referanse.referanse}"
                val oppsummering = klient.get("$sti/vilkaarsoppsummering") {
                    header("Authorization", "Bearer $token")
                }
                val fatteVedtak = klient.get("$sti/grunnlag/fatte-vedtak") {
                    header("Authorization", "Bearer $token")
                }

                assertThat(oppsummering.status).isEqualTo(HttpStatusCode.OK)
                assertThat(fatteVedtak.status).isEqualTo(HttpStatusCode.OK)
                val oppsummeringJson = DefaultJsonMapper.fromJson<JsonNode>(oppsummering.bodyAsText())
                val fatteVedtakJson = DefaultJsonMapper.fromJson<JsonNode>(fatteVedtak.bodyAsText())
                val koder = oppsummeringJson["avklaringsbehov"].map { it["avklaringsbehovKode"].asText() }
                assertThat(koder).containsExactly(Definisjon.SKRIV_SYKDOMSVURDERING_BREV.kode.name)
                assertThat(fatteVedtakJson["vurderteAvklaringsbehov"].map { it.asText() })
                    .containsExactlyElementsOf(koder)
                assertThat(fatteVedtakJson["vurderinger"].map { it["definisjon"].asText() })
                    .containsExactly(Definisjon.AVKLAR_BISTANDSBEHOV.kode.name)
                assertThat(fatteVedtakJson.at("/historikk/0/aksjon").asText()).isEqualTo("SENDT_TIL_BESLUTTER")
            }
        }
    }

    @Test
    fun `tom oppsummering returnerer 200 og tom liste med avklaringsbehov med lesetilgang uten saksbehandlingsrett`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        medLesetilgang(behandling.referanse.referanse, true) {
            TestDataSource().use { dataSource ->
                testApplication {
                    installApplication {
                        vilkaarsoppsummeringApi(dataSource, inMemoryRepositoryRegistry, gatewayProvider())
                    }
                    val svar = createClient().get("/api/behandling/${behandling.referanse.referanse}/vilkaarsoppsummering") {
                        header("Authorization", "Bearer ${getToken().token()}")
                    }
                    assertThat(svar.status).isEqualTo(HttpStatusCode.OK)
                    assertThat(DefaultJsonMapper.fromJson<Map<String, Any?>>(svar.bodyAsText()))
                        .isEqualTo(mapOf("avklaringsbehov" to emptyList<Any>()))
                }
            }
            val forespørsel = FakeServers.tilgang.behandlingsforespørsler
                .getValue(behandling.referanse.referanse.toString())
            assertThat(forespørsel.behandlingsreferanse.toString())
                .isEqualTo(behandling.referanse.referanse.toString())
            assertThat(forespørsel.operasjon).isEqualTo(Operasjon.SE)
        }
    }

    @Test
    fun `returnerer tom liste med avklaringsbehov når feature toggle er skrudd av`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        val definisjon = Definisjon.SKRIV_SYKDOMSVURDERING_BREV
        val behovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        behovene.opprett(definisjon, definisjon.løsesISteg, null, null, null, gradBehov = null)
        behovene.løsAvklaringsbehov(definisjon, "", Bruker("Z123456"))
        InMemorySykdomsvurderingForBrevRepository.lagre(
            behandling.id,
            SykdomsvurderingForBrev(
                behandling.id, "Individuell begrunnelse", Bruker("Z123456"), LocalDateTime.of(2026, 11, 18, 12, 0)
            )
        )
        TestDataSource().use { dataSource ->
            testApplication {
                installApplication {
                    vilkaarsoppsummeringApi(dataSource, inMemoryRepositoryRegistry, gatewayProvider(påskrudd = false))
                }
                val svar = createClient().get("/api/behandling/${behandling.referanse.referanse}/vilkaarsoppsummering") {
                    header("Authorization", "Bearer ${getToken().token()}")
                }
                assertThat(svar.status).isEqualTo(HttpStatusCode.OK)
                assertThat(DefaultJsonMapper.fromJson<Map<String, Any?>>(svar.bodyAsText()))
                    .isEqualTo(mapOf("avklaringsbehov" to emptyList<Any>()))
            }
        }
    }

    @Test
    fun `avviser lesing uten tilgang til behandlingen`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        medLesetilgang(behandling.referanse.referanse, false) {
            TestDataSource().use { dataSource ->
                testApplication {
                    installApplication {
                        vilkaarsoppsummeringApi(dataSource, inMemoryRepositoryRegistry, gatewayProvider())
                    }
                    val svar = createClient().get("/api/behandling/${behandling.referanse.referanse}/vilkaarsoppsummering") {
                        header("Authorization", "Bearer ${getToken().token()}")
                    }
                    assertThat(svar.status).isEqualTo(HttpStatusCode.Forbidden)
                }
            }
        }
    }

    @Test
    fun `returnerer individuell begrunnelse med ISO dato og null periode og status`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        val saksbehandler = Bruker("Z123456")
        val definisjon = Definisjon.SKRIV_SYKDOMSVURDERING_BREV
        val behovene = InMemoryAvklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
        behovene.opprett(definisjon, definisjon.løsesISteg, null, null, null, gradBehov = null)
        behovene.løsAvklaringsbehov(definisjon, "", saksbehandler)
        InMemorySykdomsvurderingForBrevRepository.lagre(
            behandling.id,
            SykdomsvurderingForBrev(
                behandling.id, "Individuell begrunnelse", saksbehandler, LocalDateTime.of(2026, 11, 18, 12, 0)
            )
        )
        TestDataSource().use { dataSource ->
            testApplication {
                installApplication {
                    vilkaarsoppsummeringApi(dataSource, inMemoryRepositoryRegistry, gatewayProvider())
                }
                val svar = createClient().get("/api/behandling/${behandling.referanse.referanse}/vilkaarsoppsummering") {
                    header("Authorization", "Bearer ${getToken().token()}")
                }
                assertThat(svar.status).isEqualTo(HttpStatusCode.OK)
                val json = DefaultJsonMapper.fromJson<JsonNode>(svar.bodyAsText())
                assertThat(json.at("/avklaringsbehov/0/avklaringsbehovKode").asText()).isEqualTo("5053")
                val periode = json.at("/avklaringsbehov/0/vurderinger/0")
                assertThat(periode.at("/vurdertAv/dato").asText()).isEqualTo("2026-11-18")
                assertThat(periode["fom"].isNull).isTrue()
                assertThat(periode["tom"].isNull).isTrue()
                assertThat(periode["status"].isNull).isTrue()
                assertThat(periode["vurdertIDenneBehandlingen"].asBoolean()).isTrue()
                assertThat(periode["tidligereVurderinger"].size()).isZero()
            }
        }
    }
}

internal object PåskruddVilkårsoppsummering : FakeUnleashBaseWithDefaultDisabled(
    listOf(BehandlingsflytFeature.VilkaarsoppsummeringForeslaaVedtak)
)

private fun gatewayProvider(påskrudd: Boolean = true) = createGatewayProvider {
    if (påskrudd) register<PåskruddVilkårsoppsummering>() else register<AlleAvskruddUnleash>()
    register<NomInfoGateway>()
    register<NorgGateway>()
    register<PdlPersoninfoBulkGateway>()
}

private fun medLesetilgang(referanse: UUID, tilgang: Boolean, test: () -> Unit) {
    FakeServers.tilgang.behandlingstilganger[referanse.toString()] =
        TilgangResponse(tilgang, tilgangIKontekst = mapOf(Operasjon.SAKSBEHANDLE to false))
    try {
        test()
    } finally {
        FakeServers.tilgang.behandlingstilganger.remove(referanse.toString())
        FakeServers.tilgang.behandlingsforespørsler.remove(referanse.toString())
    }
}
