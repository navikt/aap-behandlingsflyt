package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.aap.barnetillegg.VurdertBarn.ForeldreansvarVurdering
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravPeriodisertVurdering
import no.nav.aap.behandlingsflyt.behandling.samordning.Ytelse
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.EØSLandEllerLandMedAvtale
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.andrestatligeytelservurdering.AndreStatligeYtelser
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.YtelseTypeCode
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForLovvalgMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.yrkesskade.SkadekombinasjonRegister
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.yrkesskade.Yrkesskader
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningstidspunktVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.InntektsbortfallVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ManuellInntektVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.YrkesskadeBeløpVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakBeregningstidspunkt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakYtterligereNedsatt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EierVirksomhet
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EtableringEgenVirksomhetVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EtableringFase
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.institusjon.HelseinstitusjonVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.institusjon.Soningsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.UføreSøknadVedtakResultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerGrunn
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Yrkesskadevurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.bistandsbehov.Bistandsvurdering
import no.nav.aap.meldeplikt.Fritaksvurdering
import no.nav.aap.overgangarbeid.OvergangArbeidVurdering
import no.nav.aap.student.StudentVurdering
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Det saksbehandler har besvart i et vilkårskort. Kort med flere spørsmål og svar har egen type,
 * mens kort med bare begrunnelse bruker [TekstInnhold].
 */
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type",
)
sealed interface VurderingInnhold

data class TekstInnhold(val begrunnelse: String) : VurderingInnhold {
    override fun toString() = "TekstInnhold"
}

data class SykdomInnhold(
    val begrunnelse: String,
    val harSkadeSykdomEllerLyte: Boolean,
    val harNedsattArbeidsevne: ArbeidsevneNedsattValg?,
    val erSkadeSykdomEllerLyteVesentligdel: Boolean?,
    val erNedsettelseIArbeidsevneMerEnnHalvparten: Boolean?,
    val erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense: Boolean?,
    val yrkesskadeBegrunnelse: String?,
    val kodeverk: String?,
    val hoveddiagnose: String?,
    val bidiagnoser: List<String>,
) : VurderingInnhold {
    override fun toString() = "SykdomInnhold"
}

data class BistandInnhold(
    val begrunnelse: String,
    val erBehovForAktivBehandling: Boolean,
    val erBehovForArbeidsrettetTiltak: Boolean,
    val erBehovForAnnenOppfølging: Boolean?,
    val overgangBegrunnelse: String?,
    val skalVurdereAapIOvergangTilArbeid: Boolean?,
) : VurderingInnhold {
    override fun toString() = "BistandInnhold"
}

data class LovvalgMedlemskapInnhold(
    val lovvalgBegrunnelse: String,
    val lovvalgsland: EØSLandEllerLandMedAvtale,
    val medlemskapBegrunnelse: String?,
    val varMedlemIFolketrygd: Boolean?,
) : VurderingInnhold {
    override fun toString() = "LovvalgMedlemskapInnhold"
}

data class ForutgåendeMedlemskapInnhold(
    val begrunnelse: String,
    val harForutgåendeMedlemskap: Boolean,
    val varMedlemMedNedsattArbeidsevne: Boolean?,
    val medlemMedUnntakAvMaksFemAar: Boolean?,
) : VurderingInnhold {
    override fun toString() = "ForutgåendeMedlemskapInnhold"
}

data class OppholdskravInnhold(
    val begrunnelse: String,
    val oppfylt: Boolean,
    val land: String?,
) : VurderingInnhold {
    override fun toString() = "OppholdskravInnhold"
}

data class SykepengeerstatningInnhold(
    val begrunnelse: String,
    val harRettPå: Boolean,
    val grunn: SykepengerGrunn?,
) : VurderingInnhold {
    override fun toString() = "SykepengeerstatningInnhold"
}

data class StudentInnhold(
    val begrunnelse: String,
    val harAvbruttStudie: Boolean,
    val godkjentStudieAvLånekassen: Boolean?,
    val avbruttPgaSykdomEllerSkade: Boolean?,
    val harBehovForBehandling: Boolean?,
    val avbruttStudieDato: LocalDate?,
    val avbruddMerEnn6Måneder: Boolean?,
    val kodeverk: String?,
    val hoveddiagnose: String?,
    val bidiagnoser: List<String>,
) : VurderingInnhold {
    override fun toString() = "StudentInnhold"
}

data class OvergangArbeidInnhold(
    val begrunnelse: String,
    val brukerRettPåAAP: Boolean,
) : VurderingInnhold {
    override fun toString() = "OvergangArbeidInnhold"
}

data class OvergangUføreInnhold(
    val begrunnelse: String,
    val brukerHarSøktOmUføretrygd: Boolean,
    val brukerHarFåttVedtakOmUføretrygd: UføreSøknadVedtakResultat?,
    val brukerRettPåAAP: Boolean?,
) : VurderingInnhold {
    override fun toString() = "OvergangUføreInnhold"
}

data class FritakMeldepliktInnhold(
    val begrunnelse: String,
    val harFritak: Boolean,
) : VurderingInnhold {
    override fun toString() = "FritakMeldepliktInnhold"
}

data class ArbeidsopptrappingInnhold(
    val begrunnelse: String,
    val reellMulighetTilOpptrapping: Boolean,
    val rettPaaAAPIOpptrapping: Boolean,
) : VurderingInnhold {
    override fun toString() = "ArbeidsopptrappingInnhold"
}

data class EtableringEgenVirksomhetInnhold(
    val begrunnelse: String,
    val virksomhetNavn: String,
    val foreliggerFagligVurdering: Boolean,
    val jobberBrukerAktivMedVirksomheten: Boolean?,
    val virksomhetErNy: Boolean?,
    val brukerEierVirksomheten: EierVirksomhet?,
    val kanFøreTilSelvforsørget: Boolean?,
    val fase: EtableringFase?,
    val erRegistrertINødvendigeOffentligeRegister: Boolean?,
) : VurderingInnhold {
    override fun toString() = "EtableringEgenVirksomhetInnhold"
}

data class VedtakslengdeInnhold(
    val begrunnelse: String,
    val sluttdato: LocalDate,
    val årsaker: List<VedtakslengdeÅrsak>,
    val vurdertManuelt: Boolean,
) : VurderingInnhold {
    override fun toString() = "VedtakslengdeInnhold"
}

data class ArbeidsevneInnhold(
    val begrunnelse: String,
    val arbeidsevne: Int,
) : VurderingInnhold {
    override fun toString() = "ArbeidsevneInnhold"
}

data class BeregningstidspunktInnhold(
    val begrunnelse: String,
    val nedsattArbeidsevneDato: LocalDate,
    val årsak: ÅrsakBeregningstidspunkt?,
    val ytterligereNedsattBegrunnelse: String?,
    val ytterligereNedsattArbeidsevneDato: LocalDate?,
    val ytterligereNedsattÅrsak: ÅrsakYtterligereNedsatt?,
) : VurderingInnhold {
    override fun toString() = "BeregningstidspunktInnhold"
}

data class YrkesskadeinntektInnhold(
    val begrunnelse: String,
    val referanse: String,
    val antattÅrligInntekt: BigDecimal,
    /** Yrkesskaden fra registeret som [referanse] peker på. Null hvis den ikke lenger finnes i grunnlaget. */
    val yrkesskade: YrkesskadeSakInnhold?,
) : VurderingInnhold {
    override fun toString() = "YrkesskadeinntektInnhold"
}

data class ManuellInntektInnhold(
    val begrunnelse: String,
    val år: Int,
    val beløp: BigDecimal?,
    val eøsBeløp: BigDecimal?,
    val ferdigLignetPGI: BigDecimal?,
) : VurderingInnhold {
    override fun toString() = "ManuellInntektInnhold"
}

data class BarnetilleggInnhold(
    val begrunnelse: String,
    val harForeldreAnsvar: Boolean,
    /** Besvares bare når brukeren har oppgitt fosterforelder-relasjon til barnet. */
    val erFosterforelder: Boolean?,
) : VurderingInnhold {
    override fun toString() = "BarnetilleggInnhold"
}

data class SoningInnhold(
    val begrunnelse: String,
    val skalOpphøre: Boolean,
) : VurderingInnhold {
    override fun toString() = "SoningInnhold"
}

data class HelseinstitusjonInnhold(
    val begrunnelse: String,
    val faarFriKostOgLosji: Boolean,
    val forsoergerEktefelle: Boolean?,
    val harFasteUtgifter: Boolean?,
) : VurderingInnhold {
    override fun toString() = "HelseinstitusjonInnhold"
}

data class Avslag11_27KravInnhold(
    val søknadsdokument: String?,
    val type: String,
    val søknadsdato: LocalDate?,
    val muligRettighetFra: LocalDate,
)

data class Avslag11_27Innhold(
    val begrunnelse: String,
    val harAnnenFullYtelse: Boolean,
    val brukersYtelse: Ytelse?,
    val brukersYtelseTom: LocalDate?,
    val harSykepengegrunnlagOver2G: Boolean?,
    val harArbeidsgiverSykepengerUtbetaling: Boolean?,
    val skalAvslås1127: Boolean?,
    /** Kravet vurderingen gjelder. Null når kravet ikke lenger er et gjeldende relevant krav. */
    val krav: Avslag11_27KravInnhold?,
) : VurderingInnhold {
    override fun toString() = "Avslag11_27Innhold"
}

data class SamordningGraderingYtelseInnhold(
    val ytelseType: Ytelse,
    val fom: LocalDate,
    val tom: LocalDate,
    val gradering: Int?,
    val kronesum: Double?,
)

data class SamordningGraderingInnhold(
    val begrunnelse: String,
    val ytelser: List<SamordningGraderingYtelseInnhold>,
) : VurderingInnhold {
    override fun toString() = "SamordningGraderingInnhold"
}

data class AndreStatligeYtelserPeriodeInnhold(
    val ytelse: AndreStatligeYtelser,
    val fom: LocalDate,
    val tom: LocalDate,
)

data class AndreStatligeYtelserInnhold(
    val begrunnelse: String,
    val perioder: List<AndreStatligeYtelserPeriodeInnhold>,
) : VurderingInnhold {
    override fun toString() = "AndreStatligeYtelserInnhold"
}

data class SykestipendPeriodeInnhold(
    val fom: LocalDate,
    val tom: LocalDate,
)

data class SykestipendInnhold(
    val begrunnelse: String,
    val perioder: List<SykestipendPeriodeInnhold>,
) : VurderingInnhold {
    override fun toString() = "SykestipendInnhold"
}

data class BarnepensjonPeriodeInnhold(
    val fom: LocalDate,
    val tom: LocalDate?,
    val månedsbeløp: Double,
)

data class BarnepensjonInnhold(
    val begrunnelse: String,
    val perioder: List<BarnepensjonPeriodeInnhold>,
) : VurderingInnhold {
    override fun toString() = "BarnepensjonInnhold"
}

data class SamordningUførePeriodeInnhold(
    val virkningstidspunkt: LocalDate,
    val uføregrad: Int,
)

data class SamordningUføreInnhold(
    val begrunnelse: String,
    val perioder: List<SamordningUførePeriodeInnhold>,
) : VurderingInnhold {
    override fun toString() = "SamordningUføreInnhold"
}

data class ArbeidsgiverPeriodeInnhold(
    val fom: LocalDate,
    val tom: LocalDate,
)

data class SamordningArbeidsgiverInnhold(
    val begrunnelse: String,
    val perioder: List<ArbeidsgiverPeriodeInnhold>,
) : VurderingInnhold {
    override fun toString() = "SamordningArbeidsgiverInnhold"
}

data class TjenestepensjonYtelseInnhold(
    val fom: LocalDate,
    val tom: LocalDate?,
    val ordning: String,
    val ytelse: YtelseTypeCode,
)

data class RefusjonskravInnhold(
    val begrunnelse: String,
    val skalEtterbetalingHoldesIgjen: Boolean,
    val ytelser: List<TjenestepensjonYtelseInnhold>,
) : VurderingInnhold {
    override fun toString() = "RefusjonskravInnhold"
}

data class InntektsbortfallInnhold(
    val begrunnelse: String,
    val rettTilUttak: Boolean,
) : VurderingInnhold {
    override fun toString() = "InntektsbortfallInnhold"
}

data class YrkesskadeInnhold(
    val begrunnelse: String,
    val erÅrsakssammenheng: Boolean,
    val andelAvNedsettelsen: Int?,
    val oppgittYrkesskadeISøknad: Boolean?,
    /** Alle yrkesskader fra registeret, slik saksbehandler så dem. [YrkesskadeSakInnhold.erTilknyttet] viser valget. */
    val yrkesskader: List<YrkesskadeSakInnhold>,
) : VurderingInnhold {
    override fun toString() = "YrkesskadeInnhold"
}

data class YrkesskadeSakInnhold(
    val ref: String,
    val erTilknyttet: Boolean,
    val kilde: String,
    val saksnummer: Int?,
    val skadedato: LocalDate?,
    val manuellYrkesskadeDato: LocalDate?,
    val vedtaksdato: LocalDate?,
    val skadeart: String?,
    val diagnose: String?,
    val skadekombinasjoner: List<SkadekombinasjonRegister>?,
    val skadekombinasjonerTekst: String?,
) {
    override fun toString() = "YrkesskadeSakInnhold"
}

internal fun ManuellVurderingForLovvalgMedlemskap.tilInnhold() = LovvalgMedlemskapInnhold(
    lovvalgBegrunnelse = lovvalg.begrunnelse,
    lovvalgsland = lovvalg.lovvalgsEØSLandEllerLandMedAvtale,
    medlemskapBegrunnelse = medlemskap?.begrunnelse,
    varMedlemIFolketrygd = medlemskap?.varMedlemIFolketrygd,
)

internal fun ManuellVurderingForForutgåendeMedlemskap.tilInnhold() = ForutgåendeMedlemskapInnhold(
    begrunnelse = begrunnelse,
    harForutgåendeMedlemskap = harForutgåendeMedlemskap,
    varMedlemMedNedsattArbeidsevne = varMedlemMedNedsattArbeidsevne,
    medlemMedUnntakAvMaksFemAar = medlemMedUnntakAvMaksFemAar,
)

internal fun OppholdskravPeriodisertVurdering.tilInnhold() = OppholdskravInnhold(
    begrunnelse = begrunnelse,
    oppfylt = oppfylt,
    land = land,
)

internal fun SykepengerVurdering.tilInnhold() = SykepengeerstatningInnhold(
    begrunnelse = begrunnelse,
    harRettPå = harRettPå,
    grunn = grunn,
)

internal fun Sykdomsvurdering.tilInnhold() = SykdomInnhold(
    begrunnelse = begrunnelse,
    harSkadeSykdomEllerLyte = harSkadeSykdomEllerLyte,
    harNedsattArbeidsevne = harNedsattArbeidsevne,
    erSkadeSykdomEllerLyteVesentligdel = erSkadeSykdomEllerLyteVesentligdel,
    erNedsettelseIArbeidsevneMerEnnHalvparten = erNedsettelseIArbeidsevneMerEnnHalvparten,
    erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense,
    yrkesskadeBegrunnelse = yrkesskadeBegrunnelse,
    kodeverk = diagnose?.kodeverk,
    hoveddiagnose = diagnose?.hoveddiagnose,
    bidiagnoser = diagnose?.bidiagnoser.orEmpty(),
)

internal fun Bistandsvurdering.tilInnhold() = BistandInnhold(
    begrunnelse = begrunnelse,
    erBehovForAktivBehandling = erBehovForAktivBehandling,
    erBehovForArbeidsrettetTiltak = erBehovForArbeidsrettetTiltak,
    erBehovForAnnenOppfølging = erBehovForAnnenOppfølging,
    overgangBegrunnelse = overgangBegrunnelse,
    skalVurdereAapIOvergangTilArbeid = skalVurdereAapIOvergangTilArbeid,
)

internal fun StudentVurdering.tilInnhold() = StudentInnhold(
    begrunnelse = begrunnelse,
    harAvbruttStudie = harAvbruttStudie,
    godkjentStudieAvLånekassen = godkjentStudieAvLånekassen,
    avbruttPgaSykdomEllerSkade = avbruttPgaSykdomEllerSkade,
    harBehovForBehandling = harBehovForBehandling,
    avbruttStudieDato = avbruttStudieDato,
    avbruddMerEnn6Måneder = avbruddMerEnn6Måneder,
    kodeverk = diagnose?.kodeverk,
    hoveddiagnose = diagnose?.hoveddiagnose,
    bidiagnoser = diagnose?.bidiagnoser.orEmpty(),
)

internal fun OvergangArbeidVurdering.tilInnhold() = OvergangArbeidInnhold(
    begrunnelse = begrunnelse,
    brukerRettPåAAP = brukerRettPåAAP,
)

internal fun OvergangUføreVurdering.tilInnhold() = OvergangUføreInnhold(
    begrunnelse = begrunnelse,
    brukerHarSøktOmUføretrygd = brukerHarSøktOmUføretrygd,
    brukerHarFåttVedtakOmUføretrygd = brukerHarFåttVedtakOmUføretrygd,
    brukerRettPåAAP = brukerRettPåAAP,
)

internal fun Yrkesskadevurdering.tilInnhold(registrerte: Yrkesskader?, oppgittISøknad: Boolean?) = YrkesskadeInnhold(
    begrunnelse = begrunnelse,
    erÅrsakssammenheng = erÅrsakssammenheng,
    andelAvNedsettelsen = andelAvNedsettelsen?.prosentverdi(),
    oppgittYrkesskadeISøknad = oppgittISøknad,
    yrkesskader = registrerte?.yrkesskader.orEmpty().map { skade ->
        val relevantSak = relevanteSaker.firstOrNull { it.referanse == skade.ref }
        YrkesskadeSakInnhold(
            ref = skade.ref,
            erTilknyttet = relevantSak != null,
            kilde = skade.kildesystem,
            saksnummer = skade.saksnummer,
            skadedato = skade.skadedato,
            manuellYrkesskadeDato = relevantSak?.manuellYrkesskadeDato,
            vedtaksdato = skade.vedtaksdato,
            skadeart = skade.skadeart,
            diagnose = skade.diagnose,
            skadekombinasjoner = skade.skadekombinasjoner,
            skadekombinasjonerTekst = skade.skadekombinasjonerTekst,
        )
    },
)

internal fun Fritaksvurdering.tilInnhold() = FritakMeldepliktInnhold(begrunnelse, harFritak)

internal fun ArbeidsopptrappingVurdering.tilInnhold() =
    ArbeidsopptrappingInnhold(begrunnelse, reellMulighetTilOpptrapping, rettPaaAAPIOpptrapping)

internal fun EtableringEgenVirksomhetVurdering.tilInnhold() = EtableringEgenVirksomhetInnhold(
    begrunnelse = begrunnelse,
    virksomhetNavn = virksomhetNavn,
    foreliggerFagligVurdering = foreliggerFagligVurdering,
    jobberBrukerAktivMedVirksomheten = jobberBrukerAktivMedVirksomheten,
    virksomhetErNy = virksomhetErNy,
    brukerEierVirksomheten = brukerEierVirksomheten,
    kanFøreTilSelvforsørget = kanFøreTilSelvforsørget,
    fase = fase,
    erRegistrertINødvendigeOffentligeRegister = erRegistrertINødvendigeOffentligeRegister,
)

internal fun VedtakslengdeVurdering.tilInnhold() = VedtakslengdeInnhold(begrunnelse, sluttdato, årsaker, vurdertManuelt)


internal fun ArbeidsevneVurdering.tilInnhold() = ArbeidsevneInnhold(begrunnelse, arbeidsevne.prosentverdi())

internal fun BeregningstidspunktVurdering.tilInnhold() = BeregningstidspunktInnhold(
    begrunnelse = begrunnelse,
    nedsattArbeidsevneDato = nedsattArbeidsevneEllerStudieevneDato,
    årsak = årsak,
    ytterligereNedsattBegrunnelse = ytterligereNedsattBegrunnelse,
    ytterligereNedsattArbeidsevneDato = ytterligereNedsattArbeidsevneDato,
    ytterligereNedsattÅrsak = ytterligereNedsattÅrsak,
)

internal fun YrkesskadeBeløpVurdering.tilInnhold(registrerte: Yrkesskader?) = YrkesskadeinntektInnhold(
    begrunnelse = begrunnelse,
    referanse = referanse,
    antattÅrligInntekt = antattÅrligInntekt.verdi,
    yrkesskade = registrerte?.yrkesskader.orEmpty().firstOrNull { it.ref == referanse }?.let { skade ->
        YrkesskadeSakInnhold(
            ref = skade.ref,
            erTilknyttet = true,
            kilde = skade.kildesystem,
            saksnummer = skade.saksnummer,
            skadedato = skade.skadedato,
            manuellYrkesskadeDato = null,
            vedtaksdato = skade.vedtaksdato,
            skadeart = skade.skadeart,
            diagnose = skade.diagnose,
            skadekombinasjoner = skade.skadekombinasjoner,
            skadekombinasjonerTekst = skade.skadekombinasjonerTekst,
        )
    },
)

internal fun ManuellInntektVurdering.tilInnhold() =
    ManuellInntektInnhold(begrunnelse, år.value, belop?.verdi, eøsBeløp?.verdi, ferdigLignetPGI?.verdi)

internal fun InntektsbortfallVurdering.tilInnhold() = InntektsbortfallInnhold(begrunnelse, rettTilUttak)

internal fun ForeldreansvarVurdering.tilInnhold() =
    BarnetilleggInnhold(begrunnelse, harForeldreAnsvar, erFosterforelder)

internal fun Soningsvurdering.tilInnhold() = SoningInnhold(begrunnelse, skalOpphøre)

internal fun HelseinstitusjonVurdering.tilInnhold() =
    HelseinstitusjonInnhold(begrunnelse, faarFriKostOgLosji, forsoergerEktefelle, harFasteUtgifter)

internal fun Avslag11_27Vurdering.tilInnhold(krav: RelevantKrav?) = Avslag11_27Innhold(
    begrunnelse = begrunnelse,
    harAnnenFullYtelse = harAnnenFullYtelse,
    brukersYtelse = brukersYtelse,
    brukersYtelseTom = brukersYtelseTom,
    harSykepengegrunnlagOver2G = harSykepengegrunnlagOver2G,
    harArbeidsgiverSykepengerUtbetaling = harArbeidsgiverSykepengerUtbetaling,
    skalAvslås1127 = skalAvslås1127,
    krav = when (krav) {
        is RelevantSøknadKrav -> Avslag11_27KravInnhold(
            krav.journalpostId.identifikator, KravType.RELEVANT_KRAV.name, krav.søknadsdato.dato, krav.muligRettFra
        )

        is RelevantMigrertKrav -> Avslag11_27KravInnhold(
            null, KravType.MIGRERT_KRAV.name, null, krav.muligRettFra
        )

        null -> null
    },
)
