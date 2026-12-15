package no.nav.aap.behandlingsflyt.behandling.forutgåendemedlemskap.grunnlag

import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import no.nav.aap.behandlingsflyt.BaseApiTest
import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Fødselsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningMedHistorikk
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Statsborgerskap
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.Fakes
import no.nav.aap.behandlingsflyt.test.MockDataSource
import no.nav.aap.behandlingsflyt.test.AzureTokenGen
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeDelvurderingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryPersonopplysningForutgåendeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryRegistry
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.testGatewayProvider
import no.nav.aap.komponenter.dbtest.TestDataSource
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

@Fakes
class ForutgåendeMedlemskapGrunnlagApiAutentiseringTest : BaseApiTest() {
    @Test
    fun `grunnlagsendepunktet krever autentisering`() {
        testApplication {
            installApplication {
                forutgåendeMedlemskapApi(MockDataSource(), inMemoryRepositoryRegistry, testGatewayProvider())
            }
            val svar = client.get("/api/behandling/${UUID.randomUUID()}/grunnlag/forutgaaendemedlemskap")
            assertThat(svar.status).isEqualTo(HttpStatusCode.Unauthorized)
        }
    }

    @Test
    fun `openapi beskriver delvurderinger i grunnlag og manuell vurdering`() {
        testApplication {
            installApplication {
                forutgåendeMedlemskapApi(MockDataSource(), inMemoryRepositoryRegistry, testGatewayProvider())
            }
            val svar = client.get("/openapi.json")
            assertThat(svar.status).isEqualTo(HttpStatusCode.OK)
            assertThat(svar.bodyAsText()).contains("PeriodisertForutgåendeMedlemskapGrunnlagResponse", "delvurderinger")
        }
    }
}

@Fakes
@Tag("db")
class ForutgåendeMedlemskapGrunnlagApiTest : BaseApiTest() {
    @Test
    fun `grunnlaget bruker fallback for eldre behandlinger når personopplysninger finnes`() {
        val sak = opprettInMemorySak(1 januar 2025)
        val behandling = opprettBehandling(sak, TypeBehandling.Førstegangsbehandling)

        try {
            TestDataSource().use { dataSource ->
                testApplication {
                    installApplication {
                        forutgåendeMedlemskapApi(dataSource, inMemoryRepositoryRegistry, testGatewayProvider())
                    }
                    val klient = createClient()
                    suspend fun hentGrunnlag(): PeriodisertForutgåendeMedlemskapGrunnlagResponse {
                        val svar = klient.get(
                            "/api/behandling/${behandling.referanse.referanse}/grunnlag/forutgaaendemedlemskap"
                        ) {
                            bearerAuth(AzureTokenGen("behandlingsflyt").generate(false, "behandlingsflyt", "Z123456"))
                        }
                        assertThat(svar.status).isEqualTo(HttpStatusCode.OK)
                        return svar.body()
                    }

                    assertThat(hentGrunnlag().delvurderinger).isEmpty()
                    InMemoryPersonopplysningForutgåendeRepository.lagre(
                        behandling.id,
                        PersonopplysningMedHistorikk(
                            id = 1,
                            fødselsdato = Fødselsdato(1 januar 1990),
                            dødsdato = null,
                            statsborgerskap = listOf(Statsborgerskap("NOR")),
                            folkeregisterStatuser = emptyList()
                        )
                    )
                    assertThat(hentGrunnlag().delvurderinger.single().relevantDato)
                        .isEqualTo(sak.rettighetsperiode.fom)
                }
            }
        } finally {
            InMemoryPersonopplysningForutgåendeRepository.slett(behandling.id)
        }
    }

    @Test
    fun `grunnlaget viser gjeldende delvurderinger og vurderinger fra riktig behandling`() {
        val sak = opprettInMemorySak(1 januar 2025)
        val forrige = opprettBehandling(sak, TypeBehandling.Førstegangsbehandling)
        val behandling = opprettBehandling(sak, TypeBehandling.Revurdering, forrige.id)
        val tidligere = delvurdering(forrige.id, 1 januar 2025, true)
        val gjeldende = delvurdering(behandling.id, 1 juni 2025, false)
        InMemoryForutgåendeDelvurderingRepository.lagre(forrige.id, listOf(tidligere))
        InMemoryForutgåendeDelvurderingRepository.lagre(behandling.id, listOf(gjeldende))
        InMemoryForutgåendeMedlemskapRepository.lagreVurderinger(
            behandling.id,
            listOf(
                manuellVurdering(forrige.id, 1 januar 2025, 31 desember 2025),
                manuellVurdering(behandling.id, 1 januar 2026, null)
            )
        )

        try {
            TestDataSource().use { dataSource ->
                testApplication {
                    installApplication {
                        forutgåendeMedlemskapApi(dataSource, inMemoryRepositoryRegistry, testGatewayProvider())
                    }
                    val svar = createClient().get(
                        "/api/behandling/${behandling.referanse.referanse}/grunnlag/forutgaaendemedlemskap"
                    ) {
                        bearerAuth(AzureTokenGen("behandlingsflyt").generate(false, "behandlingsflyt", "Z123456"))
                    }
                    assertThat(svar.status).isEqualTo(HttpStatusCode.OK)
                    val grunnlag = svar.body<PeriodisertForutgåendeMedlemskapGrunnlagResponse>()
                    assertThat(grunnlag.delvurderinger).containsExactly(gjeldende.tilDelvurderingForKrav())
                    assertThat(grunnlag.sisteVedtatteVurderinger.single().delvurderinger).isEqualTo(tidligere.vurdering())
                    assertThat(grunnlag.nyeVurderinger.single().delvurderinger).isEqualTo(gjeldende.vurdering())
                }
            }
        } finally {
            InMemoryForutgåendeDelvurderingRepository.slett(forrige.id)
            InMemoryForutgåendeDelvurderingRepository.slett(behandling.id)
            InMemoryForutgåendeMedlemskapRepository.slett(behandling.id)
        }
    }

    private fun delvurdering(id: BehandlingId, dato: LocalDate, automatisk: Boolean) =
        ForutgåendeDelvurderingerGrunnlag(automatisk, emptyList(), dato, id)

    private fun manuellVurdering(id: BehandlingId, fom: LocalDate, tom: LocalDate?) =
        ManuellVurderingForForutgåendeMedlemskap(
            begrunnelse = "Vurdert",
            harForutgåendeMedlemskap = true,
            varMedlemMedNedsattArbeidsevne = null,
            medlemMedUnntakAvMaksFemAar = null,
            vurdertAv = SYSTEMBRUKER,
            vurdertTidspunkt = LocalDateTime.of(2026, 1, 1, 12, 0),
            vurdertIBehandling = id,
            fom = fom,
            tom = tom
        )
}
