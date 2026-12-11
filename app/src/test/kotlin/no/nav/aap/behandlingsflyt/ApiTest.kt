package no.nav.aap.behandlingsflyt

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.Instant
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import no.nav.aap.behandlingsflyt.behandling.lovvalgmedlemskap.grunnlag.PeriodisertLovvalgMedlemskapGrunnlagResponse
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.BeregningsgrunnlagRepositoryImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.Grunnlag11_19
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.GrunnlagInntekt
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.KildesystemKode
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.KildesystemMedl
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.MedlemskapUnntakGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.MedlemskapUnntakRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.Unntak
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Fødselsdato
import no.nav.aap.behandlingsflyt.flyt.ArenaStatusDTO
import no.nav.aap.behandlingsflyt.flyt.BehandlingEgenskaperDTO
import no.nav.aap.behandlingsflyt.flyt.VilkårDTO
import no.nav.aap.behandlingsflyt.help.opprettSak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.Innsending
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.SøknadMedlemskapDto
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.SøknadV0
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.repository.behandling.BehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.postgresRepositoryRegistry
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate.FinnEllerOpprettSakDTO
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate.SaksinfoDTO
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate.UtvidetSaksinfoDTO
import no.nav.aap.behandlingsflyt.test.AzureTokenGen
import no.nav.aap.behandlingsflyt.test.FakePersoner
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.LokalUnleash
import no.nav.aap.behandlingsflyt.test.fakes.TestToken
import no.nav.aap.behandlingsflyt.test.modell.TestPerson
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
import no.nav.aap.komponenter.config.requiredConfigForKey
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.httpklient.httpclient.ClientConfig
import no.nav.aap.komponenter.httpklient.httpclient.Header
import no.nav.aap.komponenter.httpklient.httpclient.RestClient
import no.nav.aap.komponenter.httpklient.httpclient.error.DefaultResponseHandler
import no.nav.aap.komponenter.httpklient.httpclient.get
import no.nav.aap.komponenter.httpklient.httpclient.post
import no.nav.aap.komponenter.httpklient.httpclient.request.GetRequest
import no.nav.aap.komponenter.httpklient.httpclient.request.PostRequest
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.NoTokenTokenProvider
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.OidcToken
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.azurecc.AzureM2MTokenProvider
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.azurecc.AzureOBOTokenProvider
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.komponenter.verdityper.GUnit
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions
import org.assertj.core.api.Assertions.assertThat
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.slf4j.LoggerFactory
import java.io.InputStream
import java.net.URI
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Year
import java.util.*
import kotlin.time.Duration.Companion.milliseconds

@Fakes
@Tag("db")
// FIXME testene i klassen bruker samme database og er timing-sensitive. Derfor SAME_THREAD.
@Execution(ExecutionMode.SAME_THREAD)
class ApiTest {

    private val log = LoggerFactory.getLogger(javaClass)

    companion object {
        private val postgres = postgreSQLContainer()
        private lateinit var port: Number

        private val dbConfig = DbConfig(
            url = postgres.jdbcUrl,
            username = postgres.username,
            password = postgres.password
        )

        private val client: RestClient<InputStream> = RestClient(
            config = ClientConfig(scope = "behandlingsflyt"),
            tokenProvider = AzureOBOTokenProvider,
            responseHandler = DefaultResponseHandler()
        )

        private val ccClient: RestClient<InputStream> = RestClient(
            config = ClientConfig(scope = "behandlingsflyt"),
            tokenProvider = AzureM2MTokenProvider,
            responseHandler = DefaultResponseHandler()
        )

        private val noTokenClient: RestClient<InputStream> = RestClient(
            config = ClientConfig(scope = "behandlingsflyt"),
            tokenProvider = NoTokenTokenProvider(),
            responseHandler = DefaultResponseHandler()
        )

        private fun getToken(isApp: Boolean = false): OidcToken {
            val client = RestClient(
                config = ClientConfig(scope = "behandlingsflyt"),
                tokenProvider = NoTokenTokenProvider(),
                responseHandler = DefaultResponseHandler()
            )

            val response = if (isApp) {
                client.post<Unit, TestToken>(
                    URI.create(requiredConfigForKey("NAIS_TOKEN_ENDPOINT")),
                    PostRequest(Unit)
                )
            } else {
                client.post<Map<String, String>, TestToken>(
                    URI.create(requiredConfigForKey("NAIS_TOKEN_EXCHANGE_ENDPOINT")),
                    PostRequest(
                        body = mapOf(
                            "user_token" to AzureTokenGen("aud").generate(false, "behandlingsflyt", "Z123456"),
                            "target" to "behandlingsflyt"
                        )
                    )
                )
            }

            return OidcToken(response!!.access_token)
        }

        // Starter server
        private val server = embeddedServer(Netty, port = 0) {
            server(
                dbConfig = dbConfig,
                repositoryRegistry = postgresRepositoryRegistry,
                gatewayProvider = testGatewayProvider(LokalUnleash::class),
                prometheus = PrometheusMeterRegistry(PrometheusConfig.DEFAULT),
            )
        }

        @JvmStatic
        @BeforeAll
        fun beforeall() {
            server.start()
            port =
                runBlocking { server.engine.resolvedConnectors().first { it.type == ConnectorType.HTTP }.port }
        }

        private val dataSource = initDatasource(dbConfig)

        @JvmStatic
        @AfterAll
        fun afterAll() {
            server.stop()
            dataSource.close()
            postgres.close()
        }
    }

    @Test
    fun `kalle medlemsskaps-api`() {
        val opprettetBehandling = dataSource.transaction { connection ->
            val sak = opprettSak(connection, LocalDate.now())

            val behandlingRepo = BehandlingRepositoryImpl(connection)
            val behandling = behandlingRepo.opprettBehandling(
                sakId = sak.id,
                vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                    vurderingsbehov = listOf(VurderingsbehovMedPeriode(type = Vurderingsbehov.MOTTATT_SØKNAD)),
                    årsak = ÅrsakTilOpprettelse.SØKNAD,
                ),
                typeBehandling = TypeBehandling.Førstegangsbehandling,
                forrigeBehandlingId = null
            )
            val medlRepo = postgresRepositoryRegistry.provider(connection).provide<MedlemskapUnntakRepository>()
            medlRepo.lagreUnntakMedlemskap(
                behandlingId = behandling.id,
                MedlemskapUnntakGrunnlag(
                    listOf(
                        Segment(
                            periode = Periode(LocalDate.of(2017, 2, 13), LocalDate.of(2018, 2, 13)),
                            Unntak(
                                grunnlag = "grunnlag",
                                helsedel = true,
                                lovvalg = "lovvalg",
                                medlem = true,
                                status = "GYLD",
                                statusaarsak = null,
                                lovvalgsland = "NORGE",
                                kilde = KildesystemMedl(KildesystemKode.MEDL, "MEDL")
                            )
                        )
                    )
                )
            )
            return@transaction behandling
        }

        val medlemskapGrunnlag: PeriodisertLovvalgMedlemskapGrunnlagResponse? = client.get(
            URI.create("http://localhost:$port/")
                .resolve("api/behandling/${opprettetBehandling.referanse}/grunnlag/lovvalgmedlemskap"),
            GetRequest(currentToken = getToken())
        )

        assertThat(medlemskapGrunnlag).isNotNull
        assertThat(medlemskapGrunnlag?.kanVurderes).isNotEmpty
    }

    @Test
    fun `krav-endepunktene viser avslag og krav som må avslås etter 11-27`() {
        val (behandling, første, siste) = dataSource.transaction { connection ->
            val sak = opprettSak(connection, LocalDate.now())
            val behandling = BehandlingRepositoryImpl(connection).opprettBehandling(
                sakId = sak.id,
                vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                    vurderingsbehov = listOf(VurderingsbehovMedPeriode(type = Vurderingsbehov.MOTTATT_SØKNAD)),
                    årsak = ÅrsakTilOpprettelse.SØKNAD,
                ),
                typeBehandling = TypeBehandling.Førstegangsbehandling,
                forrigeBehandlingId = null
            )
            fun krav(dato: LocalDate) = RelevantSøknadKrav(
                referanse = Kravreferanse.ny(),
                journalpostId = JournalpostId("JP-$dato"),
                vurdertAv = Bruker("Z123456"),
                begrunnelse = "Krav",
                vurdertIBehandling = behandling.id,
                opprettet = Instant.now(),
                søknadsdato = Søknadsdato(dato, SøknadsdatoÅrsak.SøknadMottatt, "Mottatt"),
                overstyrMuligRettFra = null,
                muligRettFra = dato,
            )

            val første = krav(LocalDate.of(2026, 1, 1))
            val siste = krav(LocalDate.of(2026, 2, 1))
            postgresRepositoryRegistry.provider(connection).provide<KravRepository>()
                .lagre(behandling.id, setOf(første, siste))
            Triple(behandling, første, siste)
        }

        fun hentKrav(): JsonNode = client.get<JsonNode>(
            URI.create("http://localhost:$port/")
                .resolve("api/behandling/${behandling.referanse}/grunnlag/krav"),
            GetRequest(currentToken = getToken())
        )!!

        fun hentAvslag11_27(): JsonNode = client.get<JsonNode>(
            URI.create("http://localhost:$port/")
                .resolve("api/behandling/${behandling.referanse}/grunnlag/avslag-11-27"),
            GetRequest(currentToken = getToken())
        )!!

        fun JsonNode.harAvslagPerKrav() = this["gjeldendeVurderinger"].associate {
            it["referanse"].asText() to it["harAvslag11_27"].asBoolean()
        }

        fun JsonNode.kravSomMåAvslås() = this["kravSomMåAvslås"].map { it.asText() }

        // To krav uten avslag: A1 er brutt, og det første kravet må avslås.
        val kravFørAvslag = hentKrav()
        assertThat(kravFørAvslag["harFlereIkkeAvslåtteKrav"].asBoolean()).isTrue()
        assertThat(kravFørAvslag.harAvslagPerKrav().values).containsOnly(false)
        assertThat(hentAvslag11_27().kravSomMåAvslås()).containsExactly(første.referanse.verdi.toString())

        dataSource.transaction { connection ->
            postgresRepositoryRegistry.provider(connection).provide<Avslag11_27Repository>().lagre(
                behandling.id,
                setOf(
                    Avslag11_27Vurdering(
                        referanse = første.referanse,
                        vurdertIBehandling = behandling.id,
                        opprettet = Instant.now(),
                        vurdertAv = Bruker("Z123456"),
                        begrunnelse = "Avslag",
                        harAnnenFullYtelse = false,
                        skalAvslås1127 = true,
                    )
                )
            )
        }

        val kravEtterAvslag = hentKrav()
        assertThat(kravEtterAvslag["harFlereIkkeAvslåtteKrav"].asBoolean()).isFalse()
        assertThat(kravEtterAvslag.harAvslagPerKrav())
            .containsEntry(første.referanse.verdi.toString(), true)
            .containsEntry(siste.referanse.verdi.toString(), false)
        assertThat(hentAvslag11_27().kravSomMåAvslås()).isEmpty()
    }

    @Suppress("DEPRECATION")
    @Test
    fun `hente arena-status fra sak-endepunkt`() {
        val sak = dataSource.transaction { connection ->
            opprettSak(connection, LocalDate.now())
        }

        val arenaStatus: ArenaStatusDTO? = client.get(
            URI.create("http://localhost:$port/")
                .resolve("api/sak/${sak.saksnummer}/arena-status"),
            GetRequest(currentToken = getToken())
        )

        assertThat(arenaStatus).isNotNull
        assertThat(arenaStatus?.harArenaHistorikk).isFalse()
    }

    @Test
    fun `hente egenskaper fra behandling-endepunkt`() {
        val referanse = dataSource.transaction { connection ->
            val sak = opprettSak(connection, LocalDate.now())
            BehandlingRepositoryImpl(connection).opprettBehandling(
                sakId = sak.id,
                vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                    vurderingsbehov = listOf(VurderingsbehovMedPeriode(type = Vurderingsbehov.MOTTATT_SØKNAD)),
                    årsak = ÅrsakTilOpprettelse.SØKNAD,
                ),
                typeBehandling = TypeBehandling.Førstegangsbehandling,
                forrigeBehandlingId = null
            ).referanse
        }

        val egenskaper: BehandlingEgenskaperDTO? = client.get(
            URI.create("http://localhost:$port/")
                .resolve("api/behandling/${referanse.referanse}/egenskaper"),
            GetRequest(currentToken = getToken())
        )

        assertThat(egenskaper).isNotNull
        assertThat(egenskaper?.erMigrertFraArena).isFalse()
        assertThat(egenskaper?.harArenaHistorikk).isFalse()
    }

    @Test
    fun `kalle beregningsgrunnlag-api`() {
        val referanse = dataSource.transaction { connection ->
            val sak = opprettSak(connection, LocalDate.now())
            val behandlingRepo = BehandlingRepositoryImpl(connection)
            val behandling = behandlingRepo.opprettBehandling(
                sakId = sak.id,
                vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
                    vurderingsbehov = listOf(VurderingsbehovMedPeriode(type = Vurderingsbehov.MOTTATT_SØKNAD)),
                    årsak = ÅrsakTilOpprettelse.SØKNAD,
                ),
                typeBehandling = TypeBehandling.Førstegangsbehandling,
                forrigeBehandlingId = null
            )
            val beregningsgrunnlagRepository = BeregningsgrunnlagRepositoryImpl(connection)
            beregningsgrunnlagRepository.lagre(
                behandlingId = behandling.id,
                Grunnlag11_19(
                    grunnlaget = GUnit(3),
                    erGjennomsnitt = false,
                    gjennomsnittligInntektIG = GUnit(3),
                    inntekter = listOf(
                        GrunnlagInntekt(
                            år = Year.of(2023),
                            inntektIKroner = Beløp(200000),
                            grunnbeløp = Beløp(100000),
                            inntektIG = GUnit(3),
                            inntekt6GBegrenset = GUnit(3),
                            er6GBegrenset = false
                        ),
                        GrunnlagInntekt(
                            år = Year.of(2022),
                            inntektIKroner = Beløp(200000),
                            grunnbeløp = Beløp(100000),
                            inntektIG = GUnit(3),
                            inntekt6GBegrenset = GUnit(3),
                            er6GBegrenset = false
                        ),
                        GrunnlagInntekt(
                            år = Year.of(2021),
                            inntektIKroner = Beløp(200000),
                            grunnbeløp = Beløp(100000),
                            inntektIG = GUnit(3),
                            inntekt6GBegrenset = GUnit(3),
                            er6GBegrenset = false
                        )
                    )
                )
            )
            behandling.referanse
        }

        val dagensDato = LocalDate.now()

        val asJSON: JsonNode? = client.get(
            URI.create("http://localhost:$port/api/beregning/grunnlag/").resolve(referanse.toString()),
            GetRequest(currentToken = getToken()),
        ) { x, _ -> ObjectMapper().readTree(x) }

        @Language("JSON") val expectedJSON =
            """{
  "beregningstypeDTO": "STANDARD",
  "grunnlag11_19": {
    "nedsattArbeidsevneÅr": "2024",
    "inntekter": [
      {
        "år": "2021",
        "inntektIKroner": 200000.0,
        "inntektIG": 3.0,
        "justertTilMaks6G": 3.0
      },
      {
        "år": "2022",
        "inntektIKroner": 200000.0,
        "inntektIG": 3.0,
        "justertTilMaks6G": 3.0
      },
      {
        "år": "2023",
        "inntektIKroner": 200000.0,
        "inntektIG": 3.0,
        "justertTilMaks6G": 3.0
      }
    ],
    "gjennomsnittligInntektSiste3år": 3.0,
    "inntektSisteÅr": {
      "år": "2023",
      "inntektIKroner": 200000.0,
      "inntektIG": 3.0,
      "justertTilMaks6G": 3.0
    },
    "grunnlag": 3.0
  },
  "grunnlagYrkesskade": null,
  "grunnlagUføre": null,
  "grunnlagYrkesskadeUføre": null,
  "gjeldendeGrunnbeløp": {
    "grunnbeløp":136549.0,
    "dato": "$dagensDato"
  }
}"""
        Assertions.assertThat(asJSON).isEqualTo(ObjectMapper().readTree(expectedJSON))
    }

    @Test
    fun test() {
        FakePersoner.leggTil(
            TestPerson(
                identer = setOf(Ident("12345678910")),
                fødselsdato = Fødselsdato(LocalDate.now().minusYears(20)),
                yrkesskade = emptyList()
            )
        )

        val responseSak: SaksinfoDTO? = ccClient.post(
            URI.create("http://localhost:$port/").resolve("api/sak/finnEllerOpprett"),
            PostRequest(
                body = FinnEllerOpprettSakDTO("12345678910", LocalDate.now()),
                currentToken = getToken(isApp = true)
            )
        )

        requireNotNull(responseSak)

        noTokenClient.post<_, Unit>(
            URI.create("http://localhost:$port/").resolve("api/hendelse/send"),
            PostRequest(
                body = Innsending(
                    saksnummer = Saksnummer(responseSak.saksnummer),
                    referanse = InnsendingReferanse(JournalpostId("123456789")),
                    type = InnsendingType.SØKNAD,// Søknad(SøknadStudentDto("NEI"), "NEI", null),
                    mottattTidspunkt = LocalDateTime.now(),
                    melding = SøknadV0(
                        student = null,
                        yrkesskade = "NEI",
                        oppgitteBarn = null,
                        medlemskap = SøknadMedlemskapDto("JA", "NEI", "NEI", "NEI", null)
                    )
                ),
                additionalHeaders = listOf(
                    azpAuth(Azp.Postmottak)
                ),
            )
        )


        val utvidetSak = kallInntilKlar { hentUtivdedSaksInfo(responseSak) }

        requireNotNull(utvidetSak)

        data class EndringDTO(
            val status: Status,
            val tidsstempel: LocalDateTime = LocalDateTime.now(),
            val begrunnelse: String,
            val endretAv: String
        )

        data class AvklaringsbehovDTO(
            val definisjon: Any,
            val status: Status,
            val endringer: List<EndringDTO>
        )

        data class DetaljertBehandlingDTO(
            val referanse: UUID,
            val type: String,
            val status: no.nav.aap.behandlingsflyt.kontrakt.behandling.Status,
            val opprettet: LocalDateTime,
            val avklaringsbehov: List<AvklaringsbehovDTO>,
            val vilkår: List<VilkårDTO>,
            val aktivtSteg: StegType,
            val versjon: Long,
            val vedtaksdato: LocalDate?,
            val virkningstidspunkt: LocalDate?
        )

        val behandling = kallInntilKlar {
            client.get<DetaljertBehandlingDTO>(
                URI.create("http://localhost:$port/")
                    .resolve("api/behandling/")
                    .resolve(utvidetSak.behandlinger.first().referanse.toString()),
                GetRequest(currentToken = getToken())
            )
        }

        log.info("Behandling $behandling")
        assertThat(behandling?.type).isEqualTo("Førstegangsbehandling")
        assertThat(behandling?.status).isEqualTo(no.nav.aap.behandlingsflyt.kontrakt.behandling.Status.UTREDES)
        assertThat(behandling?.virkningstidspunkt).isNull()
        assertThat(behandling?.vedtaksdato).isNull()
        assertThat(behandling?.aktivtSteg).isEqualTo(StegType.AVKLAR_SYKDOM)

    }

    private fun <E> kallInntilKlar(maxTries: Int = 10, delayMs: Long = 100L, block: () -> E): E? {
        return runBlocking {
            suspend {
                var utvidedSak: E? = null
                var tries = 0
                while (tries < maxTries) {
                    try {
                        utvidedSak = block()
                    } catch (e: Exception) {
                        log.info("Exception: $e")
                    } finally {
                        delay(delayMs.milliseconds)
                        tries++
                    }
                }
                utvidedSak
            }.invoke()
        }
    }

    private fun hentUtivdedSaksInfo(
        responseSak: SaksinfoDTO,
    ): UtvidetSaksinfoDTO? {
        val utvidetSak3: UtvidetSaksinfoDTO? = client.get(
            URI.create("http://localhost:$port/").resolve("api/sak/").resolve(responseSak.saksnummer),
            GetRequest(currentToken = getToken())
        )
        if (utvidetSak3?.behandlinger?.isNotEmpty() == true) {
            return utvidetSak3
        }
        return null
    }

    private fun azpAuth(azp: Azp) = Header(
        "Authorization",
        "Bearer ${
            AzureTokenGen("behandlingsflyt").generate(
                true,
                azp.uuid.toString()
            )
        }"
    )
}
