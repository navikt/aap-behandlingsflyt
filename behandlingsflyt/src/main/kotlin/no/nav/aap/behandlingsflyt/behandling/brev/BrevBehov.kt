package no.nav.aap.behandlingsflyt.behandling.brev

import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.barnetillegg.VurderingAvForeldreAnsvar
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagevurderingKontor
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagevurderingNay
import no.nav.aap.meldeplikt.MeldepliktGrunnlag
import java.time.LocalDate

sealed class BrevBehov(val typeBrev: TypeBrev)

data class Innvilgelse(
    val virkningstidspunkt: LocalDate,
    val sisteDagMedYtelse: LocalDate,
    val grunnlagBeregning: GrunnlagBeregning?,
    val tilkjentYtelse: TilkjentYtelse?,
    val sykdomsvurdering: String?,
    val forholdTilAndreYtelser: ForholdTilAndreYtelser?,
    val yrkesskadeBeregning: YrkesskadeBeregningBrev? = null,
    val foreldreansvarVurderinger: List<VurderingAvForeldreAnsvar>? = null,
    val meldepliktGrunnlag: MeldepliktGrunnlag? = null,
    val yrkesSkadeISøknadIkkeIRegister: Boolean? = null
) : BrevBehov(TypeBrev.VEDTAK_INNVILGELSE)

data class OrdinærInnvilgelse(
    val virkningstidspunkt: LocalDate,
    val sisteDagMedYtelse: LocalDate, // lurer på om jeg kan sløyfe denne siden den vil være lik uansett
    val grunnlagBeregning: GrunnlagBeregning?,
    val tilkjentYtelse: TilkjentYtelse?,
    val sykdomsvurdering: String?,
    val forholdTilAndreYtelser: ForholdTilAndreYtelser?,
    val yrkesskadeBeregning: YrkesskadeBeregningBrev? = null,
    val foreldreansvarVurderinger: List<VurderingAvForeldreAnsvar>? = null,
    val meldepliktGrunnlag: MeldepliktGrunnlag? = null,
    val yrkesSkadeISøknadIkkeIRegister: Boolean? = null
)

data class VurderesForUføretrygd(
    val kravdatoUføretrygd: LocalDate,
    val sisteDagMedYtelse: LocalDate,
    val grunnlagBeregning: GrunnlagBeregning?,
    val tilkjentYtelse: TilkjentYtelse?,
    val harPeriodeMed11_6: Boolean,
    val harPeriodeMed11_18: Boolean,
    val erFørstegangsbehandling: Boolean
) : BrevBehov(TypeBrev.VEDTAK_11_18)

data class UføreVurdering(
    val kravdatoUføretrygd: LocalDate,
    val sisteDagMedYtelse: LocalDate,
)

data class VurderesForUføretrygdV2(
    val uføreVurdering: UføreVurdering,
    val ordinærAAP: OrdinærInnvilgelse?,
    val harPeriodeMed11_6: Boolean,
    val harPeriodeMed11_18: Boolean,
    val erFørstegangsbehandling: Boolean
) : BrevBehov(TypeBrev.VEDTAK_11_18) {
    val harBådeOrdinærAapOgUføretrygd: Boolean
        get() = harPeriodeMed11_6 && harPeriodeMed11_18
}

data class Arbeidssøker(
    val datoAvklartForJobbsøk: LocalDate,
    val sisteDagMedYtelse: LocalDate,
    val tilkjentYtelse: TilkjentYtelse?,
) : BrevBehov(TypeBrev.VEDTAK_11_17)

data class UtvidVedtakslengde(
    val utvidetAapFomDato: LocalDate,
    val sisteDagMedYtelse: LocalDate,
    val vedtakslengdeTypeBrev: TypeBrev,
    val tilkjentYtelse: TilkjentYtelse?,
) : BrevBehov(vedtakslengdeTypeBrev)

data class Vedtak11_18OpphørDelvisUfør(
    val virkningstidspunkt: LocalDate
) : BrevBehov(TypeBrev.VEDTAK_11_18_OPPHØR_DELVIS_UFØR)

data class Vedtak11_18OpphørFullUfør(
    val virkningstidspunkt: LocalDate
) : BrevBehov(TypeBrev.VEDTAK_11_18_OPPHØR_FULL_UFØR)

data class VedtakEndringDødsfall(
    val dødsdato: LocalDate,
    val navn: String
) : BrevBehov(TypeBrev.VEDTAK_ENDRING_DODSFALL)

sealed class AvslagBrev(typeBrev: TypeBrev) : BrevBehov(typeBrev) {
    abstract val sykdomsvurdering: String?
    data class AvslagUnder17År9Måneder(override val sykdomsvurdering: String?) : AvslagBrev(TypeBrev.VEDTAK_AVSLAG_11_4_BRUKER_UNDER_17_ÅR_9_MÅNEDER)
    data class AvslagSykdomsvilkåret(override val sykdomsvurdering: String?, val yrkesSkadeISøknadIkkeIRegister: Boolean? = null) : AvslagBrev(TypeBrev.VEDTAK_AVSLAG_11_5)
    data class Avslag(
        override val sykdomsvurdering: String?,
        val avslagsårsak: Avslagsårsak? = null,
        val avslagsårsaker: Set<Avslagsårsak> = emptySet(),
    ) : AvslagBrev(TypeBrev.VEDTAK_AVSLAG)
}

data class KlageOpprettholdelse(
    val påklagetVedtaksdato: LocalDate?,
    val klagedato: LocalDate,
    val begrunnelseNavKontor: String?,
    val begrunnelseNay: String?
) : BrevBehov(TypeBrev.KLAGE_OPPRETTHOLDELSE)

object VedtakEndring : BrevBehov(TypeBrev.VEDTAK_ENDRING)

class VedtakUtenlandsopphold(
    typeBrev: TypeBrev,
    val søknadMottattDato: LocalDate?,
    val omsøkteOpphold: List<OmsøktOpphold>
) : BrevBehov(typeBrev) {
    init {
        check(typeBrev.erUtenlandsoppholdsvedtak()) { "[Utviklerfeil] Ugyldig brevtype for utenlandsopphold: $typeBrev" }
    }

    data class OmsøktOpphold(val land: String, val fom: LocalDate, val tom: LocalDate)
}
object BarnetilleggSatsRegulering : BrevBehov(TypeBrev.BARNETILLEGG_SATS_REGULERING)
object VarselOmBestilling : BrevBehov(TypeBrev.VARSEL_OM_BESTILLING)
object ForhåndsvarselBruddAktivitetsplikt : BrevBehov(TypeBrev.FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT)
object ForhåndsvarselKlageFormkrav : BrevBehov(TypeBrev.FORHÅNDSVARSEL_KLAGE_FORMKRAV)
object KlageAvvist : BrevBehov(TypeBrev.KLAGE_AVVIST)
object KlageTrukket : BrevBehov(TypeBrev.KLAGE_TRUKKET)
object KlageMottatt : BrevBehov(TypeBrev.KLAGE_MOTTATT)
object Forvaltningsmelding : BrevBehov(TypeBrev.FORVALTNINGSMELDING)
object ForvaltningsmeldingKantIKant : BrevBehov(TypeBrev.FORVALTNINGSMELDING_KANT_I_KANT)
object VedtakAktivitetsplikt11_7 : BrevBehov(TypeBrev.VEDTAK_11_7)
object VedtakAktivitetsplikt11_9 : BrevBehov(TypeBrev.VEDTAK_11_9)
object VedtakArbeidsopptrapping11_23SjetteLedd : BrevBehov(TypeBrev.VEDTAK_11_23_SJETTE_LEDD)
