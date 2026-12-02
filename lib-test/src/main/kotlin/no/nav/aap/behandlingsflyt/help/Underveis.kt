package no.nav.aap.behandlingsflyt.help

import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ANTALL_TIMER_I_MELDEPERIODE
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.HØYESTE_GRADERING_NORMAL
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.Kvote
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.ArbeidsGradering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.TimerArbeid
import no.nav.aap.meldeplikt.MeldepliktStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters


fun underveisperiode(
    periode: Periode,
    rettighetsType: RettighetsType? = RettighetsType.BISTANDSBEHOV,
    meldePeriode: Periode = meldeperiodeOf(periode.fom),
    grenseverdi: Prosent = HØYESTE_GRADERING_NORMAL,
    institusjonsoppholdReduksjon: Prosent = Prosent(0),
    totaltAntallTimer: TimerArbeid = TimerArbeid(BigDecimal.ZERO),
    andelArbeid: Prosent = Prosent.fraDesimal(totaltAntallTimer.antallTimer.divide(ANTALL_TIMER_I_MELDEPERIODE, 0, RoundingMode.HALF_UP)),
    fastsattArbeidsevne: Prosent = Prosent(0),
    /** Kun en approksimasjon, burde settes hvis testen gjør utregninger som er avhengig av dette. */
    gradering: Prosent = andelArbeid.komplement(),
    opplysningerMottat: LocalDate = meldePeriode.tom.plusDays(1),
    trekk: Dagsatser = Dagsatser(0),
    brukerAvKvoter: Set<Kvote> = setOfNotNull(rettighetsType?.kvote),
    meldepliktStatus: MeldepliktStatus = MeldepliktStatus.MELDT_SEG,
    meldepliktGradering: Prosent? = null,
    meldedato: LocalDate = meldePeriode.fom.plusDays(7),
) = Underveisperiode(
    periode = periode,
    meldePeriode = meldePeriode,
    utfall = if (rettighetsType == null) Utfall.IKKE_OPPFYLT else Utfall.OPPFYLT,
    rettighetsType = rettighetsType,
    avslagsårsak = UnderveisÅrsak.IKKE_GRUNNLEGGENDE_RETT.takeIf { rettighetsType == null },
    grenseverdi = grenseverdi,
    institusjonsoppholdReduksjon = institusjonsoppholdReduksjon,
    arbeidsgradering = ArbeidsGradering(
        totaltAntallTimer = totaltAntallTimer,
        andelArbeid = andelArbeid,
        fastsattArbeidsevne = fastsattArbeidsevne,
        gradering = gradering,
        opplysningerMottatt = opplysningerMottat,
    ),
    trekk = trekk,
    brukerAvKvoter = brukerAvKvoter,
    meldepliktStatus = meldepliktStatus,
    meldepliktGradering = meldepliktGradering,
    backFillStansOpphorEnabled = false,
    meldedato = meldedato,
)

/** Hvis folk bruker [underveisperiode] uten å spesifisere meldePeriode, så passer vi på at
 * meldeperiodene passer sammen, ved å ta utgangspunkt i et felles fastsatt dag.
 */
private val epoch = (1 januar 1000).with(TemporalAdjusters.next(DayOfWeek.MONDAY))
private fun meldeperiodeOf(dato: LocalDate): Periode {
    val fastsattDag = epoch.plusDays((epoch.until(dato, ChronoUnit.DAYS) / 14) * 14)
    return Periode(fastsattDag, fastsattDag.plusDays(13))
}
