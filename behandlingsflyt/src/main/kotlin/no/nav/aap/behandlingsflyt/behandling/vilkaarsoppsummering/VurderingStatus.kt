package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

enum class VurderingStatus {
    OPPFYLT,
    OPPFYLT_VED_ARSAKSSAMMENHENG,
    IKKE_OPPFYLT,
    OVERSKREVET,
    REDUKSJON,
    IKKE_REDUKSJON,
    STANS,
    IKKE_STANS,
    HISTORISK_UTEN_REDUKSJONSBEREGNING,
    VEDTAKSPERIODE_AUTOMATISK,
    VEDTAKSPERIODE_MANUELL
}
