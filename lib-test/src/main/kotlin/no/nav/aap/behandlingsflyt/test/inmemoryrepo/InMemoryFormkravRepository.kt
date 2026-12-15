package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravVarsel
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.formkrav.FormkravVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDate
import java.time.LocalDateTime

object InMemoryFormkravRepository : FormkravRepository {
    private val grunnlag = Grunnlagshistorikk<FormkravGrunnlag>()

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): FormkravGrunnlag? {
        return grunnlag.hentPåTidspunkt(behandlingId, tidspunkt)
    }

    override fun lagre(
        behandlingId: BehandlingId,
        formkravVurdering: FormkravVurdering
    ) {
        grunnlag[behandlingId] = FormkravGrunnlag(
            vurdering = formkravVurdering,
            varsel = grunnlag[behandlingId]?.varsel
        )
    }

    override fun lagreVarsel(
        behandlingId: BehandlingId,
        varsel: BrevbestillingReferanse
    ) {
        grunnlag[behandlingId] = checkNotNull(grunnlag[behandlingId]).copy(varsel = FormkravVarsel(varsel))
    }

    override fun lagreFrist(
        behandlingId: BehandlingId,
        datoVarslet: LocalDate,
        svarfrist: LocalDate
    ) {
        val eksisterendeGrunnlag = checkNotNull(grunnlag[behandlingId])
        val varsel = checkNotNull(eksisterendeGrunnlag.varsel) {
            "[Utviklerfeil] Kan ikke lagre frist uten varsel"
        }
        grunnlag[behandlingId] = eksisterendeGrunnlag.copy(
            varsel = varsel.copy(sendtDato = datoVarslet, svarfrist = svarfrist)
        )
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        // gjør ingen ting, som postgres-versjonen
    }

    override fun slett(behandlingId: BehandlingId) {
        grunnlag.slett(behandlingId)
    }

}
