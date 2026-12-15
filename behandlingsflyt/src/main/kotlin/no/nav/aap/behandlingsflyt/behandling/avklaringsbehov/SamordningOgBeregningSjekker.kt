package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.andrestatligeytelservurdering.SamordningAndreStatligeYtelserRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.arbeidsgiver.SamordningArbeidsgiverRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.uførevurdering.SamordningUføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt.ManuellInntektGrunnlagRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.barnepensjon.BarnepensjonRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.refusjonskrav.TjenestepensjonRefusjonsKravVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.student.sykestipend.SykestipendRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.LocalDate
import java.time.Year

internal fun samordningOgBeregningSjekker(
    repositoryProvider: RepositoryProvider
): Map<Definisjon, EndretSjekk<*>> =
    mapOf(
        Definisjon.AVKLAR_SAMORDNING_SYKESTIPEND to repositoryProvider
            .provide<SykestipendRepository>()
            .sjekk { grunnlag ->
                grunnlag?.vurdering?.let { it.begrunnelse to it.perioder }
            },
        Definisjon.AVKLAR_SAMORDNING_GRADERING to repositoryProvider
            .provide<SamordningVurderingRepository>()
            .sjekk { grunnlag ->
                grunnlag?.let { it.begrunnelse to it.vurderinger }
            },
        Definisjon.AVKLAR_SAMORDNING_UFØRE to repositoryProvider
            .provide<SamordningUføreRepository>()
            .sjekk { grunnlag ->
                grunnlag?.vurdering?.let { it.begrunnelse to it.vurderingPerioder }
            },
        Definisjon.SAMORDNING_ANDRE_STATLIGE_YTELSER to repositoryProvider
            .provide<SamordningAndreStatligeYtelserRepository>()
            .sjekk { grunnlag ->
                grunnlag?.vurdering?.let {
                    Triple(it.begrunnelse, it.vurderingPerioder, it.historiskePerioder)
                }
            },
        Definisjon.SAMORDNING_ARBEIDSGIVER to repositoryProvider
            .provide<SamordningArbeidsgiverRepository>()
            .sjekk { grunnlag ->
                grunnlag?.vurdering?.let { it.begrunnelse to it.perioder }
            },
        Definisjon.SAMORDNING_BARNEPENSJON to repositoryProvider
            .provide<BarnepensjonRepository>()
            .sjekk { grunnlag ->
                grunnlag?.vurdering?.let { it.begrunnelse to it.perioder }
            },
        Definisjon.SAMORDNING_REFUSJONS_KRAV to repositoryProvider
            .provide<TjenestepensjonRefusjonsKravVurderingRepository>()
            .sjekk { grunnlag -> grunnlag },
        Definisjon.FASTSETT_BEREGNINGSTIDSPUNKT to repositoryProvider
            .provide<BeregningVurderingRepository>()
            .sjekk { grunnlag ->
                grunnlag?.tidspunktVurdering?.let {
                    BeregningstidspunktFaginnhold(
                        begrunnelse = it.begrunnelse,
                        nedsattArbeidsevneEllerStudieevneDato = it.nedsattArbeidsevneEllerStudieevneDato,
                        ytterligereNedsattBegrunnelse = it.ytterligereNedsattBegrunnelse,
                        ytterligereNedsattArbeidsevneDato = it.ytterligereNedsattArbeidsevneDato,
                        årsak = it.årsak,
                        ytterligereNedsattÅrsak = it.ytterligereNedsattÅrsak
                    )
                }
            },
        Definisjon.FASTSETT_YRKESSKADEINNTEKT to repositoryProvider
            .provide<BeregningVurderingRepository>()
            .sjekk { grunnlag ->
                grunnlag?.yrkesskadeBeløpVurdering?.vurderinger?.map {
                    Triple(it.antattÅrligInntekt, it.referanse, it.begrunnelse)
                }
            },
        Definisjon.FASTSETT_MANUELL_INNTEKT to repositoryProvider
            .provide<ManuellInntektGrunnlagRepository>()
            .sjekk { grunnlag ->
                grunnlag?.manuelleInntekter?.map {
                    ManuellInntektFaginnhold(
                        år = it.år,
                        begrunnelse = it.begrunnelse,
                        beløp = it.belop,
                        eøsBeløp = it.eøsBeløp,
                        ferdigLignetPGI = it.ferdigLignetPGI,
                        månedsPeriode = it.månedsPeriode
                    )
                }?.toSet()
            }
    )

private data class BeregningstidspunktFaginnhold(
    val begrunnelse: String,
    val nedsattArbeidsevneEllerStudieevneDato: LocalDate,
    val ytterligereNedsattBegrunnelse: String?,
    val ytterligereNedsattArbeidsevneDato: LocalDate?,
    val årsak: no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakBeregningstidspunkt?,
    val ytterligereNedsattÅrsak: no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ÅrsakYtterligereNedsatt?
)

private data class ManuellInntektFaginnhold(
    val år: Year,
    val begrunnelse: String,
    val beløp: Beløp?,
    val eøsBeløp: Beløp?,
    val ferdigLignetPGI: Beløp?,
    val månedsPeriode: Periode?
)
