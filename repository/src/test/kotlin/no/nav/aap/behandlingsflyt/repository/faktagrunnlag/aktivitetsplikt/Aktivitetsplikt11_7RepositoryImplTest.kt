package no.nav.aap.behandlingsflyt.repository.faktagrunnlag.aktivitetsplikt

import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Grunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.BekreftetVarselgjenbruk11_7
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Utfall
import no.nav.aap.behandlingsflyt.help.assertTidslinje
import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.opprettSak
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.StandardSammenslåere
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Tid
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.util.*

@Tag("db")
@Suppress("ClassName")
internal class Aktivitetsplikt11_7RepositoryImplTest {

    companion object {
        private lateinit var dataSource: TestDataSource

        @BeforeAll
        @JvmStatic
        fun setup() {
            dataSource = TestDataSource()
        }

        @Test
        fun `bekreftet gjenbruk er knyttet til én vurdering og kopieres ikke`() {
            dataSource.transaction { connection ->
                val kilde = finnEllerOpprettBehandling(connection, opprettSak(connection, LocalDate.now()))
                val behandling = finnEllerOpprettBehandling(connection, opprettSak(connection, LocalDate.now()))
                val kopi = finnEllerOpprettBehandling(connection, opprettSak(connection, LocalDate.now()))
                val repository = Aktivitetsplikt11_7RepositoryImpl(connection)
                val bekreftelse = BekreftetVarselgjenbruk11_7(
                    Instant.parse("2026-12-01T10:00:00Z"),
                    kilde.id,
                    BrevbestillingReferanse(UUID.randomUUID()),
                    "Det tidligere varslet dekker datorettingen.",
                    Bruker("ident")
                )

                repository.lagreVarselgjenbruk(behandling.id, bekreftelse)
                repository.lagreVarselgjenbruk(behandling.id, bekreftelse)
                repository.kopier(behandling.id, kopi.id)

                assertThat(repository.hentVarselgjenbruk(behandling.id, bekreftelse.vurderingOpprettet))
                    .isEqualTo(bekreftelse)
                assertThat(repository.hentVarselgjenbruk(behandling.id, bekreftelse.vurderingOpprettet.plusSeconds(1)))
                    .isNull()
                assertThat(repository.hentVarselgjenbruk(kopi.id, bekreftelse.vurderingOpprettet)).isNull()
                repository.slett(kilde.id)
                repository.slett(kilde.id)
                assertThat(repository.hentVarselgjenbruk(behandling.id, bekreftelse.vurderingOpprettet)).isNull()
            }
        }

        @AfterAll
        @JvmStatic
        fun tearDown() = dataSource.close()
    }

    @Test
    fun `Lagrer ned og henter vurdering av aktivitetsplikt § 11-7`() {
        dataSource.transaction { connection ->
            val sak = opprettSak(connection, LocalDate.now())
            val behandling = finnEllerOpprettBehandling(connection, sak)

            val aktivitetspliktRepository = Aktivitetsplikt11_7RepositoryImpl(connection)
            val vurdering = Aktivitetsplikt11_7Vurdering(
                begrunnelse = "Begrunnelse",
                erOppfylt = true,
                vurdertAv = Bruker("ident"),
                fom = 1 januar 2023,
                opprettet = Instant.parse("2023-01-01T12:00:00Z"),
                vurdertIBehandling = behandling.id,
                skalIgnorereVarselFrist = false
            )

            aktivitetspliktRepository.lagre(behandling.id, listOf(vurdering))
            val grunnlag = aktivitetspliktRepository.hentHvisEksisterer(behandling.id)

            assertThat(grunnlag).isEqualTo(Aktivitetsplikt11_7Grunnlag(listOf(vurdering)))

            val varselBrevbestillingReferanse = BrevbestillingReferanse(UUID.randomUUID())
            val varselSendt = LocalDate.of(2023, 1, 1)
            val frist = LocalDate.of(2023, 1, 25)

            aktivitetspliktRepository.lagreVarsel(behandling.id, varselBrevbestillingReferanse)
            aktivitetspliktRepository.lagreFrist(behandling.id, varselSendt, frist)

            val vurdering2 = Aktivitetsplikt11_7Vurdering(
                begrunnelse = "Begrunnelse 2",
                erOppfylt = false,
                utfall = Utfall.STANS,
                vurdertAv = Bruker("ident2"),
                fom = 1 februar 2023,
                opprettet = Instant.parse("2023-01-02T12:10:00Z"),
                vurdertIBehandling = behandling.id,
                skalIgnorereVarselFrist = false
            )
            val nyTidslinje = grunnlag!!.tidslinje()
                .kombiner(
                    Tidslinje(Periode(vurdering2.fom, Tid.MAKS), vurdering2),
                    StandardSammenslåere.prioriterHøyreSideCrossJoin()
                )

            aktivitetspliktRepository.lagre(
                behandling.id,
                nyTidslinje.segmenter().map { it.verdi }
            )

            val grunnlag2 = aktivitetspliktRepository.hentHvisEksisterer(behandling.id)
            grunnlag2!!.tidslinje().assertTidslinje(
                Segment(Periode(1 januar 2023, 31 januar 2023)) {
                    assertThat(it).isEqualTo(vurdering)
                },
                Segment(Periode(1 februar 2023, Tid.MAKS)) {
                    assertThat(it).isEqualTo(vurdering2)
                }
            )

            val varsel = aktivitetspliktRepository.hentVarselHvisEksisterer(behandling.id)
            assertThat(varsel).isNotNull
            assertThat(varsel?.sendtDato).isEqualTo(varselSendt)
            assertThat(varsel?.svarfrist).isEqualTo(frist)
            assertThat(varsel?.varselId).isEqualTo(varselBrevbestillingReferanse)
        }
    }
}
