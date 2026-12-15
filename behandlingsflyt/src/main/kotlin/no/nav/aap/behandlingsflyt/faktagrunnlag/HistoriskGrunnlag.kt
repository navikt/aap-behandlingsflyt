package no.nav.aap.behandlingsflyt.faktagrunnlag

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

interface HistoriskGrunnlag<T> {
    fun hentHvisEksisterer(behandlingId: BehandlingId): T? = hentGrunnlag(behandlingId, null)

    /** Uten tidspunkt leses det aktive grunnlaget; ellers siste versjon opprettet senest på tidspunktet. */
    fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): T?
}
