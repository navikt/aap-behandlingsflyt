package no.nav.aap.behandlingsflyt.sakogbehandling.flyt

enum class VurderingType {
    FØRSTEGANGSBEHANDLING,
    REVURDERING,
    OVERGANG_UFORE_STANS,
    MELDEKORT,
    UTVID_VEDTAKSLENGDE,
    MIGRER_RETTIGHETSPERIODE,
    AUTOMATISK_BREV,
    EFFEKTUER_AKTIVITETSPLIKT,
    EFFEKTUER_AKTIVITETSPLIKT_11_9,
    G_REGULERING,
    MIGERING_FRA_ARENA,
    IKKE_RELEVANT;

    fun erFørstegangsbehandlingEllerRevurdering(): Boolean =
        this in ansesSomFørstegangsbehandlingEllerRevurdering

    companion object {
        val ansesSomFørstegangsbehandlingEllerRevurdering = arrayOf(
            FØRSTEGANGSBEHANDLING,
            REVURDERING,
            // Migrering skal i stor grad behandles som en førstegangsbehandling, så ting som er releavnt for førstegangsbehandling er og relevant for migreringssaker
            MIGERING_FRA_ARENA
        )
    }
}

