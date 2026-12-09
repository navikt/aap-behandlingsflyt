package no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat

import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.RepositoryProvider

class VilkårService(
    private val vilkårsresultatRepository: VilkårsresultatRepository,
) {
    constructor(repositoryProvider: RepositoryProvider) : this(
        vilkårsresultatRepository = repositoryProvider.provide()
    )

    fun <F: Faktagrunnlag> vurderVilkår(
        behandlingId: BehandlingId,
        faktagrunnlag: F,
        vilkårsvurderer: Vilkårsvurderer<F>,
    ) {
        val vilkårsresultat = vilkårsresultatRepository.hent(behandlingId)
        val vilkår = vilkårsresultat.leggTilHvisIkkeEksisterer(vilkårsvurderer.vilkårtype)
        vilkår.setVilkårTidslinje(vilkårsvurderer.vurder(faktagrunnlag))
        vilkårsresultatRepository.lagre(behandlingId, vilkårsresultat)
    }

    /** Fyll hull i vilkårsvurderingene for [vilkårtype] som `IKKE_VURDERT`. */
    fun ingenNyeVurderinger(
        kontekst: FlytKontekstMedPerioder,
        vilkårtype: Vilkårtype,
        begrunnelse: String? = null,
    ) {
        ingenNyeVurderinger(kontekst.behandlingId, vilkårtype, kontekst.rettighetsperiode, begrunnelse)
    }

    /** Fyll hull i vilkårsvurderingene for [vilkårtype] som `IKKE_VURDERT`. */
    fun ingenNyeVurderinger(
        behandlingId: BehandlingId,
        vilkårtype: Vilkårtype,
        periode: Periode,
        begrunnelse: String? = null,
    ) {
        val vilkårsresultat = vilkårsresultatRepository.hent(behandlingId)
        val vilkåret = vilkårsresultat.leggTilHvisIkkeEksisterer(vilkårtype)

        val ikkeVurdertePerioder = vilkåret.tidslinje().komplement(periode) {
            Vilkårsvurdering(
                utfall = Utfall.IKKE_VURDERT,
                manuellVurdering = false,
                begrunnelse = begrunnelse,
                innvilgelsesårsak = null,
                avslagsårsak = null,
                faktagrunnlag = null,
            )
        }
        vilkåret.leggTilVurderinger(ikkeVurdertePerioder)

        vilkårsresultatRepository.lagre(behandlingId, vilkårsresultat)
    }

    /**
     * Tilpasser de obligatoriske vilkårene til en ny rettighetsperiode: hele perioden blir lagt inn som
     * `IKKE_VURDERT`, og vurderinger utenfor perioden fjernes. Brukes når rettighetsperioden endres etter at
     * vilkårene er opprettet. Flyttet uendret fra `RettighetsperiodeSteg`.
     */
    @Suppress("DEPRECATION")
    fun tilpassTilRettighetsperiode(behandlingId: BehandlingId, rettighetsperiode: Periode) {
        // TODO: Hva hvis man innskrenker perioden - må innskrenke vilkår og underveis?
        val vilkårsresultat = vilkårsresultatRepository.hent(behandlingId)

        Vilkårtype
            .entries
            .filter { it.obligatorisk }
            .forEach { vilkårstype ->
                vilkårsresultat
                    .leggTilHvisIkkeEksisterer(vilkårstype)
                    .leggTilIkkeVurdertPeriode(rettighetsperiode)
                    .fjernHvisUtenforRettighetsperiode(rettighetsperiode)
            }

        vilkårsresultatRepository.lagre(behandlingId, vilkårsresultat)
    }
}
