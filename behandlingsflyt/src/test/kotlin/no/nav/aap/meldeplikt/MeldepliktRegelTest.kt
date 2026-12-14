package no.nav.aap.meldeplikt

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType.BISTANDSBEHOV
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.UnderveisInput
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Vurdering
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.tomUnderveisInput
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.april
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.mai
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.behandlingsflyt.test.november
import no.nav.aap.behandlingsflyt.test.september
import no.nav.aap.komponenter.tidslinje.JoinStyle
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

class MeldepliktRegelTest {

    private data class Forventer(
        val fom: LocalDate,
        val tom: LocalDate,
        val vurdering: MeldepliktVurdering,
    )

    @Test
    fun `Sent virkningstidspunkt ny adferdi`() {
        val rettighetsperiode = Periode(
            31 mars 2025,
            30 mars 2026
        )

        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                26 mai 2025 to JournalpostId("1"),
            ),
        )

        val vurdertTidslinje = vurder(
            input,
            vurderinger = tidslinjeOf(
                Periode(31 mars 2025, 11 mai 2025) to Vurdering(fårAapEtter = null),
                Periode(12 mai 2025, 30 mars 2026) to Vurdering(fårAapEtter = BISTANDSBEHOV),
            )
        )

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 31 mars 2025,
                tom = 13 april 2025,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 14 april 2025,
                tom = 11 mai 2025,
                vurdering = MeldepliktVurdering.UtenRett,
            ),
            Forventer(
                fom = 12 mai 2025,
                tom = 25 mai 2025,
                vurdering = MeldepliktVurdering.FørsteMeldeperiodeMedRett,
            ),
            Forventer(
                fom = 26 mai 2025,
                tom = 8 juni 2025,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 26 mai 2025),
            ),
            Forventer(
                fom = 9 juni 2025,
                tom = 30 mars 2026,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
        )
    }

    /*   2020
     *           January                   February                   March
     *   Mo  Tu We Th Fr Sa Su      Mo  Tu We Th Fr Sa  Su      Mo  Tu We Th Fr  Sa  Su
     *                                               1   2                           [1]
     *   [6]  7  8  9 10 11 12      [3]  4  5  6  7  8   9
     *   13  14 15 16 17 18 19      10  11 12 13 14 15 [16]
     *  [20] 21 22 23 24 25 26     [17] 18 19 20 21 22  23
     *   27  28 29 30 31            24  25 26 27 28 29
     *
     */
    @Test
    fun `Meldeplikt overholdt ved innsendt på fastsatt dag`() {
        val rettighetsperiode = Periode(
            6 januar 2020,
            1 mars 2020
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                20 januar 2020 to JournalpostId("1"),
                3 februar 2020 to JournalpostId("2"),
                17 februar 2020 to JournalpostId("3"),
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 6 januar 2020,
                tom = 19 januar 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 20 januar 2020,
                tom = 2 februar 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 20 januar 2020),
            ),
            Forventer(
                fom = 3 februar 2020,
                tom = 16 februar 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 3 februar 2020),
            ),
            Forventer(
                fom = 17 februar 2020,
                tom = 1 mars 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 17 februar 2020),
            ),
        )
    }

    /**
     * ```
     *     December 2025              January 2026
     *  Su Mo Tu We Th Fr Sa     Su Mo Tu We Th Fr Sa
     *      1  2  3  4  5  6                  1  2  3
     *   7  8  9 10 11 12 13      4  5  6  7  8  9 10
     *  14 15 16 17 18 19 20     11 12 13 14 15 16 17
     *  21 22 23 24 25 26 27     18 19 20 21 22 23 24
     *  28 29 30 31              25 26 27 28 29 30 31
     *  ```
     */
    @Test
    fun `skal kunne levere tidlig meldekort 17 desember, og oppfylle meldeplikt i perioden etter`() {
        /// få oppfylt også neste meldeperiode (3 ukers)
        val rettighetsperiode = Periode(29 november 2025, 19 januar 2026)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                8 desember 2025 to JournalpostId("2"),
                17 desember 2025 to JournalpostId("3"), // meldekort blir sendt inn
                5 januar 2026 to JournalpostId("4"),
                19 januar 2026 to JournalpostId("5"),
            ),
        )
        // behandling kjøres på `nå`
        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 29 november 2025,
                tom = 7 desember 2025,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 8 desember 2025,
                tom = 21 desember 2025,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 8 desember 2025),
            ),
            Forventer(
                fom = 22 desember 2025,
                tom = 4 januar 2026,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 17 desember 2025),
            ),
            Forventer(
                fom = 5 januar 2026,
                tom = 18 januar 2026,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("4"), 5 januar 2026),
            ),
            Forventer(
                fom = 19 januar 2026,
                tom = 19 januar 2026,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("5"), 19 januar 2026),
            ),
        )
    }

    /**
     * ```
     *    November 2025           December 2025              January 2026
     * Su Mo Tu We Th Fr Sa    Su Mo Tu We Th Fr Sa     Su Mo Tu We Th Fr Sa
     *                    1        1  2  3  4  5  6                  1  2  3
     *  2  3  4  5  6  7  8     7  8  9 10 11 12 13      4  5  6  7  8  9 10
     *  9 10 11 12 13 14 15    14 15 16 17 18 19 20     11 12 13 14 15 16 17
     * 16 17 18 19 20 21 22    21 22 23 24 25 26 27     18 19 20 21 22 23 24
     * 23 24 25 26 27 28 29    28 29 30 31              25 26 27 28 29 30 31
     * 30
     * ```
     */
    @Test
    fun `sender inn 17de, men er ikke ajour med meldeplikt`() {
        val rettighetsperiode = Periode(24 november 2025, 19 januar 2026)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                17 desember 2025 to JournalpostId("3"),
                5 januar 2026 to JournalpostId("5"),
                19 januar 2026 to JournalpostId("6"),
            ),
        )
        // behandling kjøres på `nå`
        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            // oppfylt pga søknad
            Forventer(
                fom = 24 november 2025,
                tom = 7 desember 2025,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            // ikke meldt seg for en uke
            Forventer(
                fom = 8 desember 2025,
                tom = 16 desember 2025,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            // ok for resten av perioden
            Forventer(
                fom = 17 desember 2025,
                tom = 21 desember 2025,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 17 desember 2025),
            ),
            Forventer(
                fom = 22 desember 2025,
                tom = 4 januar 2026,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 17 desember 2025),
            ),
            Forventer(
                fom = 5 januar 2026,
                tom = 18 januar 2026,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("5"), 5 januar 2026),
            ),
            Forventer(
                fom = 19 januar 2026,
                tom = 19 januar 2026,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("6"), 19 januar 2026),
            ),
        )
    }

    /**
     * ```
     *    November 2025           December 2025              January 2026
     * Su Mo Tu We Th Fr Sa    Su Mo Tu We Th Fr Sa     Su Mo Tu We Th Fr Sa
     *                    1        1  2  3  4  5  6                  1  2  3
     *  2  3  4  5  6  7  8     7  8  9 10 11 12 13      4  5  6  7  8  9 10
     *  9 10 11 12 13 14 15    14 15 16 17 18 19 20     11 12 13 14 15 16 17
     * 16 17 18 19 20 21 22    21 22 23 24 25 26 27     18 19 20 21 22 23 24
     * 23 24 25 26 27 28 29    28 29 30 31              25 26 27 28 29 30 31
     * 30
     * ```
     */
    @ParameterizedTest
    @ValueSource(ints = [15, 16, 17])
    fun `samme tester som over, men for ikke samme fase`(dag: Int) {
        val rettighetsperiode = Periode(23 november 2025, 19 januar 2026)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                1 desember 2025 to JournalpostId("2"),
                dag desember 2025 to JournalpostId("3"),
                29 desember 2025 to JournalpostId("4"),
                12 januar 2026 to JournalpostId("5"),
            ),
        )
        // behandling kjøres på `nå`
        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 23 november 2025,
                tom = 30 november 2025,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 1 desember 2025,
                tom = 7 desember 2025,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 1 desember 2025),
            ),
            Forventer(
                fom = 15 desember 2025,
                tom = 28 desember 2025,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("3"), dag desember 2025),
            ),
            Forventer(
                fom = 29 desember 2025,
                tom = 11 januar 2026,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("4"), 29 desember 2025),
            ),
            Forventer(
                fom = 12 januar 2026,
                tom = 19 januar 2026,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("5"), 12 januar 2026),
            ),
        )
    }

    /**
    ```
    April                      May                       June
    Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
    1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
    6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
    13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
    20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
    27 28 29 30               25 26 27 28 29 30 31      29 30
    ```
     */
    @Test
    fun `Skal starte med full utbetalingsplan`() {
        val rettighetsperiode = Periode(20 april 2020, 19 april 2021)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
        )
        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 20 april 2020,
                tom = 3 mai 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 19 april 2021,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
        )
    }

    /**
     * ```
     *     2020
     *           January                  February                  March
     *   Mo  Tu We Th Fr Sa Su     Mo Tu We Th Fr Sa Su     Mo  Tu We Th Fr  Sa  Su
     *                                             1 [2]                          1
     *   [6]  7  8  9 10 11 12      3  4  5  6  7  8  9      2   3  4  5 [6]  7   8
     *   13  14 15 16 17 18 19     10 11 12 13 14 15 16      9  10 11 12 13  14  15
     *   20  21 22 23 24 25 26     17 18 19 20 21 22 23     16  17 18 19 20  21  22
     *   27  28 29 30 31           24 25 26 27 28 29        23  24 25 26 27  28 [29]
     *                                                     [30] 31
     * ```
     */
    @Test
    fun `Meldeplikt skal være stanset etter at man ikke har meldt seg og fristen utløpt`() {
        val rettighetsperiode = Periode(6 januar 2020, 29 mars 2020)

        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                2 februar 2020 to JournalpostId("1"),
                6 mars 2020 to JournalpostId("2"),
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 6 januar 2020, tom = 19 januar 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 20 januar 2020, tom = 1 februar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 2 februar 2020, tom = 2 februar 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 2 februar 2020),
            ),
            Forventer(
                fom = 3 februar 2020, tom = 16 februar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 17 februar 2020, tom = 1 mars 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 2 mars 2020, tom = 15 mars 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 6 mars 2020),
            ),
            Forventer(
                fom = 16 mars 2020, tom = 29 mars 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
        )
    }

    /*
               April                      May                       June
         Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
                1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
          6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
         13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
         20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
         27 28 29 30               25 26 27 28 29 30 31      29 30
         */
    @Test
    fun `Meldeplikt overholdt ved fritak hele meldeperioden`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            19 april 2021,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            meldepliktGrunnlag = MeldepliktGrunnlag(
                listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = rettighetsperiode.fom,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    )
                )
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = rettighetsperiode.fom.plusDays(14),
                tom = rettighetsperiode.tom,
                vurdering = MeldepliktVurdering.Fritak
            )
        )
    }

    /*
                 April                      May                       June
          Mo  Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
                  1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
           6   7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
          13  14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
         [20] 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
          27  28 29 30               25 26 27 28 29 30 31      29 30
         */
    @Test
    fun `Innsending etter fristen, men har fritak hele meldeperioden`() {
        val rettighetsperiode = Periode(20 april 2020, 19 april 2021)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            meldepliktGrunnlag = MeldepliktGrunnlag(
                listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = 20 april 2020,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    )
                )
            ),
            innsendingsTidspunkt = mapOf(28 april 2020 to JournalpostId("1")),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 20 april 2020,
                tom = 3 mai 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 19 april 2021,
                vurdering = MeldepliktVurdering.Fritak
            )
        )
    }

    /*
                 April                      May                       June
          Mo  Tu We Th Fr  Sa  Su      Mo  Tu  We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
                  1  2  3   4   5                     1  2  3       1  2  3  4  5  6  7

           6   7  8  9 10  11  12       4   5   6  7  8  9 10       8  9 10 11 12 13 14
          13  14 15 16 17  18  19      11 [12] 13 14 15 16 17      15 16 17 18 19 20 21

         [20] 21 22 23 24 [25] 26      18  19  20 21 22 23 24      22 23 24 25 26 27 28
          27  28 29 30                 25  26  27 28 29 30 31      29 30

          søknadsdato 20. april
          vedtaksdato 25. april
          virkningstidspunkt fra 12. mai (meldeperiode 4. – 17. mai)
          ----
          hele meldeperioden (4. – 17. mai) regnes som oppfylt, selv uten meldekort
         */
    @Test
    fun `Meldeplikten inntrer først etter virkningstidspunktet`() {
        val rettighetsperiode = Periode(20 april 2020, 19 april 2021)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
        )

        val vurdertTidslinje = vurder(
            input,
            tidslinjeOf(
                Periode(20 april 2020, 11 mai 2020) to Vurdering(fårAapEtter = null),
                Periode(12 mai 2020, 19 april 2021) to Vurdering(fårAapEtter = BISTANDSBEHOV),
            )
        )

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 20 april 2020,
                tom = 3 mai 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.UtenRett,
            ),
            Forventer(
                fom = 18 mai 2020,
                tom = 19 april 2021,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    /*
                 April                     May                       June
          Mo  Tu We Th Fr  Sa  Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
                  1  2  3   4   5                   1  2  3       1  2  3  4  5  6  7

           6   7  8  9 10  11  12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
          13  14 15 16 17  18  19      11 12 13 14 15 16 17      15 16 17 18 19 20 21

         [20] 21 22 23 24 [25] 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
          27  28 29 30                 25 26 27 28 29 30 31      29 30

          søknadsdato og vedtaksdato 20. april
          virkningstidspunkt fra 25. april (meldeperiode 20. april – 3. mai)
          ikke rett i meldeperioden fra 4. mai til 17. mai
          rett igjen fra  17. mai
          ----
          første meldeperiode er oppfylt fordi medlemmet anses som meldt på vedtaksdato
          tredje meldeperiode er oppfylt fordi det er første meldeperiode i en ny periode
         */
    @Test
    fun `Anser som meldt seg i overgangen fra ingen rett til å ha rett`() {
        val rettighetsperiode = Periode(20 april 2020, 19 april 2021)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
        )

        val vurdertTidslinje = vurder(
            input,
            tidslinjeOf(
                Periode(20 april 2020, 3 mai 2020) to Vurdering(fårAapEtter = BISTANDSBEHOV),
                Periode(4 mai 2020, 17 mai 2020) to Vurdering(fårAapEtter = null),
                Periode(18 mai 2020, 19 april 2021) to Vurdering(fårAapEtter = BISTANDSBEHOV),
            )
        )

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 20 april 2020,
                tom = 3 mai 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.UtenRett,
            ),
            Forventer(
                fom = 18 mai 2020,
                tom = 31 mai 2020,
                vurdering = MeldepliktVurdering.FørsteMeldeperiodeMedRett,
            ),
            Forventer(
                fom = 1 juni 2020,
                tom = 19 april 2021,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    //Meldeperiode 1: 6-19
    //Meldeperiode 2: 20-2
    //Meldeperiode 3: 3-16
    //Meldeperiode 4: 17-1
    @Test
    fun `Fremtidige meldeperioder er IKKE_OPPFYLT hvis forrige har ført til stans`() {
        val rettighetsperiode = Periode(
            6 januar 2020,
            1 mars 2020,
        )

        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 6 januar 2020, tom = 19 januar 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 20 januar 2020, tom = 1 februar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 2 februar 2020, tom = 2 februar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 3 februar 2020, tom = 16 februar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 17 februar 2020, tom = 1 mars 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    /*
               April                      May                       June
         Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
                1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
          6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
         13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
         20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
         27 28 29 30               25 26 27 28 29 30 31      29 30
         */
    @Test
    fun `Innsending siste dagen av fristen, oppfylt for hele meldeperioden`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            19 april 2021,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                11 mai 2020 to JournalpostId("1"),
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = rettighetsperiode.fom.plusDays(14),
                tom = rettighetsperiode.fom.plusDays(27),
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 11 mai 2020),
            ),
            Forventer(
                fom = rettighetsperiode.fom.plusDays(28),
                tom = rettighetsperiode.tom,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
        )
    }

    /*
               April                      May                       June
         Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
                1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
          6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
         13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
         20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
         27 28 29 30               25 26 27 28 29 30 31      29 30
         */
    @Test
    fun `Innsending siste dagen av fristen, oppfylt for hele meldeperioden, selv når meldeperioden har passert`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            19 april 2021,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                11 mai 2020 to JournalpostId("1"),
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = rettighetsperiode.fom.plusDays(14),
                tom = rettighetsperiode.fom.plusDays(27),
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 11 mai 2020),
            ),
            Forventer(
                fom = rettighetsperiode.fom.plusDays(28),
                tom = rettighetsperiode.tom,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
        )
    }

    /*   2020
     *           January                   February                   March
     *   Mo  Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo  Tu We Th Fr  Sa  Su
     *                                              1 [2]                           1
     *   [6]  7  8  9 10 11 12       3  4  5  6  7  8  9       2   3  4  5 [6]  7   8
     *   13  14 15 16 17 18 19      10 11 12 13 14 15 16       9  10 11 12 13  14  15
     *   20  21 22 23 24 25 26      17 18 19 20 21 22 23      16  17 18 19 20  21  22
     *   27  28 29 30 31            24 25 26 27 28 29         23  24 25 26 27  28 [29]
     *                                                       [30] 31
     */
    @Test
    fun `Meldeplikt er oppfylt fra dagen etter frist og ut meldeperioden ved innmelding dagen etter frist`() {
        val rettighetsperiode = Periode(
            6 januar 2020,
            16 februar 2020,
        )

        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                28 januar 2020 to JournalpostId("1"),
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 6 januar 2020, tom = 19 januar 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 20 januar 2020, tom = 27 januar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 28 januar 2020, tom = 2 februar 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 28 januar 2020),
            ),
            Forventer(
                fom = 3 februar 2020, tom = 16 februar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    /*   2020
     *           January                   February                   March
     *   Mo  Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo  Tu We Th Fr  Sa  Su
     *                                              1 [2]                           1
     *   [6]  7  8  9 10 11 12       3  4  5  6  7  8  9       2   3  4  5 [6]  7   8
     *   13  14 15 16 17 18 19      10 11 12 13 14 15 16       9  10 11 12 13  14  15
     *   20  21 22 23 24 25 26      17 18 19 20 21 22 23      16  17 18 19 20  21  22
     *   27  28 29 30 31            24 25 26 27 28 29         23  24 25 26 27  28 [29]
     *                                                       [30] 31
     */
    @Test
    fun `Meldeplikt er oppfylt fra innsending og ut meldeperioden ved innmelding etter frist`() {
        val rettighetsperiode = Periode(
            6 januar 2020,
            16 februar 2020,
        )

        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                30 januar 2020 to JournalpostId("1"),
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 6 januar 2020, tom = 19 januar 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 20 januar 2020, tom = 29 januar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 30 januar 2020, tom = 2 februar 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 30 januar 2020),
            ),
            Forventer(
                fom = 3 februar 2020, tom = 16 februar 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    /*
           April                      May                       June
     Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
            1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
      6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
     13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
     20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
     27 28 29 30               25 26 27 28 29 30 31      29 30
     */
    @Test
    fun `har fritak akkurat en meldeperiode, melder seg den neste`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            31 mai 2020,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            meldepliktGrunnlag = MeldepliktGrunnlag(
                listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = 4 mai 2020,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    ),
                    Fritaksvurdering(
                        harFritak = false,
                        fom = 18 mai 2020,
                        begrunnelse = "kan",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    )
                )
            ),
            innsendingsTidspunkt = mapOf(19 mai 2020 to JournalpostId("1")),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.Fritak,
            ),
            Forventer(
                fom = 18 mai 2020,
                tom = 31 mai 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 19 mai 2020),
            )
        )
    }

    /*
           April                       May                       June
     Mo Tu We Th Fr Sa Su      Mo  Tu We Th Fr Sa  Su      Mo Tu We Th Fr Sa Su
            1  2  3  4  5                    1  2   3        1  2  3  4  5  6  7
      6  7  8  9 10 11 12      [4]  5  6  7  8  9  10        8  9 10 11 12 13 14
     13 14 15 16 17 18 19      11  12 13 14 15 16 [17]      15 16 17 18 19 20 21
     20 21 22 23 24 25 26      18  19 20 21 22 23  24       22 23 24 25 26 27 28
     27 28 29 30               25  26 27 28 29 30  31       29 30
     */
    @Test
    fun `Hvis fritaksperiode == meldeperiode, oppfylt for kun den meldeperioden`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            31 mai 2020,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            meldepliktGrunnlag = MeldepliktGrunnlag(
                listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = 4 mai 2020,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    ),
                    Fritaksvurdering(
                        harFritak = false,
                        fom = 18 mai 2020,
                        begrunnelse = "kan",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    )
                )
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.Fritak,
            ),
            Forventer(
                fom = 18 mai 2020,
                tom = rettighetsperiode.tom,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
        )
    }

    /*
           April                       May                       June
     Mo Tu We Th Fr Sa Su      Mo  Tu We Th Fr Sa  Su      Mo Tu We Th Fr Sa Su
            1  2  3  4  5                    1  2   3        1  2  3  4  5  6  7
      6  7  8  9 10 11 12      [4]  5  6  7  8  9  10        8  9 10 11 12 13 14
     13 14 15 16 17 18 19      11  12 13 14 15 16 [17]      15 16 17 18 19 20 21
     20 21 22 23 24 25 26      18  19 20 21 22 23  24       22 23 24 25 26 27 28
     27 28 29 30               25  26 27 28 29 30  31       29 30
     */
    @Test
    fun `Meldefrist er etter rettighetsperioden`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            20 mai 2020,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(22 mai 2020 to JournalpostId("1")),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 18 mai 2020,
                tom = 20 mai 2020,
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 22 mai 2020)
            ),
        )
    }

    /*
          April                      May                       June
    Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
           1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
     6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
    13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
    20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
    27 28 29 30               25 26 27 28 29 30 31      29 30
    */
    @Test
    fun `får fritak etter meldefrist uten å ha meldt seg, får oppfylt fra fritaksdag og ut`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            17 mai 2020,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            meldepliktGrunnlag = MeldepliktGrunnlag(
                listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = 14 mai 2020,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    ),
                    Fritaksvurdering(
                        harFritak = false,
                        fom = 15 mai 2020,
                        begrunnelse = "kan",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    )
                )
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 13 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 14 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.Fritak,
            )
        )
    }

    /*
           April                      May                       June
     Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
            1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
      6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
     13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
     20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
     27 28 29 30               25 26 27 28 29 30 31      29 30
     */
    @Test
    fun `frist har passert, men dags dato er fortsatt i meldeperioden`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            17 mai 2020,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 14 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 15 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    /*
           April                      May                       June
     Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
            1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
      6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
     13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
     20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
     27 28 29 30               25 26 27 28 29 30 31      29 30
     */
    @Test
    fun `frist har ikke passert, forrige meldeperiode er oppfylt`() {
        val rettighetsperiode = Periode(20 april 2020, 17 mai 2020)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = 20 april 2020,
                tom = 3 mai 2020,
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    /*
           April                      May                       June
     Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
            1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
      6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
     13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
     20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
     27 28 29 30               25 26 27 28 29 30 31      29 30
     */
    @Test
    fun `frist har ikke passert, forrige meldeperiode er ikke oppfylt`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            31 mai 2020,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 18 mai 2020,
                tom = 31 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    /*
          April                      May                       June
    Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
           1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
     6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
    13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
    20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
    27 28 29 30               25 26 27 28 29 30 31      29 30
    */
    @Test
    fun `frist har ikke passert, forrige meldeperiode er ikke oppfylt, fritak etter fristen`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            31 mai 2020,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            meldepliktGrunnlag = MeldepliktGrunnlag(
                listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = 28 mai 2020,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = LocalDateTime.now(),
                        vurdertIBehandling = BehandlingId(1),
                    )
                )
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 18 mai 2020,
                tom = 27 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 28 mai 2020,
                tom = 31 mai 2020,
                vurdering = MeldepliktVurdering.Fritak,
            )
        )
    }

    /*
      April                      May                       June
Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su      Mo Tu We Th Fr Sa Su
       1  2  3  4  5                   1  2  3       1  2  3  4  5  6  7
 6  7  8  9 10 11 12       4  5  6  7  8  9 10       8  9 10 11 12 13 14
13 14 15 16 17 18 19      11 12 13 14 15 16 17      15 16 17 18 19 20 21
20 21 22 23 24 25 26      18 19 20 21 22 23 24      22 23 24 25 26 27 28
27 28 29 30               25 26 27 28 29 30 31      29 30
*/
    @Test
    fun `får oppfylt på rimelig grunn etter meldefrist uten å ha meldt seg`() {
        val rettighetsperiode = Periode(
            20 april 2020,
            14 juni 2020,
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            overstyringMeldepliktGrunnlag = OverstyringMeldepliktGrunnlag(
                listOf(
                    OverstyringMeldepliktVurdering(
                        perioder = listOf(
                            OverstyringMeldepliktVurderingPeriode(
                                fom = 4 mai 2020,
                                tom = 17 mai 2020,
                                begrunnelse = "kan ikke",
                                meldepliktOverstyringStatus = MeldepliktOverstyringStatus.RIMELIG_GRUNN
                            )
                        ),
                        vurdertAv = Bruker("saksbehandler"),
                        vurdertIBehandling = BehandlingReferanse(),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                    )
                )
            ),
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = rettighetsperiode.fom,
                tom = rettighetsperiode.fom.plusDays(13),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = 4 mai 2020,
                tom = 17 mai 2020,
                vurdering = MeldepliktVurdering.RimeligGrunnOverstyring,
            ),
            Forventer(
                fom = 18 mai 2020,
                tom = 31 mai 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            ),
            Forventer(
                fom = 1 juni 2020,
                tom = 14 juni 2020,
                vurdering = MeldepliktVurdering.IkkeMeldtSeg,
            )
        )
    }

    @Test
    fun `Får oppfylt i periode når det blir innsendt etter meldefrist i helligdagsunntak`() {
        val rettighetsperiode = Periode(
            LocalDate.of(2026, 5, 4), LocalDate.of(2026, 5, 31)
        )
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            innsendingsTidspunkt = mapOf(
                LocalDate.of(2026, 5, 26) to JournalpostId("1")
            ),
        )
        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(
                fom = LocalDate.of(2026, 5, 4),
                tom = LocalDate.of(2026, 5, 17),
                vurdering = MeldepliktVurdering.FørVedtak,
            ),
            Forventer(
                fom = LocalDate.of(2026, 5, 18),
                tom = LocalDate.of(2026, 5, 31),
                vurdering = MeldepliktVurdering.MeldtSeg(JournalpostId("1"), LocalDate.of(2026, 5, 26)),
            )
        )
    }

    @Test
    fun `revurdering tilbake i tid flytter ikke fritaket for første meldeperiode bort`() {
        val rettighetsperiode = Periode(16 november 2026, 10 januar 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                14 desember 2026 to JournalpostId("1"),
                28 desember 2026 to JournalpostId("2"),
            ),
        ).copy(
            vedtakshistorikk = listOf(
                vedtak(1 september 2026, Periode(30 november 2026, 10 januar 2027)),
                vedtak(15 desember 2026, Periode(16 november 2026, 10 januar 2027)),
            )
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(16 november 2026, 29 november 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(30 november 2026, 13 desember 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 28 desember 2026)),
        )
    }

    @Test
    fun `gjeninnvilgelse tilbake i tid gir fritak til første meldeperiode som starter etter vedtaket`() {
        val rettighetsperiode = Periode(16 november 2026, 16 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                14 desember 2026 to JournalpostId("1"),
                28 desember 2026 to JournalpostId("2"),
                11 januar 2027 to JournalpostId("3"),
                3 mai 2027 to JournalpostId("4"),
            ),
        ).copy(
            vedtakshistorikk = listOf(
                vedtak(1 september 2026, Periode(30 november 2026, 16 mai 2027)),
                vedtak(15 desember 2026, Periode(16 november 2026, 16 mai 2027)),
                vedtak(20 januar 2027, Periode(16 november 2026, 20 januar 2027)),
                vedtak(20 april 2027, Periode(16 november 2026, 16 mai 2027)),
            )
        )

        val vurdertTidslinje = vurder(input)

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(16 november 2026, 29 november 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(30 november 2026, 13 desember 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 28 desember 2026)),
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 11 januar 2027)),
            Forventer(25 januar 2027, 2 mai 2027, MeldepliktVurdering.FørVedtak),
            Forventer(3 mai 2027, 16 mai 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("4"), 3 mai 2027)),
        )
    }

    @Test
    fun `vedtakshistorikk gir aldri strengere meldeplikt enn uten historikk`() {
        // Rett ble først gitt fra 16. november, men en revurdering flyttet starten til 30. november.
        val rettighetsperiode = Periode(16 november 2026, 10 januar 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 november 2026,
        )
        val vurderinger = tidslinjeOf(
            Periode(16 november 2026, 29 november 2026) to Vurdering(fårAapEtter = null),
            Periode(30 november 2026, 10 januar 2027) to Vurdering(fårAapEtter = BISTANDSBEHOV),
        )
        val historikk = listOf(
            vedtak(1 november 2026, Periode(16 november 2026, 10 januar 2027)),
            vedtak(5 januar 2027, Periode(30 november 2026, 10 januar 2027)),
        )

        val utenHistorikk = vurder(input, vurderinger)
        val medHistorikk = vurder(input.copy(vedtakshistorikk = historikk), vurderinger)

        assertThat(medHistorikk.segmenter().map { it.periode to it.verdi.meldepliktVurdering })
            .isEqualTo(utenHistorikk.segmenter().map { it.periode to it.verdi.meldepliktVurdering })
        assertThat(medHistorikk.segment(30 november 2026)?.verdi?.meldepliktVurdering)
            .isEqualTo(MeldepliktVurdering.FørsteMeldeperiodeMedRett)
    }

    @Test
    fun `vedtakshistorikk endrer ikke status når bruker har meldt seg`() {
        val rettighetsperiode = Periode(16 november 2026, 13 desember 2026)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(30 november 2026 to JournalpostId("1")),
        )
        val historikk = listOf(vedtak(1 september 2026, Periode(30 november 2026, 13 desember 2026)))

        val vurdertTidslinje = vurder(input.copy(vedtakshistorikk = historikk))

        assertThat(vurdertTidslinje.segment(30 november 2026)?.verdi?.meldepliktVurdering)
            .isEqualTo(MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 30 november 2026))
    }

    @Test
    fun `vedtak fattet samme dag som meldeperioden starter gjelder ikke for perioden`() {
        val meldeperioder = listOf(
            Periode(30 november 2026, 13 desember 2026),
            Periode(14 desember 2026, 27 desember 2026),
        )
        val historikk = listOf(
            VedtakMedRett((30 november 2026).atTime(8, 0), listOf(Periode(16 november 2026, 27 desember 2026)))
        )

        val resultat = MeldepliktVedtakshistorikk.meldeperioderBrukerIkkeKunneMeldeSegFor(historikk, meldeperioder)

        assertThat(resultat.segment(30 november 2026)?.verdi).isEqualTo(MeldepliktVurdering.FørVedtak)
        assertThat(resultat.segment(14 desember 2026)).isNull()
    }

    @Test
    fun `første meldeperiode uten forgjenger i listen regnes som første periode med rett`() {
        val meldeperioder = listOf(Periode(30 november 2026, 13 desember 2026))
        val historikk = listOf(vedtak(1 september 2026, Periode(30 november 2026, 13 desember 2026)))

        val resultat = MeldepliktVedtakshistorikk.meldeperioderBrukerIkkeKunneMeldeSegFor(historikk, meldeperioder)

        assertThat(resultat.segment(30 november 2026)?.verdi)
            .isEqualTo(MeldepliktVurdering.FørsteMeldeperiodeMedRett)
    }

    @Test
    fun `uten vedtakshistorikk blir opprinnelig første meldeperiode brudd på meldeplikt etter revurdering tilbake i tid`() {
        // Karakteriserer oppførselen med toggle av, altså feilen som vedtakshistorikken retter.
        val rettighetsperiode = Periode(16 november 2026, 27 desember 2026)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(14 desember 2026 to JournalpostId("1")),
        )

        assertVurdering(
            vurder(input), rettighetsperiode,
            Forventer(16 november 2026, 29 november 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(30 november 2026, 13 desember 2026, MeldepliktVurdering.IkkeMeldtSeg),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
        )
    }

    @Test
    fun `meldekort etter fristen i en periode bruker ikke kunne melde seg for gir oppfylt hele perioden`() {
        val rettighetsperiode = Periode(16 november 2026, 27 desember 2026)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                10 desember 2026 to JournalpostId("sent"),
                14 desember 2026 to JournalpostId("1"),
            ),
        )
        val historikk = listOf(
            vedtak(1 september 2026, Periode(30 november 2026, 27 desember 2026)),
            vedtak(15 desember 2026, Periode(16 november 2026, 27 desember 2026)),
        )

        assertVurdering(
            vurder(input), rettighetsperiode,
            Forventer(16 november 2026, 29 november 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(30 november 2026, 9 desember 2026, MeldepliktVurdering.IkkeMeldtSeg),
            Forventer(10 desember 2026, 13 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("sent"), 10 desember 2026)),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
        )
        assertVurdering(
            vurder(input.copy(vedtakshistorikk = historikk)), rettighetsperiode,
            Forventer(16 november 2026, 29 november 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(30 november 2026, 13 desember 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
        )
    }

    @Test
    fun `meldeplikten gjelder igjen fra første meldeperiode som starter etter gjeninnvilgelsen`() {
        val rettighetsperiode = Periode(16 november 2026, 16 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                14 desember 2026 to JournalpostId("1"),
                28 desember 2026 to JournalpostId("2"),
                11 januar 2027 to JournalpostId("3"),
            ),
        ).copy(vedtakshistorikk = historikkMedOpphørOgGjeninnvilgelse())

        assertVurdering(
            vurder(input), rettighetsperiode,
            Forventer(16 november 2026, 13 desember 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 28 desember 2026)),
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 11 januar 2027)),
            // Vedtaket 20. april ble fattet etter at perioden 19. april startet, så den perioden er også før vedtak.
            Forventer(25 januar 2027, 2 mai 2027, MeldepliktVurdering.FørVedtak),
            Forventer(3 mai 2027, 16 mai 2027, MeldepliktVurdering.IkkeMeldtSeg),
        )
    }

    @Test
    fun `eksplisitt fritak beholder status fritak i perioder bruker ikke kunne melde seg for`() {
        val rettighetsperiode = Periode(16 november 2026, 16 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                14 desember 2026 to JournalpostId("1"),
                28 desember 2026 to JournalpostId("2"),
                11 januar 2027 to JournalpostId("3"),
            ),
            meldepliktGrunnlag = MeldepliktGrunnlag(
                listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = 25 januar 2027,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        opprettetTid = (20 april 2027).atStartOfDay(),
                        vurdertIBehandling = BehandlingId(1),
                    )
                )
            ),
        ).copy(vedtakshistorikk = historikkMedOpphørOgGjeninnvilgelse())

        assertVurdering(
            vurder(input), rettighetsperiode,
            Forventer(16 november 2026, 13 desember 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 28 desember 2026)),
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 11 januar 2027)),
            Forventer(25 januar 2027, 16 mai 2027, MeldepliktVurdering.Fritak),
        )
    }

    @Test
    fun `periode uten rett beholder status uten rett selv om bruker ikke kunne melde seg`() {
        // Opphøret er ikke omgjort: ingen rett etter 20. januar.
        val rettighetsperiode = Periode(16 november 2026, 7 februar 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                14 desember 2026 to JournalpostId("1"),
                28 desember 2026 to JournalpostId("2"),
                11 januar 2027 to JournalpostId("3"),
            ),
        ).copy(vedtakshistorikk = historikkMedOpphørOgGjeninnvilgelse().take(3))

        val vurdertTidslinje = vurder(
            input,
            tidslinjeOf(
                Periode(16 november 2026, 20 januar 2027) to Vurdering(fårAapEtter = BISTANDSBEHOV),
                Periode(21 januar 2027, 7 februar 2027) to Vurdering(fårAapEtter = null),
            )
        )

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(16 november 2026, 13 desember 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 28 desember 2026)),
            // Meldt seg gjelder hele meldeperioden, også dagene etter opphøret.
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 11 januar 2027)),
            Forventer(25 januar 2027, 7 februar 2027, MeldepliktVurdering.UtenRett),
        )
    }

    @Test
    fun `siste vedtak fattet samme dag gjelder`() {
        val meldeperioder = listOf(Periode(30 november 2026, 13 desember 2026))
        val historikk = listOf(
            VedtakMedRett((1 september 2026).atTime(14, 0), listOf(Periode(30 november 2026, 13 desember 2026))),
            VedtakMedRett((1 september 2026).atTime(8, 0), listOf(Periode(16 november 2026, 13 desember 2026))),
        )

        val resultat = MeldepliktVedtakshistorikk.meldeperioderBrukerIkkeKunneMeldeSegFor(historikk, meldeperioder)

        assertThat(resultat.segment(30 november 2026)?.verdi)
            .isEqualTo(MeldepliktVurdering.FørsteMeldeperiodeMedRett)
    }

    @Test
    fun `vedtakshistorikk gjør aldri en dag med oppfylt meldeplikt til ikke oppfylt`() {
        val random = Random(20261210)
        val rettighetsperiode = Periode(16 november 2026, 16 mai 2027)
        val meldeperioder = MeldeperiodeUtleder.utledMeldeperiode(null, rettighetsperiode)
        fun tilfeldigDato() = rettighetsperiode.fom.plusDays(random.nextLong(-90, 200))
        var antallMedEndring = 0

        repeat(300) { iterasjon ->
            val vurderinger = Tidslinje(
                meldeperioder.map {
                    Segment(it, Vurdering(fårAapEtter = if (random.nextInt(4) == 0) null else BISTANDSBEHOV))
                }
            ).begrensetTil(rettighetsperiode)
            val historikk = List(random.nextInt(0, 5)) {
                VedtakMedRett(tilfeldigDato().atTime(12, 0), meldeperioder.filter { random.nextBoolean() })
            }
            val input = tomUnderveisInput(
                rettighetsperiode = rettighetsperiode,
                vedtaksdatoFørstegangsbehandling = if (random.nextBoolean()) tilfeldigDato() else null,
                innsendingsTidspunkt = meldeperioder
                    .filter { random.nextBoolean() }
                    .associate { it.fom.plusDays(random.nextLong(0, 14)) to JournalpostId("$iterasjon-${it.fom}") },
            )

            val uten = vurder(input, vurderinger)
            val med = vurder(input.copy(vedtakshistorikk = historikk), vurderinger)

            val strengere = uten.kombiner(
                med,
                JoinStyle.INNER_JOIN { periode, u, m ->
                    val utenUtfall = u.verdi.meldepliktVurdering?.utfall
                    val medUtfall = m.verdi.meldepliktVurdering?.utfall
                    if (utenUtfall == Utfall.OPPFYLT && medUtfall != Utfall.OPPFYLT) Segment(periode, true) else null
                }
            )
            assertThat(strengere.segmenter())
                .`as`("iterasjon $iterasjon, historikk $historikk")
                .isEmpty()

            if (uten.segmenter().map { it.verdi.meldepliktVurdering } != med.segmenter().map { it.verdi.meldepliktVurdering }) {
                antallMedEndring++
            }
        }

        assertThat(antallMedEndring).`as`("testen skal treffe tilfeller der historikken gjør en forskjell").isPositive()
    }

    @Test
    fun `stans over flere meldeperioder krever ikke meldeplikt før perioden etter gjeninnvilgelsen`() {
        // Stans fra 21. januar. 20. april innvilges det igjen med virkning fra 1. mars.
        val rettighetsperiode = Periode(16 november 2026, 30 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                14 desember 2026 to JournalpostId("1"),
                28 desember 2026 to JournalpostId("2"),
                11 januar 2027 to JournalpostId("3"),
                3 mai 2027 to JournalpostId("4"),
            ),
        ).copy(
            vedtakshistorikk = listOf(
                vedtak(1 september 2026, Periode(30 november 2026, 30 mai 2027)),
                vedtak(20 januar 2027, Periode(30 november 2026, 20 januar 2027)),
                // Automatisk behandling (f.eks. G-regulering) uten endring i rett.
                vedtak(1 februar 2027, Periode(30 november 2026, 20 januar 2027)),
                vedtak(
                    20 april 2027,
                    Periode(30 november 2026, 20 januar 2027),
                    Periode(1 mars 2027, 30 mai 2027)
                ),
            )
        )

        val vurdertTidslinje = vurder(
            input,
            tidslinjeOf(
                Periode(16 november 2026, 29 november 2026) to Vurdering(fårAapEtter = null),
                Periode(30 november 2026, 20 januar 2027) to Vurdering(fårAapEtter = BISTANDSBEHOV),
                Periode(21 januar 2027, 28 februar 2027) to Vurdering(fårAapEtter = null),
                Periode(1 mars 2027, 30 mai 2027) to Vurdering(fårAapEtter = BISTANDSBEHOV),
            )
        )

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(16 november 2026, 29 november 2026, MeldepliktVurdering.UtenRett),
            Forventer(30 november 2026, 13 desember 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 28 desember 2026)),
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("3"), 11 januar 2027)),
            // Meldeperioden 22. februar starter uten rett og regnes som uten rett i sin helhet.
            Forventer(25 januar 2027, 7 mars 2027, MeldepliktVurdering.UtenRett),
            // Rett fra 1. mars, men vedtaket ble fattet 20. april: ingen meldeplikt før 3. mai.
            Forventer(8 mars 2027, 2 mai 2027, MeldepliktVurdering.FørVedtak),
            Forventer(3 mai 2027, 16 mai 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("4"), 3 mai 2027)),
            Forventer(17 mai 2027, 30 mai 2027, MeldepliktVurdering.IkkeMeldtSeg),
        )
    }

    @Test
    fun `brudd på meldeplikten består når stans tilbake i tid senere oppheves av ny innvilgelse`() {
        // Bruker kunne melde seg fra 28. desember, men gjorde det ikke. 20. januar stanses AAP fra 28. desember.
        // 20. april innvilges det igjen med virkning fra 28. desember, og neste meldekort kommer 3. mai.
        val rettighetsperiode = Periode(30 november 2026, 30 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                14 desember 2026 to JournalpostId("1"),
                3 mai 2027 to JournalpostId("2"),
            ),
        ).copy(
            vedtakshistorikk = listOf(
                vedtak(1 september 2026, Periode(30 november 2026, 30 mai 2027)),
                vedtak(20 januar 2027, Periode(30 november 2026, 27 desember 2026)),
                vedtak(20 april 2027, Periode(30 november 2026, 30 mai 2027)),
            )
        )

        assertVurdering(
            vurder(input), rettighetsperiode,
            Forventer(30 november 2026, 13 desember 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 14 desember 2026)),
            // Vedtaket som gjaldt da periodene startet, ga rett: bruker kunne melde seg.
            Forventer(28 desember 2026, 24 januar 2027, MeldepliktVurdering.IkkeMeldtSeg),
            // Stansen var gjeldende vedtak da disse periodene startet.
            Forventer(25 januar 2027, 2 mai 2027, MeldepliktVurdering.FørVedtak),
            Forventer(3 mai 2027, 16 mai 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 3 mai 2027)),
            Forventer(17 mai 2027, 30 mai 2027, MeldepliktVurdering.IkkeMeldtSeg),
        )
    }

    @Test
    fun `stans etter meldefristen og gjeninnvilgelse etter meldeperioden gir ikke meldt seg`() {
        // Meldeperioden starter 30. november med frist 7. desember. Bruker melder seg ikke.
        // 9. desember stanses AAP fra 30. november. 14. desember (i dag) innvilges det igjen fra 30. november.
        val rettighetsperiode = Periode(16 november 2026, 10 januar 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
        ).copy(
            vedtakshistorikk = listOf(
                vedtak(1 september 2026, rettighetsperiode),
                vedtak(13 desember 2026, Periode(16 november 2026, 29 november 2026)),
            ),
            antattVedtaksdato = 14 desember 2026,
        )

        assertVurdering(
            vurder(input), rettighetsperiode,
            Forventer(16 november 2026, 29 november 2026, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            // Vedtaket som gjaldt da perioden startet, ga rett, og fristen gikk ut før stansen.
            Forventer(30 november 2026, 13 desember 2026, MeldepliktVurdering.IkkeMeldtSeg),
            // Stansen gjaldt da perioden startet. Vedtak fattet samme dag som perioden starter, regnes ikke med.
            Forventer(14 desember 2026, 27 desember 2026, MeldepliktVurdering.FørVedtak),
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.IkkeMeldtSeg),
        )
    }

    @Test
    fun `gjeninnvilgelse uten tilbakevirkning gir fritak i første meldeperiode med rett`() {
        // Stans fra 21. januar. 20. april innvilges det igjen fra 3. mai.
        val rettighetsperiode = Periode(28 desember 2026, 30 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(11 januar 2027 to JournalpostId("1")),
        ).copy(
            vedtakshistorikk = listOf(
                vedtak(1 september 2026, Periode(28 desember 2026, 30 mai 2027)),
                vedtak(20 januar 2027, Periode(28 desember 2026, 20 januar 2027)),
                vedtak(20 april 2027, Periode(28 desember 2026, 20 januar 2027), Periode(3 mai 2027, 30 mai 2027)),
            )
        )

        val vurdertTidslinje = vurder(
            input,
            tidslinjeOf(
                Periode(28 desember 2026, 20 januar 2027) to Vurdering(fårAapEtter = BISTANDSBEHOV),
                Periode(21 januar 2027, 2 mai 2027) to Vurdering(fårAapEtter = null),
                Periode(3 mai 2027, 30 mai 2027) to Vurdering(fårAapEtter = BISTANDSBEHOV),
            )
        )

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 11 januar 2027)),
            Forventer(25 januar 2027, 2 mai 2027, MeldepliktVurdering.UtenRett),
            Forventer(3 mai 2027, 16 mai 2027, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(17 mai 2027, 30 mai 2027, MeldepliktVurdering.IkkeMeldtSeg),
        )
    }

    @Test
    fun `gjeninnvilgelse under behandling styrer meldeplikten for meldeperioder som starter etter i dag`() {
        // Stans vedtatt 20. januar. Gjeninnvilgelsen med virkning fra 21. januar behandles 20. april, før vedtak.
        val rettighetsperiode = Periode(28 desember 2026, 30 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(11 januar 2027 to JournalpostId("1")),
        ).copy(
            vedtakshistorikk = listOf(
                vedtak(1 september 2026, Periode(28 desember 2026, 30 mai 2027)),
                vedtak(20 januar 2027, Periode(28 desember 2026, 20 januar 2027)),
            ),
            antattVedtaksdato = 20 april 2027,
        )

        assertVurdering(
            vurder(input), rettighetsperiode,
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 11 januar 2027)),
            Forventer(25 januar 2027, 2 mai 2027, MeldepliktVurdering.FørVedtak),
            Forventer(3 mai 2027, 30 mai 2027, MeldepliktVurdering.IkkeMeldtSeg),
        )
    }

    @Test
    fun `uten antatt vedtaksdato blir meldeperioder etter i dag stående som før vedtak`() {
        // Karakteriserer feilen som antattVedtaksdato retter.
        val rettighetsperiode = Periode(28 desember 2026, 30 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(11 januar 2027 to JournalpostId("1")),
        ).copy(
            vedtakshistorikk = listOf(
                vedtak(1 september 2026, Periode(28 desember 2026, 30 mai 2027)),
                vedtak(20 januar 2027, Periode(28 desember 2026, 20 januar 2027)),
            ),
        )

        assertVurdering(
            vurder(input), rettighetsperiode,
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 11 januar 2027)),
            Forventer(25 januar 2027, 30 mai 2027, MeldepliktVurdering.FørVedtak),
        )
    }

    @Test
    fun `stans under behandling gir uten rett etter stansdato og påvirker ikke perioder som er startet`() {
        val rettighetsperiode = Periode(28 desember 2026, 30 mai 2027)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(
                11 januar 2027 to JournalpostId("1"),
                25 januar 2027 to JournalpostId("2"),
            ),
        ).copy(
            vedtakshistorikk = listOf(vedtak(1 september 2026, Periode(28 desember 2026, 30 mai 2027))),
            antattVedtaksdato = 3 februar 2027,
        )

        val vurdertTidslinje = vurder(
            input,
            tidslinjeOf(
                Periode(28 desember 2026, 7 februar 2027) to Vurdering(fårAapEtter = BISTANDSBEHOV),
                Periode(8 februar 2027, 30 mai 2027) to Vurdering(fårAapEtter = null),
            )
        )

        assertVurdering(
            vurdertTidslinje, rettighetsperiode,
            Forventer(28 desember 2026, 10 januar 2027, MeldepliktVurdering.FørsteMeldeperiodeMedRett),
            Forventer(11 januar 2027, 24 januar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("1"), 11 januar 2027)),
            Forventer(25 januar 2027, 7 februar 2027, MeldepliktVurdering.MeldtSeg(JournalpostId("2"), 25 januar 2027)),
            Forventer(8 februar 2027, 30 mai 2027, MeldepliktVurdering.UtenRett),
        )
    }

    private fun historikkMedOpphørOgGjeninnvilgelse() = listOf(
        vedtak(1 september 2026, Periode(30 november 2026, 16 mai 2027)),
        vedtak(15 desember 2026, Periode(16 november 2026, 16 mai 2027)),
        vedtak(20 januar 2027, Periode(16 november 2026, 20 januar 2027)),
        vedtak(20 april 2027, Periode(16 november 2026, 16 mai 2027)),
    )

    private fun vedtak(vedtaksdato: LocalDate, vararg perioderMedRett: Periode) =
        VedtakMedRett(vedtaksdato.atTime(12, 0), perioderMedRett.toList())

    private fun vurder(
        input: UnderveisInput,
        vurderinger: Tidslinje<Vurdering> = Tidslinje(
            input.periodeForVurdering,
            Vurdering(fårAapEtter = BISTANDSBEHOV)
        ),
    ): Tidslinje<Vurdering> {
        return MeldepliktRegel()
            .vurder(input, UtledMeldeperiodeRegel().vurder(input, vurderinger))
    }

    private fun assertVurdering(
        vurdertTidslinje: Tidslinje<Vurdering>,
        rettighetsperiode: Periode,
        vararg forventedeVurderinger: Forventer,
    ) {
        val forventetTidslinje = forventedeVurderinger
            .map { Segment(Periode(it.fom, it.tom), it) }
            .let { Tidslinje(it) }

        assertThat(vurdertTidslinje.erSammenhengende()).isTrue()
        assertThat(vurdertTidslinje.helePerioden()).isEqualTo(rettighetsperiode)
        assertThat(forventetTidslinje.helePerioden()).isEqualTo(rettighetsperiode)
            .`as`("Skal asserte på hele perioden.")

        vurdertTidslinje.kombiner<_, Nothing>(
            forventetTidslinje,
            JoinStyle.RIGHT_JOIN { periode, vurdering, forventet ->
                assertThat(vurdering?.verdi?.meldepliktVurdering)
                    .`as`("for periode $periode")
                    .isEqualTo(forventet.verdi.vurdering)
                null
            })
    }
}