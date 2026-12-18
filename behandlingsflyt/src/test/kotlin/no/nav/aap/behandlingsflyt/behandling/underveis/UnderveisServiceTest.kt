package no.nav.aap.behandlingsflyt.behandling.underveis

import no.nav.aap.behandlingsflyt.behandling.rettighetstype.KvoteOk
import no.nav.aap.behandlingsflyt.behandling.rettighetstype.vurderRettighetstypeOgKvoter
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Avslag
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Hverdager
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Kvote
import no.nav.aap.meldeplikt.MeldepliktStatus
import no.nav.aap.meldeplikt.MeldepliktVurdering
import no.nav.aap.meldeplikt.VedtakMedRett
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Oppfylt
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.VarighetVurdering
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.tomUnderveisInput
import no.nav.aap.behandlingsflyt.behandling.vilkår.kvote.OrdinærKvoteFaktagrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.kvote.OrdinærKvoteVilkår
import no.nav.aap.behandlingsflyt.behandling.vilkår.kvote.SykepengeerstatningKvoteFaktagrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.kvote.SykepengeerstatningKvoteVilkår
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.rettighetstype.RettighetstypeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkår
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.help.assertTidslinje
import no.nav.aap.behandlingsflyt.help.genererVilkårsresultat
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.november
import no.nav.aap.behandlingsflyt.test.september
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.verdityper.dokument.JournalpostId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class UnderveisServiceTest {
    private val kvoter = tomKvoter

    @Test
    fun `setter meldedato til første innsending i meldeperioden`() {
        val meldeperiode = Periode(20 januar 2025, 2 februar 2025)
        val rettighetsperiode = Periode(6 januar 2025, meldeperiode.tom)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vilkårsresultat = genererVilkårsresultat(rettighetsperiode),
            innsendingsTidspunkt = mapOf(
                23 januar 2025 to JournalpostId("første"),
                24 januar 2025 to JournalpostId("korrigert")
            )
        )

        val perioder = UnderveisService.tilUnderveisperioder(UnderveisService.vurderRegler(input))
        val meldtePerioder = perioder.filter { it.meldePeriode == meldeperiode }

        assertThat(meldtePerioder).isNotEmpty()
        assertThat(meldtePerioder.map { it.meldedato }).containsOnly(23 januar 2025)
    }

    @Test
    fun `meldeperiode bruker ikke kunne melde seg for etter revurdering tilbake i tid gir ikke trekk`() {
        val rettighetsperiode = Periode(16 november 2026, 27 desember 2026)
        val opprinneligFørsteMeldeperiode = Periode(30 november 2026, 13 desember 2026)
        val input = tomUnderveisInput(
            rettighetsperiode = rettighetsperiode,
            vilkårsresultat = genererVilkårsresultat(rettighetsperiode),
            vedtaksdatoFørstegangsbehandling = 1 september 2026,
            innsendingsTidspunkt = mapOf(14 desember 2026 to JournalpostId("1")),
        )
        val vedtakshistorikk = listOf(
            VedtakMedRett(
                (1 september 2026).atStartOfDay(),
                listOf(Periode(30 november 2026, 27 desember 2026))
            ),
            VedtakMedRett((15 desember 2026).atStartOfDay(), listOf(rettighetsperiode)),
        )

        val uten = UnderveisService.tilUnderveisperioder(UnderveisService.vurderRegler(input))
            .filter { it.meldePeriode == opprinneligFørsteMeldeperiode }
        val med = UnderveisService.tilUnderveisperioder(
            UnderveisService.vurderRegler(input.copy(vedtakshistorikk = vedtakshistorikk))
        ).filter { it.meldePeriode == opprinneligFørsteMeldeperiode }

        assertThat(uten).isNotEmpty
        assertThat(uten.map { it.meldepliktStatus }).containsOnly(MeldepliktStatus.IKKE_MELDT_SEG)
        assertThat(uten.map { it.meldepliktGradering }).doesNotContain(Prosent.`0_PROSENT`)

        assertThat(med).isNotEmpty
        assertThat(med.map { it.meldepliktStatus }).containsOnly(MeldepliktStatus.FØRSTE_MELDEPERIODE_MED_RETT)
        assertThat(med.map { it.meldepliktGradering }).containsOnly(Prosent.`0_PROSENT`)
    }

    @Test
    fun `skal vurdere alle reglene`() {
        val søknadsdato = LocalDate.now().minusDays(29)
        val periode = Periode(søknadsdato, søknadsdato.plusYears(3))
        val vilkårsresultat = genererVilkårsresultat(
            periode,
            studentVilkår = Vilkår(
                Vilkårtype.STUDENT,
                setOf(
                    Vilkårsperiode(
                        periode,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
            bistandVilkåret = Vilkår(
                Vilkårtype.BISTANDSVILKÅRET,
                setOf(
                    Vilkårsperiode(
                        periode,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
            sykepengeerstatningVilkåret = Vilkår(
                Vilkårtype.SYKEPENGEERSTATNING, setOf(

                    Vilkårsperiode(
                        periode,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
        )
        val input = tomUnderveisInput(
            rettighetsperiode = periode,
            vilkårsresultat = vilkårsresultat,
            opptrappingPerioder = listOf(Periode(søknadsdato.plusYears(2), søknadsdato.plusYears(3))),
            kvoter = kvoter,
        )

        val vurderingTidslinje = UnderveisService.vurderRegler(input)

        assertThat(vurderingTidslinje.segmenter()).isNotEmpty()
    }

    @Test
    fun `Persistert rettighetstype med kvotevilkår skal gi samme svar som utledet bortsett fra rett der det er avslag på kvote`() {
        val søknadsdato = 1 januar 2024

        val studentOppfylt = Periode(søknadsdato, 7 januar 2024) // Bruker 5 dager av ordinær kvote
        val speOppfylt =
            Periode(8 januar 2024, 14 januar 2024) // Bruker 5 dager av sykepengeerstatning-kvote
        val periodeBistandOppfylt = Periode(15 januar 2024, Tid.MAKS) // Bruker gjenværende dager av ordinær kvote

        val rettighetsperiode = Periode(søknadsdato, Tid.MAKS)
        val vilkårsresultat = genererVilkårsresultat(
            rettighetsperiode,
            studentVilkår = Vilkår(
                Vilkårtype.STUDENT,
                setOf(
                    Vilkårsperiode(
                        studentOppfylt,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
            bistandVilkåret = Vilkår(
                Vilkårtype.BISTANDSVILKÅRET,
                setOf(
                    Vilkårsperiode(
                        periodeBistandOppfylt,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
            sykepengeerstatningVilkåret = Vilkår(
                Vilkårtype.SYKEPENGEERSTATNING, setOf(

                    Vilkårsperiode(
                        speOppfylt,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
        )

        val fiktiveKvoter = Kvoter(
            ordinærkvote = Hverdager(10),
            sykepengeerstatningkvote = Hverdager(5)
        )

        // Gjøres i RettighetstypeSteg
        val vilkårsresultat2 = Vilkårsresultat(vilkår = vilkårsresultat.alle())
        val kvotevurdering = vurderRettighetstypeOgKvoter(vilkårsresultat2, fiktiveKvoter)
        val rettighetstypeTidslinje =
            kvotevurdering
                .filter { it.verdi is KvoteOk }
                .mapNotNull { it.rettighetsType }.komprimer()

        vilkårsresultat2.leggTilHvisIkkeEksisterer(Vilkårtype.ORDINÆR_KVOTE)
            .setVilkårTidslinje(OrdinærKvoteVilkår.vurder(OrdinærKvoteFaktagrunnlag(kvotevurdering, fiktiveKvoter)))
        vilkårsresultat2.leggTilHvisIkkeEksisterer(Vilkårtype.SYKEPENGEERSTATNING_KVOTE)
            .setVilkårTidslinje(
                SykepengeerstatningKvoteVilkår.vurder(
                    SykepengeerstatningKvoteFaktagrunnlag(
                        kvotevurdering,
                        fiktiveKvoter
                    )
                )
            )

        // Generer bare underveisperioder én måned frem i tid
        val underveisPeriode = Periode(rettighetsperiode.fom, rettighetsperiode.fom.plusMonths(1))

        val input1 = tomUnderveisInput(
            rettighetsperiode = underveisPeriode,
            vilkårsresultat = vilkårsresultat,
            opptrappingPerioder = listOf(Periode(søknadsdato.plusYears(2), søknadsdato.plusYears(3))),
            kvoter = fiktiveKvoter,
            rettighetstypeGrunnlag = null
        )

        val input2 = tomUnderveisInput(
            rettighetsperiode = underveisPeriode,
            vilkårsresultat = vilkårsresultat2,
            opptrappingPerioder = listOf(Periode(søknadsdato.plusYears(2), søknadsdato.plusYears(3))),
            kvoter = fiktiveKvoter,
            rettighetstypeGrunnlag = RettighetstypeGrunnlag(rettighetstypeTidslinje)
        )

        val vurderingTidslinje1 = UnderveisService.vurderRegler(input1)
        val vurderingTidslinje2 = UnderveisService.vurderRegler(input2)


        val forventetPeriodeOppfyltOrdinær = Periode(
            periodeBistandOppfylt.fom,
            21 januar 2024 // Siste dag med kvote
        )

        val forventetPeriodeOrdinærKvoteBruktOpp = Periode(
            22 januar 2024,
            underveisPeriode.tom
        )

        assertTidslinje(
            vurderingTidslinje1.outerJoin(vurderingTidslinje2) { v1, v2 ->
                Pair(v1, v2)
            },
            studentOppfylt to { assertThat(it.first).isEqualTo(it.second) },
            speOppfylt to { assertThat(it.first).isEqualTo(it.second) },
            forventetPeriodeOppfyltOrdinær to {
                assertThat(it.first!!.copy(meldepliktVurdering = null)).isEqualTo(
                    it.second!!.copy(
                        meldepliktVurdering = null
                    )
                )
                assertTrue(it.first!!.meldepliktVurdering is MeldepliktVurdering.IkkeMeldtSeg)
                assertThat(it.second!!.meldepliktVurdering is MeldepliktVurdering.UtenRett)
                    .describedAs { "Overlapper med meldeperiode uten rett, så forventer UtenRett" }
                    .isTrue()
            },
            forventetPeriodeOrdinærKvoteBruktOpp to {
                assertThat(it.first!!.fårAapEtter).isEqualTo(RettighetsType.BISTANDSBEHOV)
                assertThat(it.second!!.fårAapEtter)
                    .describedAs { "Forventer at persistert rettighetstype er justert for kvote" }
                    .isNull()
                assertThat(it.first!!.meldepliktVurdering is MeldepliktVurdering.IkkeMeldtSeg)
                assertThat(it.second!!.meldepliktVurdering is MeldepliktVurdering.UtenRett)
                assertThat(it.first!!.utfall()).isEqualTo(it.second!!.utfall())
                assertThat(it.first!!.avslagsårsak()).isEqualTo(it.second!!.avslagsårsak())
            },
        )

    }

    @Test
    fun `oppfylt kvotevilkår bruker av kvoten hvis hverdag, ikke oppfylt er avslag på kvote, og ikke relevant bruker ikke av kvoten`() {
        val søknadsdato = 1 januar 2024

        val fiktiveKvoter = Kvoter(
            ordinærkvote = Hverdager(10),
            sykepengeerstatningkvote = Hverdager(4)
        )


        val studentOppfylt = Periode(søknadsdato, 7 januar 2024) // Bruker 5 dager av ordinær kvote
        val speOppfylt =
            Periode(8 januar 2024, 14 januar 2024) // Bruker alle 4 dager av sykepengeerstatning-kvote
        val periodeBistandOppfylt = Periode(15 januar 2024, Tid.MAKS) // Bruker gjenværende dager av ordinær kvote
        val samordningAvslag =
            Periode(15 januar 2024, 17 januar 2024) // Tre dager med avskag skal ikke bruke av kvote


        val rettighetsperiode = Periode(søknadsdato, Tid.MAKS)
        val vilkårsresultat = genererVilkårsresultat(
            rettighetsperiode,
            samordningVilkår = Vilkår(
                Vilkårtype.SAMORDNING,
                setOf(
                    Vilkårsperiode(
                        samordningAvslag,
                        Utfall.IKKE_OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = Avslagsårsak.ANNEN_FULL_YTELSE
                    )
                )
            ),
            studentVilkår = Vilkår(
                Vilkårtype.STUDENT,
                setOf(
                    Vilkårsperiode(
                        studentOppfylt,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
            bistandVilkåret = Vilkår(
                Vilkårtype.BISTANDSVILKÅRET,
                setOf(
                    Vilkårsperiode(
                        periodeBistandOppfylt,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
            sykepengeerstatningVilkåret = Vilkår(
                Vilkårtype.SYKEPENGEERSTATNING, setOf(

                    Vilkårsperiode(
                        speOppfylt,
                        Utfall.OPPFYLT,
                        false,
                        null,
                        faktagrunnlag = null,
                        avslagsårsak = null
                    )
                )
            ),
        )

        // Gjøres i RettighetstypeSteg
        val kvotevurdering = vurderRettighetstypeOgKvoter(vilkårsresultat, fiktiveKvoter)
        val rettighetstypeTidslinje =
            kvotevurdering
                .filter { it.verdi is KvoteOk }
                .mapNotNull { it.rettighetsType }.komprimer()

        vilkårsresultat.leggTilHvisIkkeEksisterer(Vilkårtype.ORDINÆR_KVOTE)
            .setVilkårTidslinje(OrdinærKvoteVilkår.vurder(OrdinærKvoteFaktagrunnlag(kvotevurdering, fiktiveKvoter)))
        vilkårsresultat.leggTilHvisIkkeEksisterer(Vilkårtype.SYKEPENGEERSTATNING_KVOTE)
            .setVilkårTidslinje(
                SykepengeerstatningKvoteVilkår.vurder(
                    SykepengeerstatningKvoteFaktagrunnlag(
                        kvotevurdering,
                        fiktiveKvoter
                    )
                )
            )

        val underveisPeriode = Periode(rettighetsperiode.fom, rettighetsperiode.fom.plusYears(1))

        val input = tomUnderveisInput(
            rettighetsperiode = underveisPeriode,
            vilkårsresultat = vilkårsresultat,
            kvoter = fiktiveKvoter,
            rettighetstypeGrunnlag = RettighetstypeGrunnlag(rettighetstypeTidslinje)
        )

        val vurderingTidslinje = UnderveisService.vurderRegler(input)

        val forventetSpeOppfylt = Periode(
            speOppfylt.fom,
            speOppfylt.fom.plusDays(3)
        )
        val forventetPeriodeSpeKvoteBruktOpp = Periode(
            forventetSpeOppfylt.tom.plusDays(1),
            speOppfylt.tom
        )

        val forventetPeriodeOppfyltOrdinær = Periode(
            samordningAvslag.tom.plusDays(1),
            24 januar 2024 // Siste dag med kvote
        )

        val forventetPeriodeOrdinærKvoteBruktOpp = Periode(
            25 januar 2024, // Samordning skal ikke bruke av kvoten. Derfor 22 januar + tre dager
            underveisPeriode.tom
        )

        assertTidslinje(
            vurderingTidslinje,
            studentOppfylt to { assertThat(it.fårAapEtter).isEqualTo(RettighetsType.STUDENT) },
            forventetSpeOppfylt to {
                assertThat(it.fårAapEtter).isEqualTo(RettighetsType.SYKEPENGEERSTATNING)
                assertThat(it.varighetVurdering)
                    .isEqualTo(Oppfylt(brukerAvKvoter = setOf(Kvote.SYKEPENGEERSTATNING)))
            },
            forventetPeriodeSpeKvoteBruktOpp to {
                assertThat(it.fårAapEtter).isNull()
                assertThat(it.varighetVurdering)
                    .isEqualTo(
                        Avslag(
                            brukerAvKvoter = setOf(Kvote.SYKEPENGEERSTATNING), avslagsårsaker = setOf(
                                VarighetVurdering.Avslagsårsak.SYKEPENGEERSTATNINGKVOTE_BRUKT_OPP
                            )
                        )
                    )
            },
            samordningAvslag to {
                assertThat(it.fårAapEtter).isEqualTo(null)
                assertThat(it.varighetVurdering?.brukerAvKvoter)
                    .describedAs { "Skal ikke bruke av kvote ved avslag" }
                    .isEmpty()
            },
            forventetPeriodeOppfyltOrdinær to {
                assertThat(it.fårAapEtter).isEqualTo(RettighetsType.BISTANDSBEHOV)
                assertThat(it.varighetVurdering)
                    .isEqualTo(Oppfylt(brukerAvKvoter = setOf(Kvote.ORDINÆR)))
            },
            forventetPeriodeOrdinærKvoteBruktOpp to {
                assertThat(it.fårAapEtter).isEqualTo(null)
                assertThat(it.varighetVurdering)
                    .isEqualTo(
                        Avslag(
                            brukerAvKvoter = setOf(Kvote.ORDINÆR), avslagsårsaker = setOf(
                                VarighetVurdering.Avslagsårsak.ORDINÆRKVOTE_BRUKT_OPP
                            )
                        )
                    )
            },
        )
    }
}
