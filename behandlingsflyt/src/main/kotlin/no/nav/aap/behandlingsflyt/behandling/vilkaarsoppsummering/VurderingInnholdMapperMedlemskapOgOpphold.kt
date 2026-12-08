package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravPeriodisertVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForLovvalgMedlemskap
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

internal fun HelseinstitusjonVurdering.tilInnhold() =
    HelseinstitusjonInnhold(begrunnelse, faarFriKostOgLosji, forsoergerEktefelle, harFasteUtgifter)
