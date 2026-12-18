package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.LocalDate

class InMemoryForutgåendeDelvurderingRepositoryTest {
    private val repository = InMemoryForutgåendeDelvurderingRepository
    private val relevantDato = LocalDate.now()

    @Test
    fun `lagrer endret vurdering og sletter`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        repository.lagre(behandling.id, listOf(delvurdering(behandling.id, true)))
        val opprinnelig = requireNotNull(repository.hentHvisEksisterer(behandling.id))
        repository.lagre(behandling.id, listOf(delvurdering(behandling.id, false)))

        assertThat(repository.hentHvisEksisterer(behandling.id)).isNotEqualTo(opprinnelig)

        repository.slett(behandling.id)
        repository.slett(behandling.id)
        assertThat(repository.hentHvisEksisterer(behandling.id)).isNull()
    }

    @Test
    fun `kopiering gir samme vurdering og endring etter kopiering rører ikke kilden`() {
        val (_, fra) = opprettInMemorySakOgBehandling()
        val (_, til) = opprettInMemorySakOgBehandling()
        repository.lagre(fra.id, listOf(delvurdering(fra.id, true)))
        val opprinnelig = requireNotNull(repository.hentHvisEksisterer(fra.id))

        repository.kopier(fra.id, til.id)
        assertThat(repository.hentHvisEksisterer(til.id)).isEqualTo(opprinnelig)

        repository.lagre(til.id, listOf(delvurdering(til.id, false)))
        assertThat(repository.hentHvisEksisterer(fra.id)).isEqualTo(opprinnelig)
        assertThat(repository.hentHvisEksisterer(til.id)?.kanBehandlesAutomatisk).isFalse()
    }

    @Test
    fun `avviser tom liste og duplikate datoer`() {
        val (_, behandling) = opprettInMemorySakOgBehandling()
        assertThatThrownBy { repository.lagre(behandling.id, emptyList()) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            repository.lagre(behandling.id, listOf(delvurdering(behandling.id, true), delvurdering(behandling.id, false)))
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun delvurdering(behandlingId: BehandlingId, kanBehandlesAutomatisk: Boolean) =
        ForutgåendeDelvurderingerGrunnlag(kanBehandlesAutomatisk, emptyList(), relevantDato, behandlingId)
}
