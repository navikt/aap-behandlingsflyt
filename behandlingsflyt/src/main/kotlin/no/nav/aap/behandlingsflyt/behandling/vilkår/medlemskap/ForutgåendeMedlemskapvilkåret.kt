package no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap

import no.nav.aap.behandlingsflyt.behandling.lovvalg.ForutgåendeMedlemskapFaktaGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.Vilkårsvurderer
import no.nav.aap.behandlingsflyt.behandling.vilkår.VurderingsResultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Innvilgelsesårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.forutgåendeMedlemskapNorskOgAvslag
import no.nav.aap.behandlingsflyt.prometheus
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.tidslinjeOf
import no.nav.aap.komponenter.type.Periode

class ForutgåendeMedlemskapvilkåret(
    vilkårsresultat: Vilkårsresultat,
    private val rettighetsPeriode: Periode,
    private val brukDelvurderinger: Boolean = false,
) : Vilkårsvurderer<ForutgåendeMedlemskapFaktaGrunnlag> {
    private val vilkår = vilkårsresultat.leggTilHvisIkkeEksisterer(Vilkårtype.MEDLEMSKAP)

    override fun vurder(grunnlag: ForutgåendeMedlemskapFaktaGrunnlag) {
        if (brukDelvurderinger) {
            vurderMedDelvurderinger(grunnlag)
            return
        }

        val brukManuellVurderingForForutgåendeMedlemskap =
            grunnlag.manuelleVurderinger.isNotEmpty()

        if (brukManuellVurderingForForutgåendeMedlemskap) {
            val gjeldendeVurderinger = grunnlag.gjeldendeManuelleVurderinger()

            val vilkårsvurderinger = gjeldendeVurderinger
                .map { vurdering ->
                    if (vurdering.oppfyllerForutgåendeMedlemskap()) {
                        Vilkårsvurdering(
                            utfall = Utfall.OPPFYLT,
                            begrunnelse = null,
                            faktagrunnlag = grunnlag,
                            manuellVurdering = true
                        )
                    } else {
                        Vilkårsvurdering(
                            utfall = Utfall.IKKE_OPPFYLT,
                            avslagsårsak = Avslagsårsak.IKKE_MEDLEM_FORUTGÅENDE,
                            begrunnelse = null,
                            faktagrunnlag = grunnlag,
                            manuellVurdering = true
                        )
                    }
                }
                .komprimer()
                .begrensetTil(rettighetsPeriode)

            // No-op: av kun norske, hvor mange får nei på manuell vurdering av forutgående medlemskap (11-2)?
            val kunNorskStatsborgerskap =
                grunnlag.register.personopplysningGrunnlag?.brukerPersonopplysning?.statsborgerskap?.singleOrNull()?.land == "NOR"
            val ikkeoppfyltePerioder = vilkårsvurderinger.filter { it.verdi.utfall == Utfall.IKKE_OPPFYLT }.isNotEmpty()
            prometheus.forutgåendeMedlemskapNorskOgAvslag(kunNorskStatsborgerskap && ikkeoppfyltePerioder).increment()

            vilkår.leggTilVurderinger(vilkårsvurderinger)
        } else if (grunnlag.register.nyeSoknadGrunnlag == null) {
            val vurderingsResultat = VurderingsResultat(Utfall.IKKE_RELEVANT, null, null)
            leggTilVurdering(grunnlag, vurderingsResultat)
        } else {
            val kanBehandlesAutomatisk = ForutgåendeMedlemskapVurderingService.vurderTilhørighet(
                grunnlag.register,
                rettighetsPeriode
            ).kanBehandlesAutomatisk
            val utfall = if (kanBehandlesAutomatisk) Utfall.OPPFYLT else Utfall.IKKE_VURDERT
            val vurderingsResultat = VurderingsResultat(utfall, null, null)
            leggTilVurdering(grunnlag, vurderingsResultat)
        }
    }

    private fun vurderMedDelvurderinger(grunnlag: ForutgåendeMedlemskapFaktaGrunnlag) {
        val manuellTidslinje = grunnlag.gjeldendeManuelleVurderinger().mapValue { vurdering ->
            Vilkårsvurdering(
                utfall = if (vurdering.oppfyllerForutgåendeMedlemskap()) Utfall.OPPFYLT else Utfall.IKKE_OPPFYLT,
                avslagsårsak = if (vurdering.oppfyllerForutgåendeMedlemskap()) null else Avslagsårsak.IKKE_MEDLEM_FORUTGÅENDE,
                begrunnelse = null,
                faktagrunnlag = grunnlag,
                manuellVurdering = true
            )
        }

        // Manuelle vurderinger overstyrer de automatiske der de finnes
        val vilkårsvurderinger = automatiskTidslinje(grunnlag)
            .mergePrioriterHøyre(manuellTidslinje)
            .komprimer()
            .begrensetTil(rettighetsPeriode)

        vilkår.leggTilVurderinger(vilkårsvurderinger)
    }

    private fun automatiskTidslinje(grunnlag: ForutgåendeMedlemskapFaktaGrunnlag): Tidslinje<Vilkårsvurdering> {
        if (grunnlag.register.nyeSoknadGrunnlag == null) {
            return Tidslinje(rettighetsPeriode, automatiskVurdering(Utfall.IKKE_RELEVANT, grunnlag))
        }

        // Gjenbruker samme instans per utfall slik at sammenhengende perioder med likt utfall slås sammen
        val oppfylt = automatiskVurdering(Utfall.OPPFYLT, grunnlag)
        val ikkeVurdert = automatiskVurdering(Utfall.IKKE_VURDERT, grunnlag)

        return tidslinjeOf(rettighetsPeriode to ikkeVurdert).mergePrioriterHøyre(
            grunnlag.delvurderinger.kanVurderesAutomatiskTidslinje()
                .mapValue { kanBehandlesAutomatisk -> if (kanBehandlesAutomatisk) oppfylt else ikkeVurdert }
        )
    }

    private fun automatiskVurdering(utfall: Utfall, grunnlag: ForutgåendeMedlemskapFaktaGrunnlag) = Vilkårsvurdering(
        utfall = utfall,
        begrunnelse = null,
        faktagrunnlag = grunnlag,
        manuellVurdering = false,
    )

    fun leggTilYrkesskadeVurdering() {
        val vurderingsResultat = VurderingsResultat(Utfall.OPPFYLT, null, Innvilgelsesårsak.YRKESSKADE_ÅRSAKSSAMMENHENG)
        vilkår.leggTilVurdering(
            Vilkårsperiode(
                periode = rettighetsPeriode,
                utfall = vurderingsResultat.utfall,
                avslagsårsak = null,
                begrunnelse = vurderingsResultat.innvilgelsesårsak.toString(),
                faktagrunnlag = null,
                versjon = vurderingsResultat.versjon(),
                manuellVurdering = false
            )
        )
    }

    private fun leggTilVurdering(
        grunnlag: ForutgåendeMedlemskapFaktaGrunnlag,
        vurderingsResultat: VurderingsResultat,
    ) {
        vilkår.leggTilVurdering(
            Vilkårsperiode(
                periode = rettighetsPeriode,
                utfall = vurderingsResultat.utfall,
                avslagsårsak = vurderingsResultat.avslagsårsak,
                begrunnelse = null,
                faktagrunnlag = grunnlag,
                versjon = vurderingsResultat.versjon(),
                manuellVurdering = false
            )
        )
    }
}