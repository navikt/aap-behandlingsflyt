package no.nav.aap.behandlingsflyt.behandling.forutgåendemedlemskap.grunnlag

import no.nav.aap.behandlingsflyt.PeriodiserteVurderingerDto
import no.nav.aap.behandlingsflyt.VurderingDto
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.KanBehandlesAutomatiskVurdering
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurderingerMetaResponse
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvService
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForForutgåendeMedlemskap
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.komponenter.type.Periode
import java.time.LocalDate


data class PeriodisertForutgåendeMedlemskapGrunnlagResponse(
    override val harTilgangTilÅSaksbehandle: Boolean,
    override val sisteVedtatteVurderinger: List<PeriodisertManuellVurderingForForutgåendeMedlemskapResponse>,
    override val nyeVurderinger: List<PeriodisertManuellVurderingForForutgåendeMedlemskapResponse>,
    override val kanVurderes: List<Periode>,
    override val ikkeRelevantePerioder: List<Periode>,
    override val behøverVurderinger: List<Periode>,
    val overstyrt: Boolean = false,
    val delvurderinger: List<ForutgåendeDelvurderingForKravResponse>
) : PeriodiserteVurderingerDto<PeriodisertManuellVurderingForForutgåendeMedlemskapResponse>

data class ForutgåendeDelvurderingForKravResponse(
    val relevantDato: LocalDate,
    val delvurdering: KanBehandlesAutomatiskVurdering
)

fun ForutgåendeDelvurderingerGrunnlag.tilDelvurderingForKrav() =
    ForutgåendeDelvurderingForKravResponse(relevantDato = relevantDato, delvurdering = vurdering())

fun List<ForutgåendeDelvurderingerGrunnlag>.delvurderingForVurdering(
    vurderingFom: LocalDate
): KanBehandlesAutomatiskVurdering? =
    filter { !it.relevantDato.isAfter(vurderingFom) }
        .maxByOrNull { it.relevantDato }
        ?.vurdering()

data class PeriodisertManuellVurderingForForutgåendeMedlemskapResponse(
    override val fom: LocalDate,
    override val tom: LocalDate?,
    override val vurderingerMeta: VurderingerMetaResponse,
    val begrunnelse: String,
    val harForutgåendeMedlemskap: Boolean,
    val varMedlemMedNedsattArbeidsevne: Boolean?,
    val medlemMedUnntakAvMaksFemAar: Boolean?,
    val overstyrt: Boolean = false,
    val delvurderinger: KanBehandlesAutomatiskVurdering? = null,
) : VurderingDto

fun ManuellVurderingForForutgåendeMedlemskap.toResponse(
    vurdertAvService: VurdertAvService,
    fom: LocalDate = this.fom,
    tom: LocalDate? = this.tom,
    delvurderinger: KanBehandlesAutomatiskVurdering? = null,
) =
    PeriodisertManuellVurderingForForutgåendeMedlemskapResponse(
        fom = fom,
        tom = tom,
        vurderingerMeta = vurdertAvService.byggVurderingerMeta(
            definisjon = if (overstyrt) Definisjon.MANUELL_OVERSTYRING_MEDLEMSKAP else Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP,
            behandlingId = vurdertIBehandling,
            vurdertAv = vurdertAvService.medNavnOgEnhet(vurdertAv, vurdertTidspunkt.toLocalDate()),
        ),
        begrunnelse = begrunnelse,
        harForutgåendeMedlemskap = harForutgåendeMedlemskap,
        varMedlemMedNedsattArbeidsevne = varMedlemMedNedsattArbeidsevne,
        medlemMedUnntakAvMaksFemAar = medlemMedUnntakAvMaksFemAar,
        overstyrt = overstyrt,
        delvurderinger = delvurderinger
    )