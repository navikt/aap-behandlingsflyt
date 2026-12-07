package no.nav.aap.behandlingsflyt.behandling.lovvalg

import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.utenlandsopphold.UtenlandsOppholdData
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.MedlemskapUnntakGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningMedHistorikkGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.gjeldendeVurderinger
import no.nav.aap.komponenter.tidslinje.Tidslinje

/**
 * Registerdata og søknadsdata som delvurderingene av forutgående medlemskap utledes fra.
 * Inneholder ingen vurderinger.
 */
data class ForutgåendeMedlemskapRegisterOgSøknadGrunnlag(
    val medlemskapUnntakGrunnlag: MedlemskapUnntakGrunnlag?,
    val inntekterINorgeGrunnlag: InntekterINorgeRegisterGrunnlag?,
    val arbeiderINorgeGrunnlag: List<ArbeidINorgeGrunnlag>,
    val personopplysningGrunnlag: PersonopplysningMedHistorikkGrunnlag?,
    val nyeSoknadGrunnlag: UtenlandsOppholdData?
) {
    companion object {
        fun fra(
            forutgåendeMedlemskapGrunnlag: ForutgåendeMedlemskapGrunnlag?,
            personopplysningGrunnlag: PersonopplysningMedHistorikkGrunnlag?,
            nyeSoknadGrunnlag: UtenlandsOppholdData?
        ) = ForutgåendeMedlemskapRegisterOgSøknadGrunnlag(
            medlemskapUnntakGrunnlag = forutgåendeMedlemskapGrunnlag?.registerGrunnlag?.medlemskapUnntakGrunnlag,
            inntekterINorgeGrunnlag = forutgåendeMedlemskapGrunnlag?.registerGrunnlag?.inntekterINorgeGrunnlag,
            arbeiderINorgeGrunnlag = forutgåendeMedlemskapGrunnlag?.registerGrunnlag?.arbeiderINorgeGrunnlag.orEmpty(),
            personopplysningGrunnlag = personopplysningGrunnlag,
            nyeSoknadGrunnlag = nyeSoknadGrunnlag
        )
    }
}

/**
 * Grunnlaget for forutgående medlemskap: registerdata og manuelle vurderinger.
 */
data class ForutgåendeMedlemskapFaktaGrunnlag(
    val register: ForutgåendeMedlemskapRegisterOgSøknadGrunnlag,
    val manuelleVurderinger: List<ManuellVurderingForForutgåendeMedlemskap>,
    val delvurderinger: List<ForutgåendeDelvurderingerGrunnlag> = emptyList(),
) : Faktagrunnlag {
    fun gjeldendeManuelleVurderinger(): Tidslinje<ManuellVurderingForForutgåendeMedlemskap> {
        return manuelleVurderinger.gjeldendeVurderinger()
    }

    companion object {
        fun fra(
            forutgåendeMedlemskapGrunnlag: ForutgåendeMedlemskapGrunnlag?,
            personopplysningGrunnlag: PersonopplysningMedHistorikkGrunnlag?,
            nyeSoknadGrunnlag: UtenlandsOppholdData?,
            delvurderinger: List<ForutgåendeDelvurderingerGrunnlag> = emptyList(),
        ) = ForutgåendeMedlemskapFaktaGrunnlag(
            register = ForutgåendeMedlemskapRegisterOgSøknadGrunnlag.fra(
                forutgåendeMedlemskapGrunnlag, personopplysningGrunnlag, nyeSoknadGrunnlag
            ),
            manuelleVurderinger = forutgåendeMedlemskapGrunnlag?.vurderinger.orEmpty(),
            delvurderinger = delvurderinger,
        )
    }
}

data class ForutgåendeMedlemskapGrunnlag(
    val registerGrunnlag: ForutgåendeMedlemskapRegisterGrunnlag,
    val vurderinger: List<ManuellVurderingForForutgåendeMedlemskap>,
) {
    fun gjeldendeVurderinger(): Tidslinje<ManuellVurderingForForutgåendeMedlemskap> {
        return vurderinger.gjeldendeVurderinger()
    }
}

data class ForutgåendeMedlemskapRegisterGrunnlag(
    val medlemskapUnntakGrunnlag: MedlemskapUnntakGrunnlag?,
    val inntekterINorgeGrunnlag: InntekterINorgeRegisterGrunnlag,
    val arbeiderINorgeGrunnlag: List<ArbeidINorgeGrunnlag>,
)
