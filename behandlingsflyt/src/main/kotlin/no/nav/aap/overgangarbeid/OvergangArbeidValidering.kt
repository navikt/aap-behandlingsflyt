package no.nav.aap.overgangarbeid

import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.bistandsbehov.Bistandsvurdering
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Tid

object OvergangArbeidValidering {
    fun nårVilkårKanVurderes(
        rettighetsperiode: Periode,
        behandlingsUtfall: Tidslinje<TidligereVurderinger.Behandlingsutfall>,
        sykdomTidslinje: Tidslinje<Sykdomsvurdering>,
        uføregradTidslinje: Tidslinje<Prosent>
    ): Tidslinje<Boolean> {
        val forutgåendeRettBistandsbehov = forutgåendeOrdinærAap(rettighetsperiode, behandlingsUtfall)

        return Tidslinje.map4(
            behandlingsUtfall,
            sykdomTidslinje,
            uføregradTidslinje,
            forutgåendeRettBistandsbehov,
        ) { utfall, sykdomsvurdering, uføregrad, forutgåendeOrdinærAap ->
            when (utfall) {
                null -> false
                TidligereVurderinger.IkkeBehandlingsgrunnlag -> false
                is TidligereVurderinger.UunngåeligAvslag -> false
                is TidligereVurderinger.PotensieltOppfylt -> {
                    when (utfall.rettighetstype) {
                        null -> {
                            if (forutgåendeOrdinærAap != true || sykdomsvurdering == null) {
                                return@map4 false
                            }

                            !sykdomsvurdering.erOppfyltForOrdinærEllerYrkesskadeSettBortIfraÅrsakssammenheng() || erDelvisUfør(uføregrad)
                        }

                        else -> false
                    }
                }
            }
        }
    }

    fun nårVurderingErKonsistent(
        overgangArbeidTidslinje: Tidslinje<OvergangArbeidVurdering>,
        sykdomstidslinje: Tidslinje<Sykdomsvurdering>,
        bistandtidslinje: Tidslinje<Bistandsvurdering>,
        overgangUføreVilkårTidslinje: Tidslinje<Vilkårsvurdering>,
        uføregradTidslinje: Tidslinje<Prosent>,
        behandlingsutfall: Tidslinje<TidligereVurderinger.Behandlingsutfall>,
        rettighetsperiode: Periode
    ): Tidslinje<Boolean> {
        val forutgåendeSykdomsstegTillaterOvergangArbeid = Tidslinje.map4(
            sykdomstidslinje,
            bistandtidslinje,
            overgangUføreVilkårTidslinje,
            uføregradTidslinje
        ) { sykdomsvurdering, bistandsvurdering, overgangUføreVilkår, uføregrad ->
            val erSykdomOppfylt =
                sykdomsvurdering?.erOppfyltForOrdinærEllerYrkesskadeSettBortIfraÅrsakssammenheng()
            val erBistandOppfylt = bistandsvurdering?.erBehovForBistand()
            val overgangUføreIkkeOppfylt = overgangUføreVilkår?.utfall == Utfall.IKKE_OPPFYLT

            erSykdomOppfylt == false ||
                    (erSykdomOppfylt == true &&
                            erBistandOppfylt == false &&
                            overgangUføreIkkeOppfylt &&
                            erDelvisUfør(uføregrad))
        }

        return Tidslinje.map3(
            overgangArbeidTidslinje,
            forutgåendeSykdomsstegTillaterOvergangArbeid,
            forutgåendeOrdinærAap(rettighetsperiode, behandlingsutfall)
        ) { vurdering, sykdomOgBistandTillaterOvergang, harForutgåendeOrdinærAap ->
            vurdering == null ||
                    !vurdering.brukerRettPåAAP ||
                    (harForutgåendeOrdinærAap == true && sykdomOgBistandTillaterOvergang == true)
        }.komprimer()
    }

    private fun forutgåendeOrdinærAap(
        rettighetsperiode: Periode,
        behandlingsutfall: Tidslinje<TidligereVurderinger.Behandlingsutfall>
    ): Tidslinje<Boolean> {
        return behandlingsutfall.mapValue {
            it is TidligereVurderinger.PotensieltOppfylt && it.rettighetstype == RettighetsType.BISTANDSBEHOV
        }.fold(Tidslinje(rettighetsperiode, false)) { rettITidligerePeriode, periode, rettIDennePerioden ->
            rettITidligerePeriode.or(
                tidslinjeOf(Periode(periode.fom.plusDays(1), Tid.MAKS) to rettIDennePerioden)
            )
        }
    }

    private fun erDelvisUfør(uføregrad: Prosent?) =
        uføregrad != null && uføregrad > Prosent(0) && uføregrad < Prosent(100)
}