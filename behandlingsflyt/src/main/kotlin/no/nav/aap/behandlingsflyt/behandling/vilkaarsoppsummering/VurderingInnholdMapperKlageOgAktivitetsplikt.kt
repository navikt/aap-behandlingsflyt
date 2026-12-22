package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagevurderingKontor
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagevurderingNay

internal fun FormkravVurdering.tilInnhold() = FormkravInnhold(
    begrunnelse = begrunnelse,
    erBrukerPart = erBrukerPart,
    erFristOverholdt = erFristOverholdt,
    likevelBehandles = likevelBehandles,
    erKonkret = erKonkret,
    erSignert = erSignert,
)

internal fun KlagevurderingKontor.tilInnhold() = KlagevurderingKontorInnhold(
    begrunnelse = begrunnelse,
    notat = notat,
    innstilling = innstilling,
    vilkårSomOpprettholdes = vilkårSomOpprettholdes,
    vilkårSomOmgjøres = vilkårSomOmgjøres,
)

internal fun KlagevurderingNay.tilInnhold() = KlagevurderingNayInnhold(
    begrunnelse = begrunnelse,
    notat = notat,
    innstilling = innstilling,
    vilkårSomOpprettholdes = vilkårSomOpprettholdes,
    vilkårSomOmgjøres = vilkårSomOmgjøres,
)

internal fun Aktivitetsplikt11_7Vurdering.tilInnhold() = Aktivitetsplikt11_7Innhold(
    begrunnelse = begrunnelse,
    erOppfylt = erOppfylt,
    utfall = utfall,
    skalIgnorereVarselFrist = skalIgnorereVarselFrist,
)

internal fun Aktivitetsplikt11_9Vurdering.tilInnhold() = Aktivitetsplikt11_9Innhold(
    begrunnelse = begrunnelse,
    dato = dato,
    grunn = grunn,
    brudd = brudd,
)
