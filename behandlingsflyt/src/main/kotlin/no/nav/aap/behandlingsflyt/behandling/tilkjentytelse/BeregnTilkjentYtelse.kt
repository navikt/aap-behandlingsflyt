package no.nav.aap.behandlingsflyt.behandling.tilkjentytelse

import no.nav.aap.barnetillegg.RettTilBarnetillegg
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.BeregnTilkjentYtelse.beregnDagsatsTidslinje
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.BeregnTilkjentYtelse.gradering
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.BeregnTilkjentYtelse.utledBarnetillegg
import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.barnetillegg.BarnetilleggGrunnlag
import no.nav.aap.barnetillegg.tilTidslinje
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.SamordningGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.arbeidsgiver.SamordningArbeidsgiverGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.arbeidsgiver.tilTidslinje
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.uførevurdering.SamordningUføreGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt.Grunnbeløp
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Fødselsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.barnepensjon.BarnepensjonGrunnlag
import no.nav.aap.etterlevelse.sporing.Sporbar
import no.nav.aap.etterlevelse.sporing.Sporingsnøkkel
import no.nav.aap.komponenter.miljo.Miljø
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.filterNotNull
import no.nav.aap.komponenter.tidslinje.orEmpty
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.komponenter.verdityper.GUnit
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`0_PROSENT`
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`100_PROSENT`
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`66_PROSENT`
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.meldeplikt.MeldepliktStatus
import no.nav.aap.meldeplikt.aktiveHelligdagsunntakForFritaksutbetalingDatoer
import org.slf4j.LoggerFactory
import java.math.RoundingMode
import java.time.LocalDate

class TilkjentYtelseGrunnlag(
    val fødselsdato: Fødselsdato,
    val beregningsgrunnlag: GUnit?,
    val underveisgrunnlag: UnderveisGrunnlag,
    val barnetilleggGrunnlag: BarnetilleggGrunnlag,
    val samordningGrunnlag: SamordningGrunnlag,
    val samordningUføre: SamordningUføreGrunnlag?,
    val samordningArbeidsgiver: SamordningArbeidsgiverGrunnlag?,
    val barnepensjonGrunnlag: BarnepensjonGrunnlag?,
    val minsteÅrligeYtelse: Tidslinje<GUnit> = MINSTE_ÅRLIG_YTELSE_TIDSLINJE,
) : Faktagrunnlag

object BeregnTilkjentYtelse : Sporbar<TilkjentYtelseGrunnlag, Tidslinje<Tilkjent>> {
    override val sporingsnøkkel = Sporingsnøkkel("beregn-tilkjent-ytelse")

    override fun kjørMedSporing(grunnlag: TilkjentYtelseGrunnlag): Tidslinje<Tilkjent> =
        beregnTilkjentYtelse(grunnlag)


    private val log = LoggerFactory.getLogger(javaClass)

    internal const val ANTALL_ÅRLIGE_ARBEIDSDAGER = 260

    fun redusertDagsats(
        dagsats: Beløp,
        barnetillegg: Beløp,
        barnepensjonDagsats: Beløp,
        gradering: Prosent,
    ) = maxOf(
        Beløp(0),
        Beløp(
            dagsats.multiplisert(gradering)
                .pluss(barnetillegg.multiplisert(gradering))
                .minus(barnepensjonDagsats)
                .verdi().setScale(0, RoundingMode.HALF_UP)
        )
    )

    /** Regner ut tilkjent ytelse, per dag. Utregningen er basert på:
     * - [dagsatsen][beregnDagsatsTidslinje]
     * - [barnetillegget][utledBarnetillegg]
     * - [graderingen][gradering]
     *
     * Endelig dagsats regnes ut som:
     * ```
     * (barnetillegg × gradering) + (dagsats × gradering)
     * ```
     */
    fun beregnTilkjentYtelse(grunnlag: TilkjentYtelseGrunnlag): Tidslinje<Tilkjent> {
        return Tidslinje.map7(
            grunnlag.underveisgrunnlag.somTidslinje(),
            beregnDagsatsTidslinje(grunnlag),
            gradering(grunnlag),
            Grunnbeløp.tilTidslinje(),
            grunnlag.barnepensjonGrunnlag?.tilTidslinje().orEmpty(),
            // Midlertidig vern: sats for 2027 testes i dev før den åpnes i prod. Fjernes før 1. januar 2027.
            // Miljø ligger utenfor [grunnlag], så dette er en bevisst, kortvarig avvik fra sporingskravet.
            aktivBarnetilleggsatsTidslinje(inkluder2027Justering = !Miljø.erProd()),
            grunnlag.barnetilleggGrunnlag.perioder.tilTidslinje(),
        ) { underveisperiode, dagsats, graderingGrunnlag, grunnbeløp, barnepensjon, barnetilleggsats, rettTilBarnetillegg ->
            if (underveisperiode == null || dagsats == null || graderingGrunnlag == null || grunnbeløp == null) {
                return@map7 null
            }

            val (dagsatsG, minstesats) = dagsats

            val barnetillegg = utledBarnetillegg(
                underveisperiode = underveisperiode,
                barnetilleggsats = barnetilleggsats,
                rettTilBarnetillegg = rettTilBarnetillegg
            )

            val ikkeOppfylt = underveisperiode.utfall == Utfall.IKKE_OPPFYLT

            Tilkjent(
                dagsats = grunnbeløp.multiplisert(dagsatsG),
                gradering = if (ikkeOppfylt) `0_PROSENT` else graderingGrunnlag.gradering(),
                graderingGrunnlag = if (ikkeOppfylt) graderingGrunnlag.copy(institusjonGradering = `0_PROSENT`) else graderingGrunnlag,
                barnetillegg = barnetillegg.barnetillegg,
                antallBarn = barnetillegg.antallBarn,
                barnetilleggsats = barnetillegg.barnetilleggsats,
                barnepensjonDagsats = barnepensjon ?: Beløp(0),
                grunnlagsfaktor = dagsatsG,
                grunnbeløp = grunnbeløp,
                utbetalingsdato = utledUtbetalingsdato(underveisperiode),
                minsteSats = minstesats,
                redusertDagsats = null
            ).run { copy(redusertDagsats = redusertDagsats()) }
        }
            .filterNotNull()
    }

    /** Regner ut reduksjon av AAP, som en prosent, for en gitt dag.
     * Hvis resultatet er 0%, så betyr det at ingen AAP skal utbetales den dagen.
     * Hvis resultatet er 100%, så betyr det at full AAP skal utbetales den dagen.
     * Hvis resultatet er 70%, så betyr det at 70% av full AAP skal utbetales den dagen.
     *
     * Følgende legges til grunn for utregningen:
     * - [Gradering basert på arbeid][no.nav.aap.behandlingsflyt.behandling.underveis.regler.GraderingArbeidRegel] (prosent, heltall)
     * - Samordning med uføre (prosent, heltall)
     * - Samordning (annet) (prosent, heltall)
     * - [Samordning ytelser fra arbeidsgiver][no.nav.aap.behandlingsflyt.forretningsflyt.steg.SamordningArbeidsgiverSteg] (prosent, heltall)
     * - [Reduksjon på grunn av ikke oppfylt meldeplikt][no.nav.aap.meldeplikt.MeldepliktRegel] (prosent, heltall)
     * - [Gradering på grunn av opphold på helseinstitusjon][no.nav.aap.behandlingsflyt.behandling.underveis.regler.InstitusjonRegel] (prosent, heltall)
     *
     * Utregningen gjøres med heltall mellom 0 og 100 (prosenter). Resultatet og delresultater kan aldri bli mindre enn 0%.
     *
     * ```
     *  (
     *         100
     *       – graderingArbeidReduksjon
     *       – uføreReduksjon
     *       – annenSamordningReduksjon
     *       – ytelserArbeidsgiverReduksjon
     *       – meldepliktReduksjon
     *   )
     *      × institusjonsgradering
     * ```
     */
    fun GraderingGrunnlag.gradering(): Prosent {
        return `100_PROSENT`
            .minus(arbeidGradering.komplement())
            .minus(samordningUføregradering)
            .minus(samordningGradering)
            .minus(samordningArbeidsgiverGradering)
            .minus(meldepliktGradering)
            .multiplisert(institusjonGradering.komplement())
    }

    private fun gradering(grunnlag: TilkjentYtelseGrunnlag): Tidslinje<GraderingGrunnlag> = Tidslinje.map4(
        grunnlag.underveisgrunnlag.somTidslinje(),
        grunnlag.samordningUføre?.vurdering?.tilTidslinje().orEmpty(),
        grunnlag.samordningGrunnlag.samordningPerioder.map { Segment(it.periode, it) }.let(::Tidslinje),
        grunnlag.samordningArbeidsgiver?.vurdering?.tilTidslinje().orEmpty(),
    ) { underveisperiode, samordningUføre, samordning, samordningArbeidsgiver ->
        if (underveisperiode == null) {
            return@map4 null
        }

        GraderingGrunnlag(
            arbeidGradering = underveisperiode.arbeidsgradering.gradering,
            institusjonGradering = underveisperiode.institusjonsoppholdReduksjon,
            samordningGradering = samordning?.gradering ?: `0_PROSENT`,
            samordningUføregradering = samordningUføre ?: `0_PROSENT`,
            samordningArbeidsgiverGradering = if (samordningArbeidsgiver == null) `0_PROSENT` else `100_PROSENT`,
            meldepliktGradering = underveisperiode.meldepliktGradering ?: `0_PROSENT`,
        )
    }
        .filterNotNull()

    private data class Dagsats(
        val dagsats: GUnit,
        val minstesats: Minstesats
    )

    /** Utregning av dagsats, beregnet per dag.
     * Følgende legges til grunn:
     * - [Grunnlaget fra § 11-19][no.nav.aap.behandlingsflyt.behandling.beregning.BeregningService.beregnGrunnlag] i G (10 desimaler)
     * - [Utgangspunktet for minste årlig ytelse, definert per dag][MINSTE_ÅRLIG_YTELSE_TIDSLINJE] i G (10 desimaler)
     * - [Aldersjustering av minstesats, definert per dag][aldersjusteringAvMinsteÅrligeYtelse] transformasjon av G til G (10 desimaler)
     *
     * Formelen, som regnes ut for hver dag, er:
     * ```
     * (aldersjustert(minstesats) × grunnlagsfaktor × 0.66) / 260
     * ```
     *
     * @return Minstesatsjustert dagsats, per dag, i G (10 desimaler)
     */
    private fun beregnDagsatsTidslinje(grunnlag: TilkjentYtelseGrunnlag): Tidslinje<Dagsats> {
        /** § 11-19 Grunnlaget for beregningen av arbeidsavklaringspenger. */
        val grunnlagsfaktor = grunnlag.beregningsgrunnlag ?: GUnit(0)

        /** § 11-20 første avsnitt:
         * > Arbeidsavklaringspenger gis med 66 prosent av grunnlaget, se § 11-19.
         * > Minste årlige ytelse er 2,041 ganger grunnbeløpet.
         * > For medlem under 25 år er minste årlige ytelse 2/3 av 2,041 ganger grunnbeløpet
         */
        val årligYtelseFørMax = grunnlagsfaktor.multiplisert(`66_PROSENT`)

        return aldersjusteringAvMinsteÅrligeYtelse(grunnlag.fødselsdato)
            .innerJoin(grunnlag.minsteÅrligeYtelse) { aldersjustering, minsteYtelse ->
                /** § 11-20 første avsnitt:
                 * > Arbeidsavklaringspenger gis med 66 prosent av grunnlaget, se § 11-19.
                 * > Minste årlige ytelse er 2,041 ganger grunnbeløpet.
                 * > For medlem under 25 år er minste årlige ytelse 2/3 av 2,041 ganger grunnbeløpet
                 */
                val årligYtelse = aldersjustering(minsteYtelse, årligYtelseFørMax)

                /** § 11-20 andre avsnitt andre setning:
                 * > Dagsatsen er den årlige ytelsen delt på 260
                 */
                Dagsats(årligYtelse.årligYtelse.dividert(ANTALL_ÅRLIGE_ARBEIDSDAGER), årligYtelse.minstesats)
            }
    }

    private fun utledBarnetillegg(
        underveisperiode: Underveisperiode,
        barnetilleggsats: Beløp?,
        rettTilBarnetillegg: RettTilBarnetillegg?
    ): Barnetillegg {
        val antallBarnMedRett = rettTilBarnetillegg?.barnMedRettTil()?.size ?: 0
        val harRettTilBarnetillegg = barnetilleggsats != null && underveisperiode.utfall != Utfall.IKKE_OPPFYLT

        return when {
            harRettTilBarnetillegg -> Barnetillegg(
                barnetillegg = barnetilleggsats.multiplisert(antallBarnMedRett),
                antallBarn = antallBarnMedRett,
                barnetilleggsats = barnetilleggsats
            )

            else -> Barnetillegg(
                barnetillegg = Beløp(0),
                antallBarn = 0,
                barnetilleggsats = Beløp(0)
            )
        }
    }

    private fun utledUtbetalingsdato(underveisperiode: Underveisperiode): LocalDate {
        val meldeperiode = underveisperiode.meldePeriode
        val opplysningerMottatt = underveisperiode.arbeidsgradering.opplysningerMottatt

        val sisteMeldedagForMeldeperiode = meldeperiode.tom.plusDays(9)
        val førsteMeldedagForMeldeperiode = meldeperiode.tom.plusDays(1)
        val utbetalingsdatoVedFritak = meldeperiode.tom.plusDays(3)

        // Hvis fritak fra meldeplikt, så kjøres fritaksjobben og setter opplysningermottatt til datoen jobben kjører.
        // Ved meldekort settes opplysninger mottatt.
        // Fallback til siste meldedag for meldeperiode - kunne vært null ettersom vi ikke ønsker å betale ut i fremtiden
        // Ved helligdagsunntakjustering må normal utbetalingsdato for fritak benyttes, da unntak alltid baseres på normal utbetalingsdato (tom+3)
        // tom+1 blir uansett tom+3 i fritaksjobben når ingen unntak foreligger (se OpprettJobbForFritakMeldepliktJobbUtfører.kt)
        val muligUtbetalingsdato = when {
            opplysningerMottatt != null -> opplysningerMottatt
            underveisperiode.meldepliktStatus == MeldepliktStatus.FRITAK -> {
                log.info("Traff sjekk for meldepliktstatus == FRITAK. Første meldedag for meldeperiode: $førsteMeldedagForMeldeperiode")
                aktiveHelligdagsunntakForFritaksutbetalingDatoer[utbetalingsdatoVedFritak]
                    ?: førsteMeldedagForMeldeperiode
            }

            else -> sisteMeldedagForMeldeperiode
        }
        val utbetalingsdato = muligUtbetalingsdato
            .coerceIn(Tid.MIN..sisteMeldedagForMeldeperiode)
        return utbetalingsdato
    }

    private class Barnetillegg(
        /** Antall barn som gir rett til barnetillegg. */
        val antallBarn: Int,

        /** Størrelsen på ugradert barnetilleggsats.
         *
         * Verdien er ugradert, i den forstand at:
         * Hvis barnetilleggsatsen er spesifisert i AAP-forskriften § 8 til 38 kroner, og medlemmet får 50% AAP,
         * så vil [barnetilleggsats] være 38.
         **/
        val barnetilleggsats: Beløp,

        /** Størrelsen på total, ugradert barnetillegg.
         *
         * Verdien er total i den forstand at den tar hensyn til antall barn.
         *
         * Den er ugradert i den forstand at hvis medlemmet har 2 barn, får 50 % AAP
         * på grunn av samordning, og barnetilleggssatsen er spesifisert i AAP-forskriften § 8 til 38 kroner,
         * så vil [barnetillegg] være 2 * 38 = 76. Altså vi har ikke redusert barnetillegget med 50% her.
         *
         * Spesifikasjon: [barnetillegg] = [barnetilleggsats] * [antallBarn].
         */
        val barnetillegg: Beløp
    )
}
