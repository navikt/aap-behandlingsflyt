package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.behandling.inntektsbortfall.InntektsbortfallRepository
import no.nav.aap.behandlingsflyt.behandling.lovvalg.ForutgåendeMedlemskapGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.LovvalgMedlemskapGrunnlag
import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravGrunnlag
import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravGrunnlagRepository
import no.nav.aap.behandlingsflyt.behandling.underveis.regler.ÅrMedHverdager
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.EØSLandEllerLandMedAvtale
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.ForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.LovvalgMedlemskapRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.InntektsbortfallVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Diagnose
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerErstatningGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerGrunn
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeÅrsak
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.meldeplikt.MeldepliktOverstyringStatus
import no.nav.aap.meldeplikt.OverstyringMeldepliktGrunnlag
import no.nav.aap.meldeplikt.OverstyringMeldepliktRepository
import no.nav.aap.student.StudentGrunnlag
import no.nav.aap.student.StudentRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerErstatningRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.gjeldendeVurderinger as gjeldendePeriodiserteVurderinger
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Prosent
import java.time.LocalDate

internal fun vilkårSjekker(repositoryProvider: RepositoryProvider): Map<Definisjon, EndretSjekk<*>> =
    mapOf(
        Definisjon.AVKLAR_STUDENT to repositoryProvider.provide<StudentRepository>()
            .sjekk { it.studentFaginnhold() },
        Definisjon.AVKLAR_STUDENT_V2 to repositoryProvider.provide<StudentRepository>()
            .sjekk { it.studentFaginnhold() },
        Definisjon.OVERSTYR_IKKE_OPPFYLT_MELDEPLIKT to repositoryProvider.provide<OverstyringMeldepliktRepository>()
            .sjekk { it.meldepliktFaginnhold() },
        Definisjon.AVKLAR_VEDTAKSLENGDE to repositoryProvider.provide<VedtakslengdeRepository>()
            .sjekk { it.vedtakslengdeFaginnhold() },
        Definisjon.VURDER_INNTEKTSBORTFALL to repositoryProvider.provide<InntektsbortfallRepository>()
            .sjekk { it.inntektsbortfallFaginnhold() },
        Definisjon.AVKLAR_SYKEPENGEERSTATNING to repositoryProvider.provide<SykepengerErstatningRepository>()
            .sjekk { it.sykepengerFaginnhold() },
        Definisjon.AVKLAR_YRKESSKADE to repositoryProvider.provide<SykdomRepository>()
            .sjekk { it.yrkesskadeFaginnhold() },
        Definisjon.AVKLAR_OPPHOLDSKRAV to repositoryProvider.provide<OppholdskravGrunnlagRepository>()
            .sjekk { it.oppholdskravFaginnhold() },
        Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP to repositoryProvider.provide<LovvalgMedlemskapRepository>()
            .sjekk { it.lovvalgFaginnhold(overstyrt = false) },
        Definisjon.MANUELL_OVERSTYRING_LOVVALG to repositoryProvider.provide<LovvalgMedlemskapRepository>()
            .sjekk { it.lovvalgFaginnhold(overstyrt = true) },
        Definisjon.AVKLAR_FORUTGÅENDE_MEDLEMSKAP to repositoryProvider.provide<ForutgåendeMedlemskapRepository>()
            .sjekk { it.forutgåendeFaginnhold(overstyrt = false) },
        Definisjon.MANUELL_OVERSTYRING_MEDLEMSKAP to repositoryProvider.provide<ForutgåendeMedlemskapRepository>()
            .sjekk { it.forutgåendeFaginnhold(overstyrt = true) },
    )

private data class StudentVurderingsinnhold(
    val begrunnelse: String,
    val harAvbruttStudie: Boolean,
    val godkjentStudieAvLånekassen: Boolean?,
    val avbruttPgaSykdomEllerSkade: Boolean?,
    val harBehovForBehandling: Boolean?,
    val avbruttStudieDato: LocalDate?,
    val avbruddMerEnn6Måneder: Boolean?,
    val diagnose: Diagnose?,
)

private fun StudentGrunnlag?.studentFaginnhold() =
    this?.somStudenttidslinje()?.tilFaginnhold { vurdering ->
        StudentVurderingsinnhold(
            begrunnelse = vurdering.begrunnelse,
            harAvbruttStudie = vurdering.harAvbruttStudie,
            godkjentStudieAvLånekassen = vurdering.godkjentStudieAvLånekassen,
            avbruttPgaSykdomEllerSkade = vurdering.avbruttPgaSykdomEllerSkade,
            harBehovForBehandling = vurdering.harBehovForBehandling,
            avbruttStudieDato = vurdering.avbruttStudieDato,
            avbruddMerEnn6Måneder = vurdering.avbruddMerEnn6Måneder,
            diagnose = vurdering.diagnose,
        )
    }

private data class MeldepliktFaginnhold(
    val begrunnelse: String,
    val status: MeldepliktOverstyringStatus,
)

private fun OverstyringMeldepliktGrunnlag?.meldepliktFaginnhold() =
    this?.tilTidslinje()?.tilFaginnhold { vurdering ->
        MeldepliktFaginnhold(
            begrunnelse = vurdering.begrunnelse,
            status = vurdering.meldepliktOverstyringStatus,
        )
    }

private data class VedtakslengdeFaginnhold(
    val sluttdato: LocalDate,
    val utvidetMed: ÅrMedHverdager,
    val årsaker: Set<VedtakslengdeÅrsak>,
    val begrunnelse: String,
)

private fun VedtakslengdeGrunnlag?.vedtakslengdeFaginnhold(): VedtakslengdeFaginnhold? =
    this?.gjeldendeVurdering()?.let { vurdering ->
        VedtakslengdeFaginnhold(
            sluttdato = vurdering.sluttdato,
            utvidetMed = vurdering.utvidetMed,
            årsaker = vurdering.årsaker.toSet(),
            begrunnelse = vurdering.begrunnelse,
        )
    }

private data class InntektsbortfallFaginnhold(
    val begrunnelse: String,
    val rettTilUttak: Boolean,
)

private fun InntektsbortfallVurdering?.inntektsbortfallFaginnhold(): InntektsbortfallFaginnhold? =
    this?.let { InntektsbortfallFaginnhold(begrunnelse, rettTilUttak) }

private data class SykepengerFaginnhold(
    val begrunnelse: String,
    val harRettPå: Boolean,
    val grunn: SykepengerGrunn?,
)

private fun SykepengerErstatningGrunnlag?.sykepengerFaginnhold() =
    this?.vurderinger?.gjeldendePeriodiserteVurderinger()?.tilFaginnhold { vurdering ->
        SykepengerFaginnhold(
            begrunnelse = vurdering.begrunnelse,
            harRettPå = vurdering.harRettPå,
            grunn = vurdering.grunn,
        )
    }

private data class YrkesskadeFaginnhold(
    val begrunnelse: String,
    val relevanteSaker: List<YrkesskadeSakFaginnhold>,
    val erÅrsakssammenheng: Boolean,
    val andelAvNedsettelsen: Prosent?,
)

private data class YrkesskadeSakFaginnhold(
    val referanse: String,
    val manuellYrkesskadeDato: LocalDate?,
)

private fun SykdomGrunnlag?.yrkesskadeFaginnhold(): YrkesskadeFaginnhold? =
    this?.yrkesskadevurdering?.let { vurdering ->
        YrkesskadeFaginnhold(
            begrunnelse = vurdering.begrunnelse,
            relevanteSaker = vurdering.relevanteSaker
                .map { YrkesskadeSakFaginnhold(it.referanse, it.manuellYrkesskadeDato) }
                .sortedWith(
                    compareBy(
                        YrkesskadeSakFaginnhold::referanse,
                        YrkesskadeSakFaginnhold::manuellYrkesskadeDato
                    )
                ),
            erÅrsakssammenheng = vurdering.erÅrsakssammenheng,
            andelAvNedsettelsen = vurdering.andelAvNedsettelsen,
        )
    }

private data class OppholdskravFaginnhold(
    val land: String?,
    val oppfylt: Boolean,
    val begrunnelse: String,
)

private fun OppholdskravGrunnlag?.oppholdskravFaginnhold() =
    this?.tidslinje()?.tilFaginnhold { vurdering ->
        OppholdskravFaginnhold(
            land = vurdering.land,
            oppfylt = vurdering.oppfylt,
            begrunnelse = vurdering.begrunnelse,
        )
    }

private data class LovvalgFaginnhold(
    val lovvalgsland: EØSLandEllerLandMedAvtale,
    val lovvalgBegrunnelse: String,
    val varMedlemIFolketrygd: Boolean?,
    val medlemskapBegrunnelse: String?,
)

private fun LovvalgMedlemskapGrunnlag?.lovvalgFaginnhold(overstyrt: Boolean) =
    this?.vurderinger.orEmpty()
        .filter { it.overstyrt == overstyrt }
        .gjeldendePeriodiserteVurderinger()
        .tilFaginnhold { vurdering ->
            LovvalgFaginnhold(
                lovvalgsland = vurdering.lovvalg.lovvalgsEØSLandEllerLandMedAvtale,
                lovvalgBegrunnelse = vurdering.lovvalg.begrunnelse,
                varMedlemIFolketrygd = vurdering.medlemskap?.varMedlemIFolketrygd,
                medlemskapBegrunnelse = vurdering.medlemskap?.begrunnelse,
            )
        }

private data class ForutgåendeFaginnhold(
    val begrunnelse: String,
    val harForutgåendeMedlemskap: Boolean,
    val varMedlemMedNedsattArbeidsevne: Boolean?,
    val medlemMedUnntakAvMaksFemAar: Boolean?,
)

private fun ForutgåendeMedlemskapGrunnlag?.forutgåendeFaginnhold(overstyrt: Boolean) =
    this?.vurderinger.orEmpty()
        .filter { it.overstyrt == overstyrt }
        .gjeldendePeriodiserteVurderinger()
        .tilFaginnhold { vurdering ->
            ForutgåendeFaginnhold(
                begrunnelse = vurdering.begrunnelse,
                harForutgåendeMedlemskap = vurdering.harForutgåendeMedlemskap,
                varMedlemMedNedsattArbeidsevne = vurdering.varMedlemMedNedsattArbeidsevne,
                medlemMedUnntakAvMaksFemAar = vurdering.medlemMedUnntakAvMaksFemAar,
            )
        }

private data class PeriodisertFaginnhold<F>(
    val periode: Periode,
    val faginnhold: F,
)

private fun <T, F> Tidslinje<T>.tilFaginnhold(projiser: (T) -> F): List<PeriodisertFaginnhold<F>>? =
    Tidslinje(segmenter().map { Segment(it.periode, projiser(it.verdi)) })
        .komprimer()
        .segmenter()
        .map { PeriodisertFaginnhold(it.periode, it.verdi) }
        .takeIf { it.isNotEmpty() }
