package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.behandling.vurdering.VurderingerMetaResponse
import no.nav.aap.behandlingsflyt.behandling.vurdering.VurdertAvService
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import java.time.LocalDate

/**
 * Vedtatte opphold og begrunnelser kommer fra forrige behandling.
 * Nye opphold og begrunnelsen er det som er vurdert i denne behandlingen.
 * Slettede opphold er vedtatte opphold som er fjernet i denne behandlingen.
 * Vedtatte opphold kan bare endres i en manuelt opprettet behandling, og bare når det finnes vedtatte opphold.
 */
data class SøknadUtenlandsoppholdGrunnlagResponse(
    val harTilgangTilÅSaksbehandle: Boolean,
    val kanEndreVedtatte: Boolean,
    val vedtatteGodkjente: List<UtenlandsoppholdResponse>,
    val vedtatteUnderkjente: List<UtenlandsoppholdResponse>,
    val vedtatteBegrunnelser: List<UtenlandsoppholdBegrunnelseResponse>,
    val nyeGodkjente: List<UtenlandsoppholdResponse>,
    val nyeUnderkjente: List<UtenlandsoppholdResponse>,
    val slettedeGodkjente: List<UtenlandsoppholdResponse>,
    val slettedeUnderkjente: List<UtenlandsoppholdResponse>,
    val begrunnelse: UtenlandsoppholdBegrunnelseResponse?,
)

/** @param land landkode etter ISO 3166-1 alfa-3 */
data class UtenlandsoppholdResponse(
    val land: String,
    val fom: LocalDate,
    val tom: LocalDate,
    val vurderingerMeta: VurderingerMetaResponse,
)

data class UtenlandsoppholdBegrunnelseResponse(
    val utfall: SøknadUtenlandsoppholdUtfall,
    val begrunnelse: String,
    val vurderingerMeta: VurderingerMetaResponse,
)

fun Opphold.tilResponse(vurdertAvService: VurdertAvService) = UtenlandsoppholdResponse(
    land = land,
    fom = periode.fom,
    tom = periode.tom,
    vurderingerMeta = vurdertAvService.byggVurderingerMeta(
        definisjon = Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD,
        behandlingId = vurdertIBehandling,
        vurdertAv = vurdertAvService.medNavnOgEnhet(vurdertAv, vurdertTidspunkt),
    ),
)

fun SøknadUtenlandsoppholdBegrunnelse.tilResponse(vurdertAvService: VurdertAvService) =
    UtenlandsoppholdBegrunnelseResponse(
        utfall = utfall,
        begrunnelse = begrunnelse,
        vurderingerMeta = vurdertAvService.byggVurderingerMeta(
            definisjon = Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD,
            behandlingId = vurdertIBehandling,
            vurdertAv = vurdertAvService.medNavnOgEnhet(vurdertAv, vurdertTidspunkt),
        ),
    )
