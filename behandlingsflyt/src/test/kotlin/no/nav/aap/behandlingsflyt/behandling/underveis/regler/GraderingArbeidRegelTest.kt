package no.nav.aap.behandlingsflyt.behandling.underveis.regler

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.arbeid.ArbeidIPeriode
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.arbeid.Meldekort
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneVurdering
import no.nav.aap.meldeplikt.Fritaksvurdering
import no.nav.aap.meldeplikt.MeldepliktGrunnlag
import no.nav.aap.behandlingsflyt.help.assertTidslinjeEquals
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`0_PROSENT`
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`50_PROSENT`
import no.nav.aap.komponenter.verdityper.TimerArbeid
import no.nav.aap.meldeplikt.UtledMeldeperiodeRegel
import no.nav.aap.meldeplikt.aktiveHelligdagsunntakForFritaksutbetalingDatoer
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

class GraderingArbeidRegelTest {
    @Test
    fun `Hvis timer arbeidet er lavere enn fastsatt arbeidsevne, blir fastsatt arbeidsevne brukt i utregning av gradering`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = `50_PROSENT`,
            opptrapping = false,
            timerArbeidet = List(9) { 1.0 } + List(5) { 0.0 }, // 9 timer

            forventetAndelArbeid = Prosent(12),
            forventetGradering = `50_PROSENT`,
        )
    }

    @Test
    fun `Tom mengde timer arbeidet skal ikke overskrive leverte timer arbeidet`() {
        val rettighetsperiode = Periode(1 januar 2024, 1 januar 2025)
        val meldekortperiode = Periode(rettighetsperiode.fom, rettighetsperiode.fom.plusDays(13))

        val dagsperioder =
            (meldekortperiode.fom.dayOfMonth..meldekortperiode.tom.dayOfMonth).map { Periode(it januar 2024, it januar 2024) }

        val arbeidetPerDag = dagsperioder.map {
            ArbeidIPeriode(
                periode = it,
                TimerArbeid(antallTimer = BigDecimal(1))
            )
        }.toSet()

        val forventetGradering = Tidslinje(dagsperioder.map { Segment(it, Prosent(70)) })
        val forventetAndelArbeid = Tidslinje(dagsperioder.map { Segment(it, Prosent(19)) })
        
        val input = underveisInput(
            rettighetsperiode = rettighetsperiode,
            fastsattArbeidsevne = Prosent.`30_PROSENT`,
            opptrappingPerioder = emptyList(),
            meldekort = listOf(
                Meldekort(
                    journalpostId = JournalpostId(1010.toString()),
                    timerArbeidPerPeriode = arbeidetPerDag,
                    mottattTidspunkt = (1 januar 2024).atStartOfDay(),
                    opprettetTidspunkt = (1 januar 2024).atStartOfDay()
                ),
                Meldekort(
                    journalpostId = JournalpostId(1011.toString()),
                    timerArbeidPerPeriode = emptySet(),
                    mottattTidspunkt = (2 januar 2024).atStartOfDay(),
                    opprettetTidspunkt = (1 januar 2024).atStartOfDay()
                )
            )
        )
        val vurdering = vurder(input)

        assertTidslinjeEquals(
            vurdering.map { it.arbeidsgradering().gradering }.begrensetTil(meldekortperiode),
            forventetGradering,
            "forventet gradering arbeid",
        )

        assertTidslinjeEquals(
            vurdering.map { it.arbeidsgradering().andelArbeid }.begrensetTil(meldekortperiode),
            forventetAndelArbeid,
            "forventet andel arbeid",
        )
    }

    @Test
    fun `Hvis fastsatt arbeidsevne er lavere enn timer arbeidet, blir timer arbeidet brukt i utregning av gradering`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = Prosent.`30_PROSENT`,
            opptrapping = false,
            timerArbeidet = listOf(10.0, 10.0, 10.0, 7.5) + List(10) { 0.0 }, // 37.5 timer

            forventetGradering = `50_PROSENT`,
            forventetAndelArbeid = `50_PROSENT`,
        )
    }

    @Test
    fun `Kan jobbe opp til 60 prosent uten arbeidsopptrapping`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = null,
            opptrapping = false,
            timerArbeidet = List(4) { 10.0 } + listOf(5.0) + List(9) { 0.0 }, /* 45 timer */

            forventetGradering = Prosent(40),
            forventetAndelArbeid = Prosent(60),
        )
    }

    @Test
    fun `Kan jobbe opp til 80 prosent med arbeidsopptrapping`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = null,
            opptrapping = true,
            timerArbeidet = List(6) { 10.0 } + List(8) { 0.0 }, /* 60 timer */
            forventetGradering = Prosent(20),
            forventetAndelArbeid = Prosent(80),
        )
    }

    @Test
    fun `Kan ikke jobbe minste inkrement (0,5 timer) over 60 prosent uten arbeidsopptrapping`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = null,
            opptrapping = false,
            timerArbeidet = List(4) { 10.0 } + listOf(5.5) + List(9) { 0.0 }, // 45.5 timer
            forventetGradering = Prosent(0),
            forventetAndelArbeid = Prosent(61),
        )
    }

    @Test
    fun `Kan ikke jobbe minste inkrement (0,5 timer) over 80 prosent med arbeidsopptrapping`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = null,
            opptrapping = true,
            timerArbeidet = List(6) { 10.0 } + listOf(0.5) + List(7) { 0.0 }, // 60.5 timer
            forventetGradering = Prosent(0),
            forventetAndelArbeid = Prosent(81),
        )
    }

    @Test
    fun `Kan ikke jobbe over 60 prosent uten arbeidsopptrapping`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = null,
            opptrapping = false,
            timerArbeidet = List(4) { 10.0 } + listOf(6.5) + List(9) { 0.0 }, // 46.5 timer
            forventetGradering = Prosent(0),
            forventetAndelArbeid = Prosent(62),
        )
    }

    @Test
    fun `Kan ikke jobbe over 80 prosent hvis det foreligger arbeidsopptrapping i perioden`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = null,
            opptrapping = true,
            timerArbeidet = List(6) { 10.0 } + listOf(1.5) + List(7) { 0.0 }, // 61.5 timer
            forventetGradering = Prosent(0),
            forventetAndelArbeid = Prosent(82),
        )
    }

    @Test
    fun `Hvis det ikke er registrert arbeidsevne brukes timer arbeidet i utregning av gradering`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = null,
            opptrapping = false,
            timerArbeidet = listOf(10.0, 10.0, 10.0, 7.5) + List(10) { 0.0 }, // 37.5 timer
            forventetGradering = Prosent(50),
            forventetAndelArbeid = Prosent(50),
        )
    }

    @Test
    fun `Jobber over 100 prosent`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = null,
            opptrapping = false,
            timerArbeidet = List(14) { 8.0 }, // 112 timer
            forventetGradering = Prosent(0),
            forventetAndelArbeid = Prosent(100), /* skulle prosenten gått > 100? */
        )
    }

    @Test
    fun `Hvis det ikke er registrert timer arbeidet blir graderingen 0 prosent`() {
        assertMeldekortutregning(
            fastsattArbeidsevne = Prosent.`30_PROSENT`,
            opptrapping = false,
            godtaTimerMangler = true,
            timerArbeidet = listOf(),
            forventetGradering = Prosent(0),
            forventetAndelArbeid = Prosent(0), /* litt tilfeldig om man bruker 0, null eller 100 egentlig. */
        )
    }

    @Test
    fun `Setter grenseverdi når det er opptrappingsperiode`() {
        val rettighetsperiode = Periode(LocalDate.parse("2024-10-31"), LocalDate.parse("2025-10-31"))
        val periode = Periode(rettighetsperiode.fom, rettighetsperiode.fom.plusDays(13))
        val input = underveisInput(
            rettighetsperiode = rettighetsperiode,
            fastsattArbeidsevne = null,
            opptrappingPerioder = listOf(periode),
            meldekort = meldekort(periode.fom to List(6) { 10.0 } + List(8) { 0.0 })
        )
        val vurdering = vurder(input)

        assertEquals(
            Prosent(80),
            vurdering.segment(rettighetsperiode.fom)?.verdi?.grenseverdi()
        )
    }

    @Test
    fun `Arbeidsevnevurdering fører ikke til vurdering utenfor rettighetsperioden`() {
        val fom = LocalDate.parse("2025-11-24")
        val rettighetsperiode = Periode(fom, LocalDate.parse("2026-11-23"))
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            arbeidsevneGrunnlag = ArbeidsevneGrunnlag(
                listOf(
                    ArbeidsevneVurdering(
                        begrunnelse = "",
                        arbeidsevne = `50_PROSENT`,
                        fom = fom.minusDays(1), /* viktig at vi tester vurderinger fra før rettighetsperioden */
                        tom = null,
                        vurdertIBehandling = BehandlingId(1),
                        opprettetTid = LocalDateTime.now(),
                        Bruker("vurdertAv")
                    )
                )
            )
        )
        val vurdering = vurder(input)

        assertTrue(rettighetsperiode.inneholder(vurdering.helePerioden()))
    }

    @Test
    fun `Jobber over flere meldeperioder`() {
        val rettighetsperiode = Periode(LocalDate.parse("2022-10-31"), LocalDate.parse("2023-10-31"))
        val meldeperiode1 = Periode(rettighetsperiode.fom, rettighetsperiode.fom.plusDays(13))
        val meldeperiode2 = Periode(meldeperiode1.tom.plusDays(1), meldeperiode1.tom.plusDays(14))
        val input = underveisInput(
            rettighetsperiode = rettighetsperiode,
            fastsattArbeidsevne = Prosent.`30_PROSENT`,
            meldekort = meldekort(
                meldeperiode1.fom to List(14) { 0.0 },
                meldeperiode2.fom to listOf(10.0, 10.0, 10.0, 7.5) + List(10) { 0.0 }, // 37.5 timer
            )
        )
        val vurdering = vurder(input)

        assertEquals(Prosent.`70_PROSENT`, vurdering.segment(meldeperiode1.fom)?.verdi?.arbeidsgradering()?.gradering)
        assertEquals(`50_PROSENT`, vurdering.segment(meldeperiode2.fom)?.verdi?.arbeidsgradering()?.gradering)
    }

    @Test
    fun `meldekort som overlapper blir prioritert fra tidligst til nyligst innsendt`() {
        val rettighetsperiode = Periode(LocalDate.parse("2022-10-31"), LocalDate.parse("2023-10-31"))
        val meldeperiode1 = Periode(rettighetsperiode.fom, rettighetsperiode.fom.plusDays(13))
        val meldeperiode2 = Periode(meldeperiode1.tom.plusDays(1), meldeperiode1.tom.plusDays(14))
        val input = underveisInput(
            rettighetsperiode = rettighetsperiode,
            fastsattArbeidsevne = Prosent.`30_PROSENT`,
            meldekort = meldekort(
                meldeperiode1.fom to List(17) { 0.0 },
                meldeperiode2.fom to listOf(10.0, 10.0, 10.0, 7.5) + List(10) { 0.0 }, // 37.5
            )
        )
        val vurdering = vurder(input)

        assertEquals(Prosent.`70_PROSENT`, vurdering.segment(meldeperiode1.fom)?.verdi?.arbeidsgradering()?.gradering)
        assertEquals(`50_PROSENT`, vurdering.segment(meldeperiode2.fom)?.verdi?.arbeidsgradering()?.gradering)
    }

    @Test
    fun `korrigering av meldekort på samme dag`() {
        val rettighetsperiode = Periode(LocalDate.parse("2022-10-31"), LocalDate.parse("2023-10-31"))
        val meldeperiode1 = Periode(rettighetsperiode.fom, rettighetsperiode.fom.plusDays(13))
        val meldeperiode2 = Periode(meldeperiode1.tom.plusDays(1), meldeperiode1.tom.plusDays(14))
        val allemeldekort = meldekort(
            meldeperiode1.fom to List(14) { 0.0 },
            meldeperiode2.fom to listOf(3.0) + List(13) { 0.0 },
            meldeperiode1.fom to List(13) { 0.0 } + listOf(3.0),
            meldeperiode2.fom to List(13) { 0.0 } + listOf(5.0),
        )
        val input = underveisInput(
            rettighetsperiode = rettighetsperiode,
            fastsattArbeidsevne = Prosent.`30_PROSENT`,
            meldekort = allemeldekort
        ).copy(innsendingsTidspunkt = allemeldekort.associate { it.mottattTidspunkt.toLocalDate() to it.journalpostId })
        val vurdering = vurder(input)

        assertEquals(Prosent.`70_PROSENT`, vurdering.segment(meldeperiode1.fom)?.verdi?.arbeidsgradering()?.gradering)
        assertEquals(Prosent.`70_PROSENT`, vurdering.segment(meldeperiode2.fom)?.verdi?.arbeidsgradering()?.gradering)
    }

    @Test
    fun `Fritak for meldeperiode som er passert skal gi null timer med opplysningstidspunkt satt, fritak som kommer senere skal ikke ha satt opplysninger mottatt tidspunkt`() {
        // Fast dato uten helligdagsunntak i nærheten, så testen er uavhengig av kjøredato
        val dagensDato = 20 januar 2026
        val rettighetsperiode = Periode(5 januar 2026, (5 januar 2026).plusDays(55))
        val input = underveisInput(
            rettighetsperiode = rettighetsperiode,
            fastsattArbeidsevne = `0_PROSENT`,
            meldekort = emptyList(),
            fritaksvurderinger =
                listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = rettighetsperiode.fom,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        vurdertIBehandling = BehandlingId(1),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                    )
                )
        )
        val vurdering = vurder(input, GraderingArbeidRegel(dagensDato = { dagensDato }))

        vurdering.segmenter().forEach {
            if (dagensDato >= it.tom().plusDays(1)) {
                assertThat(it.verdi.arbeidsgradering().opplysningerMottatt).isNotNull
            } else {
                assertThat(it.verdi.arbeidsgradering().opplysningerMottatt).isNull()
            }
        }
        assertEquals(
            Prosent.`100_PROSENT`,
            vurdering.segment(rettighetsperiode.fom)?.verdi?.arbeidsgradering()?.gradering
        )
    }

    /** Eksempel 1 fra slack:
     * https://nav-it.slack.com/archives/C08RRLQBXC6/p1764769347860619?thread_ts=1764583707.537469&cid=C08RRLQBXC6
     **/
    @Test
    fun `opptrapping midt i meldeperiode, eksempel 1`() {
        assertMeldekortutregning(
            opptrapping = false,
            timerArbeidet = listOf(
                11.0, 11.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                10.0, 10.0, 10.0, 0.0, 0.0, 0.0, 0.0,
            ),
            forventetGradering = Prosent(0),
            forventetAndelArbeid = Prosent(69),
        )

        assertMeldekortutregning(
            opptrapping = List(7) { false } + List(7) { true },
            timerArbeidet = listOf(
                11.0, 11.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                10.0, 10.0, 10.0, 0.0, 0.0, 0.0, 0.0,
            ),
            forventetGradering = List(7) { Prosent(41) } + List(7) { Prosent(20) },
            forventetAndelArbeid = List(7) { Prosent(59) } + List(7) { Prosent(80) },
        )
    }

    /** Eksempel 2 fra slack:
     * https://nav-it.slack.com/archives/C08RRLQBXC6/p1764769347860619?thread_ts=1764583707.537469&cid=C08RRLQBXC6
     **/
    @Test
    fun `opptrapping midt i meldeperiode, eksempel 2`() {
        assertMeldekortutregning(
            opptrapping = false,
            timerArbeidet = listOf(
                4.5, 4.5, 4.5, 4.5, 4.5, 0.0, 0.0,
                4.5, 6.0, 6.0, 6.0, 6.0, 0.0, 0.0,
            ),
            forventetGradering = Prosent(0),
            forventetAndelArbeid = Prosent(68),
        )
        assertMeldekortutregning(
            opptrapping = List(8) { false } + List(6) { true },
            timerArbeidet = listOf(
                4.5, 4.5, 4.5, 4.5, 4.5, 0.0, 0.0,
                4.5, 6.0, 6.0, 6.0, 6.0, 0.0, 0.0,
            ),
            forventetGradering = List(8) { Prosent(40) } + List(6) { Prosent(20) },
            forventetAndelArbeid = List(8) { Prosent(60) } + List(6) { Prosent(80) },
        )
    }

    private fun underveisInput(
        rettighetsperiode: Periode,
        fastsattArbeidsevne: Prosent?,
        meldekort: List<Meldekort>,
        fritaksvurderinger: List<Fritaksvurdering> = emptyList(),
        opptrappingPerioder: List<Periode> = emptyList()
    ) = tomUnderveisInput(
        innsendingsTidspunkt = meldekort.associate { it.mottattTidspunkt.toLocalDate() to it.journalpostId },
        rettighetsperiode = rettighetsperiode,
        meldekort = meldekort,
        meldepliktGrunnlag = MeldepliktGrunnlag(vurderinger = fritaksvurderinger),
        opptrappingPerioder = opptrappingPerioder,
        arbeidsevneGrunnlag = ArbeidsevneGrunnlag(
            listOfNotNull(fastsattArbeidsevne?.let {
                ArbeidsevneVurdering(
                    begrunnelse = "",
                    arbeidsevne = it,
                    fom = rettighetsperiode.fom,
                    tom = null,
                    vurdertIBehandling = BehandlingId(1),
                    opprettetTid = LocalDateTime.now(),
                    Bruker("vurdertAv")
                )
            })
        )
    )

    private fun meldekort(vararg datoOgTimer: Pair<LocalDate, List<Double>>): List<Meldekort> {
        return datoOgTimer.mapIndexed { i, (førsteDag, timerArbeidet) ->
            Meldekort(
                journalpostId = JournalpostId(i.toString()),
                timerArbeidPerPeriode =
                    timerArbeidet.mapIndexed { j, timer ->
                        val dato = førsteDag.plusDays(j.toLong())
                        ArbeidIPeriode(
                            periode = Periode(dato, dato),
                            timerArbeid = TimerArbeid(BigDecimal(timer))
                        )
                    }.toSet(),
                mottattTidspunkt = LocalDateTime.now().plusMinutes(i.toLong()),
                opprettetTidspunkt = LocalDateTime.now().plusMinutes(i.toLong())
            )
        }
    }

    @Test
    fun `Fritak gir null timer og opplysninger mottatt allerede når helligdagsunntaket for utbetalingsdato ligger i meldeperioden og er passert, selv om meldeperioden ikke er over`() {
        val fom = 5 januar 2026
        val førsteMeldeperiode = Periode(fom, fom.plusDays(13))
        val utbetalingsdato = førsteMeldeperiode.tom.plusDays(3)
        // Unntaket flytter utbetalingen til siste dag i meldeperioden, altså før meldeperioden er over
        val unntaksdatoIMeldeperiode = førsteMeldeperiode.tom.minusDays(1)
        val rettighetsperiode = Periode(fom, fom.plusDays(27))
        val input = underveisInput(
            rettighetsperiode = rettighetsperiode,
            fastsattArbeidsevne = `0_PROSENT`,
            meldekort = emptyList(),
            fritaksvurderinger = listOf(
                Fritaksvurdering(
                    harFritak = true,
                    fom = fom,
                    begrunnelse = "kan ikke",
                    vurdertAv = Bruker("saksbehandler"),
                    vurdertIBehandling = BehandlingId(1),
                    opprettetTid = fom.atStartOfDay(),
                )
            )
        )

        val vurdering = vurder(
            input,
            GraderingArbeidRegel(
                dagensDato = { unntaksdatoIMeldeperiode },
                helligdagsunntakForFritaksutbetaling = mapOf(utbetalingsdato to unntaksdatoIMeldeperiode)
            )
        )

        assertThat(vurdering.segment(fom)?.verdi?.arbeidsgradering()?.opplysningerMottatt).isEqualTo(unntaksdatoIMeldeperiode)
        assertThat(vurdering.segment(fom)?.verdi?.arbeidsgradering()?.totaltAntallTimer).isEqualTo(TimerArbeid(BigDecimal.ZERO))
        // sjekker at hele meldeperioden tolkes om opplysninger mottatt og settes til 0 timer arbeidet
        assertThat(vurdering.segment(unntaksdatoIMeldeperiode.plusDays(1))?.verdi?.arbeidsgradering()?.opplysningerMottatt).isEqualTo(unntaksdatoIMeldeperiode)
        assertThat(vurdering.segment(unntaksdatoIMeldeperiode.plusDays(1))?.verdi?.arbeidsgradering()?.totaltAntallTimer).isEqualTo(TimerArbeid(BigDecimal.ZERO))
        // sjekker at påfølgende meldeperioden ikke tolkes som om opplysninger er mottatt
        assertThat(vurdering.segment(førsteMeldeperiode.tom.plusDays(1))?.verdi?.arbeidsgradering()?.opplysningerMottatt).isNull()
    }

    @Test
    fun `Alle gjeldende helligdagsunntak for fritaksutbetaling gir opplysninger mottatt på unntaksdato og ikke før`() {
        aktiveHelligdagsunntakForFritaksutbetalingDatoer.forEach { (utbetalingsdato, unntaksdato) ->
            val meldeperiode = Periode(utbetalingsdato.minusDays(16), utbetalingsdato.minusDays(3))
            val rettighetsperiode = Periode(meldeperiode.fom, meldeperiode.fom.plusDays(27))
            val input = underveisInput(
                rettighetsperiode = rettighetsperiode,
                fastsattArbeidsevne = `0_PROSENT`,
                meldekort = emptyList(),
                fritaksvurderinger = listOf(
                    Fritaksvurdering(
                        harFritak = true,
                        fom = rettighetsperiode.fom,
                        begrunnelse = "kan ikke",
                        vurdertAv = Bruker("saksbehandler"),
                        vurdertIBehandling = BehandlingId(1),
                        opprettetTid = rettighetsperiode.fom.atStartOfDay(),
                    )
                )
            )

            val påUnntaksdato = vurder(input, GraderingArbeidRegel(dagensDato = { unntaksdato }))
            assertThat(påUnntaksdato.segment(meldeperiode.fom)?.verdi?.arbeidsgradering()?.opplysningerMottatt)
                .`as`("utbetalingsdato $utbetalingsdato, på unntaksdato $unntaksdato")
                .isEqualTo(unntaksdato)

            // Dagen før unntaksdatoen er meldeperioden fortsatt ikke passert
            if (unntaksdato.minusDays(1) < meldeperiode.tom.plusDays(1)) {
                val førUnntaksdato = vurder(input, GraderingArbeidRegel(dagensDato = { unntaksdato.minusDays(1) }))
                assertThat(førUnntaksdato.segment(meldeperiode.fom)?.verdi?.arbeidsgradering()?.opplysningerMottatt)
                    .`as`("utbetalingsdato $utbetalingsdato, dagen før unntaksdato $unntaksdato")
                    .isNull()
            }
        }
    }

    private fun vurder(input: UnderveisInput, graderingArbeidRegel: GraderingArbeidRegel = GraderingArbeidRegel()): Tidslinje<Vurdering> {
        fun Tidslinje<Vurdering>.kjørRegel(regel: UnderveisRegel): Tidslinje<Vurdering> {
            return regel.vurder(input, this)
        }
        return Tidslinje(input.periodeForVurdering, Vurdering(fårAapEtter = RettighetsType.BISTANDSBEHOV))
            .kjørRegel(UtledMeldeperiodeRegel())
            .kjørRegel(FastsettGrenseverdiArbeidRegel())
            .kjørRegel(graderingArbeidRegel)
    }

    fun assertMeldekortutregning(
        fastsattArbeidsevne: Prosent? = null,
        opptrapping: Boolean = false,
        timerArbeidet: List<Double>,
        forventetGradering: Prosent,
        forventetAndelArbeid: Prosent,
        godtaTimerMangler: Boolean = false,
    ) {
        assertMeldekortutregning(
            fastsattArbeidsevne = fastsattArbeidsevne,
            opptrapping = List(14) { opptrapping },
            timerArbeidet = timerArbeidet,
            forventetGradering = List(14) { forventetGradering },
            forventetAndelArbeid = List(14) { forventetAndelArbeid },
            godtaTimerMangler = godtaTimerMangler,
        )
    }

    fun assertMeldekortutregning(
        fastsattArbeidsevne: Prosent? = null,
        opptrapping: List<Boolean> = List(14) { false },
        timerArbeidet: List<Double>,
        forventetGradering: List<Prosent>,
        forventetAndelArbeid: List<Prosent>,
        godtaTimerMangler: Boolean = false,
    ) {
        if (!godtaTimerMangler) {
            check(timerArbeidet.size == 14) {
                "mangler timer i meldeperioden"
            }
        }
        val fom = LocalDate.parse("2025-11-24")
        fun <T> tilTidslinje(xs: List<T>): Tidslinje<T> =
            Tidslinje(xs.mapIndexed { i, x ->
                val dag = fom.plusDays(i.toLong())
                Segment(Periode(dag, dag), x)
            })

        val rettighetsperiode = Periode(fom, fom.plusDays(13))
        val input = underveisInput(
            rettighetsperiode = rettighetsperiode,
            fastsattArbeidsevne = fastsattArbeidsevne,
            opptrappingPerioder = tilTidslinje(opptrapping)
                .filter { it.verdi }
                .komprimer()
                .perioder()
                .toList(),
            meldekort = meldekort(fom to timerArbeidet)
        )
        val vurdering = vurder(input)

        assertTidslinjeEquals(
            tilTidslinje(forventetGradering),
            vurdering.map { it.arbeidsgradering().gradering },
            "forventet gradering arbeid",
        )

        assertTidslinjeEquals(
            tilTidslinje(forventetAndelArbeid),
            vurdering.map { it.arbeidsgradering().andelArbeid },
            "forventet andel arbeid",
        )
    }
}