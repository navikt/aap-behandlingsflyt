package no.nav.aap.behandlingsflyt.repository.sak

import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.GraderingGrunnlag
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.Minstesats
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.Tilkjent
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.rettighetstype.RettighetstypeFaktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.genererVilkårsresultat
import no.nav.aap.behandlingsflyt.help.sak
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.repository.behandling.BehandlingRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.tilkjentytelse.TilkjentYtelseRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.behandling.vedtak.VedtakRepositoryImpl
import no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.rettighetstype.RettighetstypeRepositoryImpl
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.komponenter.verdityper.GUnit
import no.nav.aap.komponenter.verdityper.Prosent
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

@Tag("db")
class SakRepositoryImplBarnetilleggTest {
    private lateinit var dataSource: TestDataSource
    private val datoForNyBarnetilleggsats = 1 januar 2027

    @BeforeEach
    fun setUp() {
        dataSource = TestDataSource()
    }

    @AfterEach
    fun tearDown() {
        dataSource.close()
    }

    @Test
    fun `tar med sak når barnetillegg og rett til AAP overlapper forbi datoen for ny barnetilleggsats`() {
        val sakId = opprettSak(
            barnetilleggPeriode = Periode(1 januar 2026, 31 desember 2027),
            rettPeriode = Periode(1 januar 2026, 30 juni 2027),
        )

        assertThat(finnSaker()).contains(sakId)
    }

    @Test
    fun `tar med sak når retten starter etter datoen for ny barnetilleggsats og overlapper barnetillegget`() {
        val sakId = opprettSak(
            barnetilleggPeriode = Periode(1 januar 2027, 31 desember 2027),
            rettPeriode = Periode(1 mars 2027, 31 desember 2028),
        )

        assertThat(finnSaker()).contains(sakId)
    }

    @Test
    fun `tar ikke med sak der retten til AAP er opphørt før datoen for ny barnetilleggsats`() {
        val sakId = opprettSak(
            barnetilleggPeriode = Periode(1 januar 2026, 31 desember 2027),
            rettPeriode = Periode(1 januar 2026, 31 desember 2026),
        )

        assertThat(finnSaker()).doesNotContain(sakId)
    }

    @Test
    fun `tar ikke med sak der barnetillegget slutter før datoen for ny barnetilleggsats`() {
        val sakId = opprettSak(
            barnetilleggPeriode = Periode(1 januar 2026, 31 desember 2026),
            rettPeriode = Periode(1 januar 2026, 31 desember 2028),
        )

        assertThat(finnSaker()).doesNotContain(sakId)
    }

    @Test
    fun `tar med sak der barnetillegg og rett bare overlapper på selve datoen for ny barnetilleggsats`() {
        val sakId = opprettSak(
            barnetilleggPeriode = Periode(1 januar 2026, 1 januar 2027),
            rettPeriode = Periode(1 januar 2026, 1 januar 2027),
        )

        assertThat(finnSaker()).contains(sakId)
    }

    @Test
    fun `tar ikke med sak der barnetillegg og rett ikke gjelder samtidig`() {
        val sakId = opprettSak(
            barnetilleggPeriode = Periode(1 januar 2026, 31 desember 2026),
            rettPeriode = Periode(1 januar 2027, 31 desember 2028),
        )

        assertThat(finnSaker()).doesNotContain(sakId)
    }

    @Test
    fun `tar ikke med sak uten barnetillegg`() {
        val sakId = opprettSak(
            barnetilleggPeriode = Periode(1 januar 2026, 31 desember 2028),
            rettPeriode = Periode(1 januar 2026, 31 desember 2028),
            barnetillegg = Beløp(0),
        )

        assertThat(finnSaker()).doesNotContain(sakId)
    }

    @Test
    fun `tar ikke med sak uten rettighetstypegrunnlag`() {
        val sakId = opprettSak(
            barnetilleggPeriode = Periode(1 januar 2026, 31 desember 2028),
            rettPeriode = null,
        )

        assertThat(finnSaker()).doesNotContain(sakId)
    }

    private fun finnSaker(): List<SakId> =
        dataSource.transaction { SakRepositoryImpl(it).finnSakerMedBarnetillegg(datoForNyBarnetilleggsats) }

    private fun opprettSak(
        barnetilleggPeriode: Periode,
        rettPeriode: Periode?,
        barnetillegg: Beløp = Beløp(100),
    ): SakId = dataSource.transaction { connection ->
        val sak = sak(connection, barnetilleggPeriode.fom)
        val behandling = finnEllerOpprettBehandling(connection, sak)

        TilkjentYtelseRepositoryImpl(connection).lagre(
            behandling.id,
            tidslinjeOf(barnetilleggPeriode to tilkjent(barnetillegg))
        )
        if (rettPeriode != null) {
            RettighetstypeRepositoryImpl(connection).lagre(
                behandling.id,
                tidslinjeOf(rettPeriode to RettighetsType.BISTANDSBEHOV),
                RettighetstypeFaktagrunnlag(vilkårsresultat = genererVilkårsresultat(barnetilleggPeriode)),
                versjon = "1"
            )
        }
        VedtakRepositoryImpl(connection).lagre(behandling.id, LocalDateTime.now(), barnetilleggPeriode.fom)
        BehandlingRepositoryImpl(connection).oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)

        sak.id
    }

    private fun tilkjent(barnetillegg: Beløp) = Tilkjent(
        dagsats = Beløp(999),
        gradering = Prosent.`66_PROSENT`,
        graderingGrunnlag = GraderingGrunnlag(
            Prosent.`0_PROSENT`,
            Prosent.`0_PROSENT`,
            Prosent.`0_PROSENT`,
            Prosent.`0_PROSENT`,
            Prosent.`0_PROSENT`,
            Prosent.`0_PROSENT`,
        ),
        barnetillegg = barnetillegg,
        grunnlagsfaktor = GUnit("1.0"),
        antallBarn = 1,
        barnepensjonDagsats = Beløp(0),
        barnetilleggsats = Beløp(37),
        grunnbeløp = Beløp(1000),
        utbetalingsdato = LocalDate.now().plusDays(14),
        minsteSats = Minstesats.IKKE_MINSTESATS,
        redusertDagsats = null
    )
}
