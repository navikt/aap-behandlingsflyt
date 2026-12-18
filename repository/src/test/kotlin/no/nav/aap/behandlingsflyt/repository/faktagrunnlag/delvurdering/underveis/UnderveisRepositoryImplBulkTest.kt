package no.nav.aap.behandlingsflyt.repository.faktagrunnlag.delvurdering.underveis

import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.ArbeidsGradering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.help.finnEllerOpprettBehandling
import no.nav.aap.behandlingsflyt.help.sak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.AlleAvskruddUnleash
import no.nav.aap.behandlingsflyt.test.LokalUnleash
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.minimalGatewayProvider
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.dbtest.TestDataSource
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`0_PROSENT`
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`100_PROSENT`
import no.nav.aap.komponenter.verdityper.TimerArbeid
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.math.BigDecimal

@Tag("db")
class UnderveisRepositoryImplBulkTest {

    private lateinit var dataSource: TestDataSource
    private val gatewayProvider = minimalGatewayProvider()

    @BeforeEach
    fun setUp() {
        dataSource = TestDataSource()
    }

    @AfterEach
    fun tearDown() {
        dataSource.close()
    }

    @Test
    fun `hentBulk returnerer grunnlag for kjente behandlinger og ignorerer ukjente`() {
        val sak1 = dataSource.transaction { sak(it, 1 januar 2025) }
        val sak2 = dataSource.transaction { sak(it, 1 januar 2025) }
        val periode = Periode(1 januar 2025, 31 januar 2025)

        val behandlingMedRett = dataSource.transaction { finnEllerOpprettBehandling(it, sak1, gatewayProvider = gatewayProvider) }
        val behandlingUtenRett = dataSource.transaction { finnEllerOpprettBehandling(it, sak2, gatewayProvider = gatewayProvider) }
        val ukjentId = BehandlingId(Long.MAX_VALUE)

        dataSource.transaction { connection ->
            UnderveisRepositoryImpl(connection).lagre(behandlingMedRett.id, listOf(oppfyltPeriode(periode)), object : Faktagrunnlag {})
            UnderveisRepositoryImpl(connection).lagre(behandlingUtenRett.id, listOf(ikkeOppfyltPeriode(periode)), object : Faktagrunnlag {})
        }

        val resultat = dataSource.transaction { connection ->
            UnderveisRepositoryImpl(connection).hentBulk(
                listOf(behandlingMedRett.id, behandlingUtenRett.id, ukjentId)
            )
        }

        assertThat(resultat).containsOnlyKeys(behandlingMedRett.id, behandlingUtenRett.id)
        assertThat(resultat[behandlingMedRett.id]?.harRett()).isTrue()
        assertThat(resultat[behandlingUtenRett.id]?.harRett()).isFalse()
    }

    @Test
    fun `hentBulk med tom liste returnerer tomt map uten DB-kall`() {
        val resultat = dataSource.transaction { connection ->
            UnderveisRepositoryImpl(connection).hentBulk(emptyList())
        }

        assertThat(resultat).isEmpty()
    }

    @Test
    fun `harRett bruker rettighetsbetingelser for aktivt grunnlag og begge toggleverdier`() {
        val oppfylt = nyBehandling()
        val tomtGrunnlag = nyBehandling()
        val utenRettighetstype = nyBehandling()
        val historiskReduksjon = nyBehandling()
        val historiskOpphør = nyBehandling()
        val deaktivertGrunnlag = nyBehandling()
        val ukjentId = BehandlingId(Long.MAX_VALUE)
        val periode = Periode(1 januar 2025, 31 januar 2025)

        dataSource.transaction { connection ->
            val repository = UnderveisRepositoryImpl(connection, AlleAvskruddUnleash)
            val input = object : Faktagrunnlag {}
            repository.lagre(oppfylt.id, listOf(oppfyltPeriode(periode)), input)
            repository.lagre(tomtGrunnlag.id, listOf(oppfyltPeriode(periode)), input)
            repository.lagre(tomtGrunnlag.id, emptyList(), input)
            repository.lagre(
                utenRettighetstype.id,
                listOf(
                    ikkeOppfyltPeriode(
                        periode,
                        rettighetsType = null,
                        avslagsårsak = UnderveisÅrsak.MELDEPLIKT_FRIST_IKKE_PASSERT
                    )
                ),
                input
            )
            repository.lagre(
                historiskReduksjon.id,
                listOf(
                    ikkeOppfyltPeriode(
                        periode,
                        rettighetsType = RettighetsType.BISTANDSBEHOV,
                        avslagsårsak = UnderveisÅrsak.MELDEPLIKT_FRIST_IKKE_PASSERT,
                        backFillStansOpphorEnabled = true
                    )
                ),
                input
            )
            repository.lagre(historiskOpphør.id, listOf(oppfyltPeriode(periode)), input)
            repository.lagre(historiskOpphør.id, emptyList(), input)
            lagreHistoriskOpphør(connection, oppfylt.id, historiskOpphør.id)
            repository.lagre(deaktivertGrunnlag.id, listOf(oppfyltPeriode(periode)), input)
            repository.lagre(
                deaktivertGrunnlag.id,
                listOf(ikkeOppfyltPeriode(periode)),
                input
            )
        }

        val behandlingIds = listOf(
            oppfylt.id,
            tomtGrunnlag.id,
            utenRettighetstype.id,
            historiskReduksjon.id,
            historiskOpphør.id,
            deaktivertGrunnlag.id
        )

        listOf(AlleAvskruddUnleash, LokalUnleash).forEach { unleash ->
            dataSource.transaction { connection ->
                val repository = UnderveisRepositoryImpl(connection, unleash)
                val resultat = repository.harRettForBehandlinger(behandlingIds + ukjentId)
                val reduksjonErRett = unleash.isEnabled(BehandlingsflytFeature.BackfillStansOpphor)
                val forventet = mapOf(
                    oppfylt.id to true,
                    tomtGrunnlag.id to false,
                    utenRettighetstype.id to false,
                    historiskReduksjon.id to reduksjonErRett,
                    historiskOpphør.id to false,
                    deaktivertGrunnlag.id to false
                )

                assertThat(resultat).containsExactlyInAnyOrderEntriesOf(forventet)
                assertThat(repository.harRettForBehandlinger(emptyList())).isEmpty()
                assertThat(repository.harRett(ukjentId)).isFalse()
                forventet.forEach { (behandlingId, harRett) ->
                    assertThat(repository.harRett(behandlingId)).isEqualTo(harRett)
                }

                val hentetBulk = repository.hentBulk(behandlingIds)
                forventet.forEach { (behandlingId, harRett) ->
                    assertThat(hentetBulk.getValue(behandlingId).harRett()).isEqualTo(harRett)
                }
            }
        }
    }

    private fun nyBehandling() = dataSource.transaction { connection ->
        val sak = sak(connection, 1 januar 2025)
        finnEllerOpprettBehandling(connection, sak, gatewayProvider = gatewayProvider)
    }

    private fun lagreHistoriskOpphør(connection: DBConnection, oppfyltId: BehandlingId, historiskId: BehandlingId) {
        connection.execute(
            """
                INSERT INTO underveis_periode (
                    perioder_id, periode, utfall, rettighetstype, avslagsarsak, grenseverdi,
                    timer_arbeid, gradering, meldeperiode, trekk_dagsatser, andel_arbeidsevne,
                    bruker_av_kvoter, institusjonsoppholdreduksjon, meldeplikt_status,
                    meldekort_mottatt, meldeplikt_gradering, andel_arbeid, meldedato
                )
                SELECT historisk.perioder_id, up.periode, 'IKKE_OPPFYLT', up.rettighetstype,
                       'VARIGHETSKVOTE_BRUKT_OPP', up.grenseverdi, up.timer_arbeid, up.gradering,
                       up.meldeperiode, up.trekk_dagsatser, up.andel_arbeidsevne, up.bruker_av_kvoter,
                       up.institusjonsoppholdreduksjon, up.meldeplikt_status, up.meldekort_mottatt,
                       up.meldeplikt_gradering, up.andel_arbeid, up.meldedato
                FROM underveis_grunnlag historisk
                JOIN underveis_grunnlag oppfylt ON oppfylt.behandling_id = ?
                    AND oppfylt.aktiv = true
                JOIN underveis_periode up ON up.perioder_id = oppfylt.perioder_id
                    AND up.utfall = 'OPPFYLT'
                WHERE historisk.behandling_id = ? AND historisk.aktiv = true
            """.trimIndent()
        ) {
            setParams {
                setLong(1, oppfyltId.toLong())
                setLong(2, historiskId.toLong())
            }
        }
    }

    private fun oppfyltPeriode(periode: Periode) = Underveisperiode(
        periode = periode,
        meldePeriode = periode,
        utfall = Utfall.OPPFYLT,
        rettighetsType = RettighetsType.BISTANDSBEHOV,
        avslagsårsak = null,
        grenseverdi = `100_PROSENT`,
        arbeidsgradering = ArbeidsGradering(
            totaltAntallTimer = TimerArbeid(BigDecimal.ZERO),
            andelArbeid = `0_PROSENT`,
            fastsattArbeidsevne = `100_PROSENT`,
            gradering = `0_PROSENT`,
            opplysningerMottatt = null,
        ),
        trekk = Dagsatser(0),
        brukerAvKvoter = emptySet(),
        institusjonsoppholdReduksjon = `0_PROSENT`,
        meldepliktStatus = null,
        meldepliktGradering = null,
    )

    private fun ikkeOppfyltPeriode(
        periode: Periode,
        rettighetsType: RettighetsType? = null,
        avslagsårsak: UnderveisÅrsak = UnderveisÅrsak.VARIGHETSKVOTE_BRUKT_OPP,
        backFillStansOpphorEnabled: Boolean = false
    ) = Underveisperiode(
        periode = periode,
        meldePeriode = periode,
        utfall = Utfall.IKKE_OPPFYLT,
        rettighetsType = rettighetsType,
        avslagsårsak = avslagsårsak,
        grenseverdi = `100_PROSENT`,
        arbeidsgradering = ArbeidsGradering(
            totaltAntallTimer = TimerArbeid(BigDecimal.ZERO),
            andelArbeid = `0_PROSENT`,
            fastsattArbeidsevne = `100_PROSENT`,
            gradering = `0_PROSENT`,
            opplysningerMottatt = null,
        ),
        trekk = Dagsatser(0),
        brukerAvKvoter = emptySet(),
        institusjonsoppholdReduksjon = `0_PROSENT`,
        meldepliktStatus = null,
        meldepliktGradering = null,
        backFillStansOpphorEnabled = backFillStansOpphorEnabled,
    )
}
