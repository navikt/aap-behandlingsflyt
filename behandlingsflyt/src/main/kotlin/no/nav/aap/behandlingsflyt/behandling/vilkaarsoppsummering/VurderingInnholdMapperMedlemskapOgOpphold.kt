package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.institusjonsopphold.SammenhengendeOppholdGruppe
import no.nav.aap.behandlingsflyt.behandling.institusjonsopphold.grupperSammenhengendeOppholdSegmenter
import no.nav.aap.behandlingsflyt.behandling.institusjonsopphold.lagOppholdId
import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravPeriodisertVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForLovvalgMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.institusjon.HelseinstitusjonVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.institusjon.Soningsvurdering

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

internal fun Soningsvurdering.tilInnhold() = SoningInnhold(begrunnelse, skalOpphøre)

internal fun HelseinstitusjonVurdering.tilInnhold(oppholdsgrupper: List<SammenhengendeOppholdGruppe> = emptyList()) =
    HelseinstitusjonInnhold(
        begrunnelse, faarFriKostOgLosji, forsoergerEktefelle, harFasteUtgifter,
        opphold = finnOpphold(oppholdsgrupper)?.tilInnhold()
    )

internal fun InstitusjonsoppholdGrunnlag?.helseoppholdsgrupper(): List<SammenhengendeOppholdGruppe> =
    grupperSammenhengendeOppholdSegmenter(
        this?.oppholdene?.opphold.orEmpty().filter { it.verdi.type == Institusjonstype.HS }
    )

/** Samme kobling som institusjonsopphold-steget: oppholdId, deretter overlapp, deretter nærmeste opphold før. */
private fun HelseinstitusjonVurdering.finnOpphold(grupper: List<SammenhengendeOppholdGruppe>) =
    grupper.firstOrNull { gruppe ->
        oppholdId != null && gruppe.elementer.any { lagOppholdId(it.verdi.navn, it.periode.fom) == oppholdId }
    }
        ?: grupper.firstOrNull { it.periode.overlapper(periode) }
        ?: grupper.filter { it.periode.tom <= periode.fom }.maxByOrNull { it.periode.tom }

private fun SammenhengendeOppholdGruppe.tilInnhold() = HelseinstitusjonOppholdInnhold(
    oppholdFra = elementer.first().periode.fom,
    avsluttetDato = elementer.last().periode.tom,
    delperioder = elementer.map { HelseinstitusjonDelperiodeInnhold(it.verdi.navn, it.periode.fom, it.periode.tom) },
)
