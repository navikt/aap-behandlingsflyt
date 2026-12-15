package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykepengerVurdering
import no.nav.aap.bistandsbehov.Bistandsvurdering
import no.nav.aap.overgangarbeid.OvergangArbeidVurdering
import no.nav.aap.student.StudentVurdering

internal fun Sykdomsvurdering.tilInnhold() = SykdomInnhold(
    begrunnelse = begrunnelse,
    harSkadeSykdomEllerLyte = harSkadeSykdomEllerLyte,
    harNedsattArbeidsevne = harNedsattArbeidsevne,
    erSkadeSykdomEllerLyteVesentligdel = erSkadeSykdomEllerLyteVesentligdel,
    erNedsettelseIArbeidsevneMerEnnHalvparten = erNedsettelseIArbeidsevneMerEnnHalvparten,
    erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense = erNedsettelseIArbeidsevneMerEnnYrkesskadeGrense,
    yrkesskadeBegrunnelse = yrkesskadeBegrunnelse,
    kodeverk = diagnose?.kodeverk,
    hoveddiagnose = diagnose?.hoveddiagnose,
    bidiagnoser = diagnose?.bidiagnoser.orEmpty(),
)

internal fun Bistandsvurdering.tilInnhold() = BistandInnhold(
    begrunnelse = begrunnelse,
    erBehovForAktivBehandling = erBehovForAktivBehandling,
    erBehovForArbeidsrettetTiltak = erBehovForArbeidsrettetTiltak,
    erBehovForAnnenOppfølging = erBehovForAnnenOppfølging,
    overgangBegrunnelse = overgangBegrunnelse,
    skalVurdereAapIOvergangTilArbeid = skalVurdereAapIOvergangTilArbeid,
)

internal fun StudentVurdering.tilInnhold() = StudentInnhold(
    begrunnelse = begrunnelse,
    harAvbruttStudie = harAvbruttStudie,
    godkjentStudieAvLånekassen = godkjentStudieAvLånekassen,
    avbruttPgaSykdomEllerSkade = avbruttPgaSykdomEllerSkade,
    harBehovForBehandling = harBehovForBehandling,
    avbruttStudieDato = avbruttStudieDato,
    avbruddMerEnn6Måneder = avbruddMerEnn6Måneder,
    kodeverk = diagnose?.kodeverk,
    hoveddiagnose = diagnose?.hoveddiagnose,
    bidiagnoser = diagnose?.bidiagnoser.orEmpty(),
)

internal fun OvergangArbeidVurdering.tilInnhold() = OvergangArbeidInnhold(
    begrunnelse = begrunnelse,
    brukerRettPåAAP = brukerRettPåAAP,
)

internal fun OvergangUføreVurdering.tilInnhold() = OvergangUføreInnhold(
    begrunnelse = begrunnelse,
    brukerHarSøktOmUføretrygd = brukerHarSøktOmUføretrygd,
    brukerHarFåttVedtakOmUføretrygd = brukerHarFåttVedtakOmUføretrygd,
    brukerRettPåAAP = brukerRettPåAAP,
)

internal fun SykepengerVurdering.tilInnhold() = SykepengeerstatningInnhold(
    begrunnelse = begrunnelse,
    harRettPå = harRettPå,
    grunn = grunn,
)

internal fun ArbeidsopptrappingVurdering.tilInnhold() =
    ArbeidsopptrappingInnhold(begrunnelse, reellMulighetTilOpptrapping, rettPaaAAPIOpptrapping)

internal fun ArbeidsevneVurdering.tilInnhold() = ArbeidsevneInnhold(begrunnelse, arbeidsevne.prosentverdi())
