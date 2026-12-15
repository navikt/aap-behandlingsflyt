package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.rettighetsperiode.VurderRettighetsperiodeRepository
import no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering.tilInnhold
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Brudd
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Grunn
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.Hjemmel
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.KlageInnstilling
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagebehandlingKontorRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagevurderingKontor
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagebehandlingNayRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagevurderingNay
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Klage
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.MigrertRettighetstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.TrukketSøknad
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.rettighetsperiode.RettighetsperiodeHarRett
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.rettighetsperiode.RettighetsperiodeVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.KantIKantUtfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.LocalDate

internal fun kravKlageOgAktivitetspliktSjekker(
    repositoryProvider: RepositoryProvider
): Map<Definisjon, EndretSjekk<*>> {
    val rettighetsperiode: VurderRettighetsperiodeRepository = repositoryProvider.provide()
    val avslag1127: Avslag11_27Repository = repositoryProvider.provide()
    val krav: KravRepository = repositoryProvider.provide()
    val stønadsperiode: StønadsperiodeRepository = repositoryProvider.provide()
    val aktivitetsplikt117: Aktivitetsplikt11_7Repository = repositoryProvider.provide()
    val aktivitetsplikt119: Aktivitetsplikt11_9Repository = repositoryProvider.provide()
    val formkrav: FormkravRepository = repositoryProvider.provide()
    val klageKontor: KlagebehandlingKontorRepository = repositoryProvider.provide()
    val klageNay: KlagebehandlingNayRepository = repositoryProvider.provide()

    return mapOf(
        Definisjon.VURDER_RETTIGHETSPERIODE to rettighetsperiode.sjekk { it?.tilFaginnhold() },
        Definisjon.VURDER_AVSLAG_11_27 to avslag1127.sjekk { grunnlag ->
            grunnlag?.gjeldendeVurderinger()?.tilInnholdskart { it.tilInnhold(null) }
        },
        Definisjon.VURDER_KRAV to krav.sjekk { grunnlag ->
            grunnlag?.gjeldendeVurderinger()?.tilInnholdskart { it.tilFaginnhold() }
        },
        Definisjon.AVKLAR_STØNADSPERIODE to stønadsperiode.sjekk { grunnlag ->
            grunnlag?.gjeldendeVurderinger()?.tilInnholdskart { it.tilFaginnhold() }
        },
        Definisjon.VURDER_BRUDD_11_7 to aktivitetsplikt117.sjekk { grunnlag ->
            grunnlag?.vurderinger?.tilInnholdskart { it.tilFaginnhold() }
        },
        Definisjon.VURDER_BRUDD_11_9 to aktivitetsplikt119.sjekk { grunnlag ->
            grunnlag?.gjeldendeVurderinger()?.tilInnholdskart { it.tilFaginnhold() }
        },
        Definisjon.VURDER_FORMKRAV to formkrav.sjekk { grunnlag -> grunnlag?.vurdering?.tilFaginnhold() },
        Definisjon.VURDER_KLAGE_KONTOR to klageKontor.sjekk { grunnlag ->
            grunnlag?.vurdering?.tilFaginnhold()
        },
        Definisjon.VURDER_KLAGE_NAY to klageNay.sjekk { grunnlag ->
            grunnlag?.vurdering?.tilFaginnhold()
        },
    )
}

private fun <T, F> Iterable<T>.tilInnholdskart(faginnhold: (T) -> F): Map<F, Int>? =
    map(faginnhold).groupingBy { it }.eachCount().takeIf { it.isNotEmpty() }

private data class RettighetsperiodeFaginnhold(
    val startDato: LocalDate?,
    val begrunnelse: String,
    val harRettUtoverSøknadsdato: RettighetsperiodeHarRett,
)

private fun RettighetsperiodeVurdering.tilFaginnhold() = RettighetsperiodeFaginnhold(
    startDato = startDato,
    begrunnelse = begrunnelse,
    harRettUtoverSøknadsdato = harRettUtoverSøknadsdato,
)

private sealed interface KravVurderingFaginnhold {
    val begrunnelse: String
}

private data class SøknadKravFaginnhold(
    override val begrunnelse: String,
    val søknadsdato: Søknadsdato,
    val overstyrMuligRettFra: OverstyrMuligRettFra?,
    val muligRettFra: LocalDate,
) : KravVurderingFaginnhold

private data class MigrertKravFaginnhold(
    override val begrunnelse: String,
    val virkningstidspunktArena: LocalDate,
    val muligRettFra: LocalDate,
    val rettighetstype: MigrertRettighetstype,
    val resterendeKvoteOrdinær: Int,
) : KravVurderingFaginnhold

private data class TrukketSøknadFaginnhold(
    override val begrunnelse: String,
) : KravVurderingFaginnhold

private data class KlageKravFaginnhold(
    override val begrunnelse: String,
) : KravVurderingFaginnhold

private data class TilleggsopplysningFaginnhold(
    override val begrunnelse: String,
) : KravVurderingFaginnhold

private fun KravVurdering.tilFaginnhold(): KravVurderingFaginnhold =
    when (this) {
        is RelevantSøknadKrav -> SøknadKravFaginnhold(
            begrunnelse = begrunnelse,
            søknadsdato = søknadsdato,
            overstyrMuligRettFra = overstyrMuligRettFra,
            muligRettFra = muligRettFra,
        )

        is RelevantMigrertKrav -> MigrertKravFaginnhold(
            begrunnelse = begrunnelse,
            virkningstidspunktArena = virkningstidspunktArena,
            muligRettFra = muligRettFra,
            rettighetstype = rettighetstype,
            resterendeKvoteOrdinær = resterendeKvoteOrdinær,
        )

        is TrukketSøknad -> TrukketSøknadFaginnhold(begrunnelse)
        is Klage -> KlageKravFaginnhold(begrunnelse)
        is Tilleggsopplysning -> TilleggsopplysningFaginnhold(begrunnelse)
    }

private data class StønadsperiodeFaginnhold(
    val begrunnelse: String,
    val harHattOrdinærSiste52Uker: Boolean,
    val harGjenværendeKvote: Boolean,
    val relevantKravType: RelevantKravType,
    val startDato: LocalDate,
    val kantIKant: KantIKantUtfall?,
)

private fun StønadsperiodeVurdering.tilFaginnhold() = StønadsperiodeFaginnhold(
    begrunnelse = begrunnelse,
    harHattOrdinærSiste52Uker = harHattOrdinærSiste52Uker,
    harGjenværendeKvote = harGjenværendeKvote,
    relevantKravType = relevantKravType,
    startDato = startDato,
    kantIKant = kantIKant?.utfall,
)

private data class Aktivitetsplikt11_7Faginnhold(
    val begrunnelse: String,
    val erOppfylt: Boolean,
    val utfall: Utfall?,
    val fom: LocalDate,
    val skalIgnorereVarselFrist: Boolean,
)

private fun Aktivitetsplikt11_7Vurdering.tilFaginnhold() = Aktivitetsplikt11_7Faginnhold(
    begrunnelse = begrunnelse,
    erOppfylt = erOppfylt,
    utfall = utfall,
    fom = fom,
    skalIgnorereVarselFrist = skalIgnorereVarselFrist,
)

private data class Aktivitetsplikt11_9Faginnhold(
    val dato: LocalDate,
    val begrunnelse: String,
    val grunn: Grunn,
    val brudd: Brudd,
)

private fun Aktivitetsplikt11_9Vurdering.tilFaginnhold() = Aktivitetsplikt11_9Faginnhold(
    dato = dato,
    begrunnelse = begrunnelse,
    grunn = grunn,
    brudd = brudd,
)

private data class FormkravFaginnhold(
    val begrunnelse: String,
    val erBrukerPart: Boolean,
    val erFristOverholdt: Boolean,
    val likevelBehandles: Boolean?,
    val erKonkret: Boolean,
    val erSignert: Boolean,
)

private fun FormkravVurdering.tilFaginnhold() = FormkravFaginnhold(
    begrunnelse = begrunnelse,
    erBrukerPart = erBrukerPart,
    erFristOverholdt = erFristOverholdt,
    likevelBehandles = likevelBehandles,
    erKonkret = erKonkret,
    erSignert = erSignert,
)

private data class KlagevurderingFaginnhold(
    val begrunnelse: String,
    val notat: String?,
    val innstilling: KlageInnstilling,
    val vilkårSomOpprettholdes: Set<Hjemmel>,
    val vilkårSomOmgjøres: Set<Hjemmel>,
)

private fun KlagevurderingKontor.tilFaginnhold() = KlagevurderingFaginnhold(
    begrunnelse = begrunnelse,
    notat = notat,
    innstilling = innstilling,
    vilkårSomOpprettholdes = vilkårSomOpprettholdes.toSet(),
    vilkårSomOmgjøres = vilkårSomOmgjøres.toSet(),
)

private fun KlagevurderingNay.tilFaginnhold() = KlagevurderingFaginnhold(
    begrunnelse = begrunnelse,
    notat = notat,
    innstilling = innstilling,
    vilkårSomOpprettholdes = vilkårSomOpprettholdes.toSet(),
    vilkårSomOmgjøres = vilkårSomOmgjøres.toSet(),
)
