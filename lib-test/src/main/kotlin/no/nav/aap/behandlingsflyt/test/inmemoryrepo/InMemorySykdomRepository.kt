package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Yrkesskadevurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime
import java.util.concurrent.*

object InMemorySykdomRepository : SykdomRepository {

    private val sykdomsvurderingerMap = Grunnlagshistorikk<List<Sykdomsvurdering>>()
    private val yrkesskadevurderingMap = Grunnlagshistorikk<Yrkesskadevurdering>()

    override fun lagre(
        behandlingId: BehandlingId,
        sykdomsvurderinger: List<Sykdomsvurdering>
    ) {
        sykdomsvurderingerMap[behandlingId] = sykdomsvurderinger
    }

    override fun lagre(
        behandlingId: BehandlingId,
        yrkesskadevurdering: Yrkesskadevurdering?
    ) {
        if (yrkesskadevurdering != null) {
            yrkesskadevurderingMap[behandlingId] = yrkesskadevurdering
        } else {
            yrkesskadevurderingMap[behandlingId] = null
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        sykdomsvurderingerMap[fraBehandling]?.let {
            sykdomsvurderingerMap[tilBehandling] = it
        }
        yrkesskadevurderingMap[fraBehandling]?.let {
            yrkesskadevurderingMap[tilBehandling] = it
        }
    }

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): SykdomGrunnlag? {
        val sykdomsvurderinger = sykdomsvurderingerMap.hentPåTidspunkt(behandlingId, tidspunkt)
        val yrkesskadevurdering = yrkesskadevurderingMap.hentPåTidspunkt(behandlingId, tidspunkt)

        if (sykdomsvurderinger == null && yrkesskadevurdering == null) {
            return null
        }

        return SykdomGrunnlag(
            yrkesskadevurdering = yrkesskadevurdering,
            sykdomsvurderinger = sykdomsvurderinger ?: emptyList()
        )
    }

    override fun hent(behandlingId: BehandlingId): SykdomGrunnlag {
        return hentHvisEksisterer(behandlingId)
            ?: throw IllegalStateException("Fant ikke sykdomsgrunnlag for behandling $behandlingId")
    }

    override fun slett(behandlingId: BehandlingId) {
        sykdomsvurderingerMap.slett(behandlingId)
        yrkesskadevurderingMap.slett(behandlingId)
    }

    override fun hentSykdomsvurderingerPåTidspunkt(
        behandlingId: BehandlingId,
        tidspunkt: LocalDateTime
    ): List<Sykdomsvurdering>? = hentGrunnlag(behandlingId, tidspunkt)?.sykdomsvurderinger
}