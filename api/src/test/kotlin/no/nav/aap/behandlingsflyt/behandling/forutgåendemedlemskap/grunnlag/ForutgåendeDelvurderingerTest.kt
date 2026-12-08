package no.nav.aap.behandlingsflyt.behandling.forutgåendemedlemskap.grunnlag

import no.nav.aap.behandlingsflyt.behandling.lovvalg.ForutgåendeMedlemskapRegisterOgSøknadGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.InntektINorgeGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.InntekterForKrav
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeMedlemskapVurderingService
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.FolkeregisterStatus
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Fødselsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonStatus
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningMedHistorikk
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Statsborgerskap
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeDelvurderingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryForutgåendeMedlemskapRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryPersonopplysningForutgåendeRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.mars
import no.nav.aap.komponenter.type.Periode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.LocalDate

class ForutgåendeDelvurderingerTest {
    private val behandling = Behandling(
        id = BehandlingId(987654321),
        forrigeBehandlingId = null,
        sakId = SakId(987654321),
        typeBehandling = TypeBehandling.Førstegangsbehandling,
        årsakTilOpprettelse = null,
        versjon = 1
    )
    private val periode = Periode(1 januar 2025, 1 januar 2026)
    private val tidlig = delvurdering(1 januar 2025, true)
    private val sen = delvurdering(1 juni 2025, false)

    @AfterEach
    fun rydd() {
        InMemoryForutgåendeDelvurderingRepository.slett(behandling.id)
        InMemoryForutgåendeMedlemskapRepository.slett(behandling.id)
        InMemoryPersonopplysningForutgåendeRepository.slett(behandling.id)
    }

    @Test
    fun `lagrede delvurderinger vises for alle datoer uten å beregne fallback`() {
        InMemoryForutgåendeDelvurderingRepository.lagre(behandling.id, listOf(tidlig, sen))
        val resultat = hentDelvurderinger(inMemoryRepositoryProvider, behandling, periode)

        assertThat(resultat.map { it.relevantDato }).containsExactly(1 januar 2025, 1 juni 2025)
        assertThat(resultat.map { it.delvurdering }).containsExactly(tidlig.vurdering(), sen.vurdering())
    }

    @Test
    fun `fallback uten personopplysninger gir tom liste`() {
        val resultat = hentDelvurderinger(inMemoryRepositoryProvider, behandling, periode)
        assertThat(resultat).isEmpty()
    }

    @Test
    fun `fallback bruker den gamle beregningen for hele rettighetsperioden`() {
        InMemoryPersonopplysningForutgåendeRepository.lagre(
            behandling.id,
            PersonopplysningMedHistorikk(
                fødselsdato = Fødselsdato(1 januar 1990),
                id = 1,
                dødsdato = null,
                statsborgerskap = listOf(Statsborgerskap("NOR")),
                folkeregisterStatuser = listOf(
                    FolkeregisterStatus(PersonStatus.bosatt, 1 januar 1990, 1 januar 2025),
                    FolkeregisterStatus(PersonStatus.utflyttet, 1 juni 2025, null)
                )
            )
        )
        val inntektsperiode = Periode(1 januar 2020, 1 januar 2025)
        InMemoryForutgåendeMedlemskapRepository.lagreArbeidsforholdOgInntektINorge(
            behandling.id,
            emptyList(),
            setOf(InntekterForKrav(
                periode.fom,
                setOf(InntektINorgeGrunnlag("1", 1.0, "NOR", "NOR", "type", inntektsperiode, "arbeidsgiver"))
            )),
            null,
            emptyList()
        )
        val register = ForutgåendeMedlemskapRegisterOgSøknadGrunnlag.fra(
            InMemoryForutgåendeMedlemskapRepository.hentHvisEksisterer(behandling.id),
            InMemoryPersonopplysningForutgåendeRepository.hentHvisEksisterer(behandling.id),
            null
        )

        val resultat = hentDelvurderinger(inMemoryRepositoryProvider, behandling, periode).single()

        assertThat(resultat.relevantDato).isEqualTo(periode.fom)
        assertThat(resultat.delvurdering)
            .isEqualTo(ForutgåendeMedlemskapVurderingService.vurderTilhørighet(register, periode))
        assertThat(resultat.delvurdering)
            .isNotEqualTo(ForutgåendeMedlemskapVurderingService.vurderTilhørighetForRelevantDato(register, periode.fom))
    }

    @Test
    fun `manuell vurdering knyttes til siste delvurdering på eller før startdatoen`() {
        val usorterte = listOf(sen, tidlig)
        assertThat(usorterte.delvurderingForVurdering(1 januar 2025)).isEqualTo(tidlig.vurdering())
        assertThat(usorterte.delvurderingForVurdering(15 mars 2025)).isEqualTo(tidlig.vurdering())
        assertThat(usorterte.delvurderingForVurdering(1 juni 2025)).isEqualTo(sen.vurdering())
        assertThat(usorterte.delvurderingForVurdering(31 desember 2024)).isNull()
        assertThat(emptyList<ForutgåendeDelvurderingerGrunnlag>().delvurderingForVurdering(1 januar 2025)).isNull()
    }

    private fun delvurdering(dato: LocalDate, automatisk: Boolean) = ForutgåendeDelvurderingerGrunnlag(
        kanBehandlesAutomatisk = automatisk,
        tilhørighetVurdering = emptyList(),
        relevantDato = dato,
        vurdertIBehandling = behandling.id
    )
}
