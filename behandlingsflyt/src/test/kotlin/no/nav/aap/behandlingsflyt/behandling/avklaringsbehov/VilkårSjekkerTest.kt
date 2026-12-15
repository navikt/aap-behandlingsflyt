package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryStudentRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.EØSLandEllerLandMedAvtale
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.LovvalgDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForLovvalgMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.MedlemskapDto
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.LovvalgMedlemskapRepository
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.student.StudentRepository
import no.nav.aap.student.StudentVurdering
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

class VilkårSjekkerTest {
    @Test
    fun `studentbehov sammenligner lagret faginnhold og ignorerer proveniens`() {
        val behandlingId = BehandlingId(Random.nextLong())
        val studentRepository = inMemoryRepositoryProvider.provide<StudentRepository>()
        try {
            InMemoryStudentRepository.lagre(
                behandlingId,
                setOf(studentvurdering(BehandlingId(1), Bruker("Z1"), LocalDateTime.of(2025, 1, 1, 12, 0)))
            )
            Thread.sleep(10)
            val tidspunkt = LocalDateTime.now()
            Thread.sleep(10)
            InMemoryStudentRepository.lagre(
                behandlingId,
                setOf(studentvurdering(BehandlingId(2), Bruker("Z2"), LocalDateTime.of(2025, 2, 1, 12, 0)))
            )

            val sjekker = vilkårSjekker(inMemoryRepositoryProvider)
            val studentbehov = listOf(Definisjon.AVKLAR_STUDENT, Definisjon.AVKLAR_STUDENT_V2)

            studentbehov.forEach { definisjon ->
                assertThat(checkNotNull(sjekker[definisjon]).harEndring(behandlingId, tidspunkt)).isFalse()
            }

            Thread.sleep(10)
            InMemoryStudentRepository.lagre(
                behandlingId,
                setOf(
                    studentvurdering(
                        BehandlingId(3),
                        Bruker("Z3"),
                        LocalDateTime.of(2025, 3, 1, 12, 0),
                        begrunnelse = "Endret faginnhold"
                    )
                )
            )

            studentbehov.forEach { definisjon ->
                assertThat(checkNotNull(sjekker[definisjon]).harEndring(behandlingId, tidspunkt)).isTrue()
            }
        } finally {
            studentRepository.slett(behandlingId)
        }
    }

    @Test
    fun `lovvalgbehov sammenligner bare ordinære eller overstyrte perioder`() {
        val behandlingId = BehandlingId(Random.nextLong())
        val repository = inMemoryRepositoryProvider.provide<LovvalgMedlemskapRepository>()
        try {
            repository.lagreVurderinger(
                behandlingId,
                listOf(
                    lovvalgVurdering(
                        vurdertIBehandling = BehandlingId(10),
                        vurdertAv = Bruker("Z10"),
                        vurdertDato = LocalDateTime.of(2025, 1, 1, 12, 0),
                        overstyrt = false,
                        begrunnelse = "Ordinær vurdering",
                    ),
                    lovvalgVurdering(
                        vurdertIBehandling = BehandlingId(11),
                        vurdertAv = Bruker("Z11"),
                        vurdertDato = LocalDateTime.of(2025, 1, 1, 12, 0),
                        overstyrt = true,
                        begrunnelse = "Overstyrt vurdering",
                    ),
                )
            )
            Thread.sleep(10)
            val tidspunkt = LocalDateTime.now()
            Thread.sleep(10)
            repository.lagreVurderinger(
                behandlingId,
                listOf(
                    lovvalgVurdering(
                        vurdertIBehandling = BehandlingId(12),
                        vurdertAv = Bruker("Z12"),
                        vurdertDato = LocalDateTime.of(2025, 2, 1, 12, 0),
                        overstyrt = false,
                        begrunnelse = "Ordinær vurdering",
                    ),
                    lovvalgVurdering(
                        vurdertIBehandling = BehandlingId(13),
                        vurdertAv = Bruker("Z13"),
                        vurdertDato = LocalDateTime.of(2025, 2, 1, 12, 0),
                        overstyrt = true,
                        begrunnelse = "Endret overstyring",
                    ),
                )
            )

            val sjekker = vilkårSjekker(inMemoryRepositoryProvider)
            assertThat(
                checkNotNull(sjekker[Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP])
                    .harEndring(behandlingId, tidspunkt)
            ).isFalse()
            assertThat(
                checkNotNull(sjekker[Definisjon.MANUELL_OVERSTYRING_LOVVALG])
                    .harEndring(behandlingId, tidspunkt)
            ).isTrue()
        } finally {
            repository.slett(behandlingId)
        }
    }

    private fun lovvalgVurdering(
        vurdertIBehandling: BehandlingId,
        vurdertAv: Bruker,
        vurdertDato: LocalDateTime,
        overstyrt: Boolean,
        begrunnelse: String,
    ) = ManuellVurderingForLovvalgMedlemskap(
        lovvalg = LovvalgDto(begrunnelse, EØSLandEllerLandMedAvtale.NOR),
        medlemskap = MedlemskapDto("Medlemskap", true),
        vurdertAv = vurdertAv,
        vurdertDato = vurdertDato,
        overstyrt = overstyrt,
        fom = LocalDate.of(2025, 1, 1),
        tom = LocalDate.of(2025, 12, 31),
        vurdertIBehandling = vurdertIBehandling,
    )

    private fun studentvurdering(
        vurdertIBehandling: BehandlingId,
        vurdertAv: Bruker,
        vurdertTidspunkt: LocalDateTime,
        begrunnelse: String = "Studentvurdert",
    ) = StudentVurdering(
        fom = LocalDate.of(2025, 1, 1),
        tom = LocalDate.of(2025, 12, 31),
        begrunnelse = begrunnelse,
        harAvbruttStudie = true,
        godkjentStudieAvLånekassen = true,
        avbruttPgaSykdomEllerSkade = true,
        harBehovForBehandling = true,
        avbruttStudieDato = LocalDate.of(2024, 12, 1),
        avbruddMerEnn6Måneder = true,
        vurdertAv = vurdertAv,
        vurdertTidspunkt = vurdertTidspunkt,
        vurdertIBehandling = vurdertIBehandling,
    )
}
