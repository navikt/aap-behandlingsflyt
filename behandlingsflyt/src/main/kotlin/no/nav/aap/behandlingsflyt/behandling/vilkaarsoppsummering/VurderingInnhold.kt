package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import com.fasterxml.jackson.annotation.JsonTypeInfo
import no.nav.aap.behandlingsflyt.behandling.samordning.Ytelse
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.EØSLandEllerLandMedAvtale
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Brudd
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Grunn
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.andrestatligeytelservurdering.AndreStatligeYtelser
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.YtelseTypeCode
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.Hjemmel
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.KlageInnstilling
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.yrkesskade.SkadekombinasjonRegister
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakBeregningstidspunkt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakYtterligereNedsatt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EierVirksomhet
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EtableringFase
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.UføreSøknadVedtakResultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.ArbeidsevneNedsattValg
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerGrunn
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendringstype
import no.nav.aap.meldeplikt.MeldepliktOverstyringStatus
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Det saksbehandler har besvart i en vurdering. Vurderinger med flere spørsmål og svar har egen type,
 * mens vurderinger med bare begrunnelse bruker [TekstInnhold].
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

data class MeldepliktOverstyringInnhold(
    val begrunnelse: String,
    val status: MeldepliktOverstyringStatus,
) : VurderingInnhold {
    override fun toString() = "MeldepliktOverstyringInnhold"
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
    /** Null når toggelen VedtakslengdeBeslutninger er av. */
    val endring: Vedtakslengdeendringstype? = null,
    /** Sluttdatoen som gjaldt før vurderingen. Null for den første, og når toggelen er av. */
    val forrigeSluttdato: LocalDate? = null,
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
    val erFosterforelder: Boolean?,
    val ident: String?,
    val navn: String?,
    val fødselsdato: LocalDate?,
    /** Barnet finnes i folkeregisteret. Ellers er det oppgitt i søknaden eller lagt til av saksbehandler. */
    val erFolkeregisterbarn: Boolean,
) : VurderingInnhold {
    override fun toString() = "BarnetilleggInnhold"
}

data class SoningInnhold(
    val begrunnelse: String,
    val skalOpphøre: Boolean,
) : VurderingInnhold {
    override fun toString() = "SoningInnhold"
}

data class HelseinstitusjonDelperiodeInnhold(
    val institusjonsnavn: String,
    val fom: LocalDate,
    val tom: LocalDate,
)

/** Sammenhengende opphold vurderingen gjelder for, slik det vises i institusjonsopphold-steget. */
data class HelseinstitusjonOppholdInnhold(
    val oppholdFra: LocalDate,
    val avsluttetDato: LocalDate,
    val delperioder: List<HelseinstitusjonDelperiodeInnhold>,
)

data class HelseinstitusjonInnhold(
    val begrunnelse: String,
    val faarFriKostOgLosji: Boolean,
    val forsoergerEktefelle: Boolean?,
    val harFasteUtgifter: Boolean?,
    val opphold: HelseinstitusjonOppholdInnhold? = null,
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

data class InntektsbortfallGrunnlagInnhold(
    val alder: Int,
    val under62ÅrVedSøknadstidspunkt: Boolean,
    val inntektSiste3ÅrGverdi: BigDecimal,
    val inntektSiste3ÅrOver3G: Boolean,
    val inntektSisteÅrGverdi: BigDecimal,
    val inntektSisteÅrOver1G: Boolean,
)

data class InntektsbortfallInnhold(
    val begrunnelse: String,
    val rettTilUttak: Boolean,
    val grunnlag: InntektsbortfallGrunnlagInnhold? = null,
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

data class FormkravInnhold(
    val begrunnelse: String,
    val erBrukerPart: Boolean,
    val erFristOverholdt: Boolean,
    val likevelBehandles: Boolean?,
    val erKonkret: Boolean,
    val erSignert: Boolean,
) : VurderingInnhold {
    override fun toString() = "FormkravInnhold"
}

data class KlagevurderingKontorInnhold(
    val begrunnelse: String,
    val notat: String?,
    val innstilling: KlageInnstilling,
    val vilkårSomOpprettholdes: List<Hjemmel>,
    val vilkårSomOmgjøres: List<Hjemmel>,
) : VurderingInnhold {
    override fun toString() = "KlagevurderingKontorInnhold"
}

data class KlagevurderingNayInnhold(
    val begrunnelse: String,
    val notat: String?,
    val innstilling: KlageInnstilling,
    val vilkårSomOpprettholdes: List<Hjemmel>,
    val vilkårSomOmgjøres: List<Hjemmel>,
) : VurderingInnhold {
    override fun toString() = "KlagevurderingNayInnhold"
}

/** Gjelder fra og med [Periodevurdering.fom] til neste vurdering. */
data class Aktivitetsplikt11_7Innhold(
    val begrunnelse: String,
    val erOppfylt: Boolean,
    val utfall: Utfall?,
    val skalIgnorereVarselFrist: Boolean,
) : VurderingInnhold {
    override fun toString() = "Aktivitetsplikt11_7Innhold"
}

/** Ett brudd på én dato, så perioden i [Periodevurdering] er bare denne datoen. */
data class Aktivitetsplikt11_9Innhold(
    val begrunnelse: String,
    val dato: LocalDate,
    val grunn: Grunn,
    val brudd: Brudd,
) : VurderingInnhold {
    override fun toString() = "Aktivitetsplikt11_9Innhold"
}
