package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EtableringEgenVirksomhetVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.Vedtakslengdeendring
import no.nav.aap.meldeplikt.Fritaksvurdering
import no.nav.aap.meldeplikt.OverstyringMeldepliktVurderingPeriode

internal fun Fritaksvurdering.tilInnhold() = FritakMeldepliktInnhold(begrunnelse, harFritak)

internal fun OverstyringMeldepliktVurderingPeriode.tilInnhold() =
    MeldepliktOverstyringInnhold(begrunnelse, meldepliktOverstyringStatus)

internal fun EtableringEgenVirksomhetVurdering.tilInnhold() = EtableringEgenVirksomhetInnhold(
    begrunnelse = begrunnelse,
    virksomhetNavn = virksomhetNavn,
    foreliggerFagligVurdering = foreliggerFagligVurdering,
    jobberBrukerAktivMedVirksomheten = jobberBrukerAktivMedVirksomheten,
    virksomhetErNy = virksomhetErNy,
    brukerEierVirksomheten = brukerEierVirksomheten,
    kanFøreTilSelvforsørget = kanFøreTilSelvforsørget,
    fase = fase,
    erRegistrertINødvendigeOffentligeRegister = erRegistrertINødvendigeOffentligeRegister,
)

internal fun Vedtakslengdeendring.tilInnhold() = VedtakslengdeInnhold(
    begrunnelse = vurdering.begrunnelse,
    sluttdato = vurdering.sluttdato,
    forrigeSluttdato = forrigeSluttdato,
    årsaker = vurdering.årsaker,
    vurdertManuelt = vurdering.vurdertManuelt
)

internal fun Avslag11_27Vurdering.tilInnhold(krav: RelevantKrav?) = Avslag11_27Innhold(
    begrunnelse = begrunnelse,
    harAnnenFullYtelse = harAnnenFullYtelse,
    brukersYtelse = brukersYtelse,
    brukersYtelseTom = brukersYtelseTom,
    harSykepengegrunnlagOver2G = harSykepengegrunnlagOver2G,
    harArbeidsgiverSykepengerUtbetaling = harArbeidsgiverSykepengerUtbetaling,
    skalAvslås1127 = skalAvslås1127,
    krav = when (krav) {
        is RelevantSøknadKrav -> Avslag11_27KravInnhold(
            krav.journalpostId.identifikator, KravType.RELEVANT_KRAV.name, krav.søknadsdato.dato, krav.muligRettFra
        )

        is RelevantMigrertKrav -> Avslag11_27KravInnhold(
            null, KravType.MIGRERT_KRAV.name, null, krav.muligRettFra
        )

        null -> null
    },
)
