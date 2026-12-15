package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.barnetillegg.BarnRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.RepositoryProvider

internal fun barnOgInstitusjonSjekker(repositoryProvider: RepositoryProvider): Map<Definisjon, EndretSjekk<*>> {
    val barn = repositoryProvider.provide<BarnRepository>()
    val institusjon = repositoryProvider.provide<InstitusjonsoppholdRepository>()
    return mapOf(
        Definisjon.AVKLAR_BARNETILLEGG to barn.sjekk { grunnlag ->
            val oppgitteBarn = grunnlag?.saksbehandlerOppgitteBarn?.barn.orEmpty().toSet()
            val vurderteBarn = grunnlag?.vurderteBarn?.barn.orEmpty().associate {
                it.ident to it.vurderinger.toSet()
            }
            oppgitteBarn to vurderteBarn
        },
        Definisjon.AVKLAR_SONINGSFORRHOLD to institusjon.sjekk {
            it?.soningsVurderinger?.vurderinger.orEmpty().toSet()
        },
        Definisjon.AVKLAR_HELSEINSTITUSJON to institusjon.sjekk { grunnlag ->
            grunnlag?.helseoppholdvurderinger?.vurderinger.orEmpty().map {
                Helseopphold(
                    it.periode, it.oppholdId, it.begrunnelse, it.faarFriKostOgLosji,
                    it.forsoergerEktefelle, it.harFasteUtgifter, it.erHistoriskUtenReduksjonsberegning
                )
            }.toSet()
        }
    )
}

private data class Helseopphold(
    val periode: Periode,
    val oppholdId: String?,
    val begrunnelse: String,
    val fårFriKostOgLosji: Boolean,
    val forsørgerEktefelle: Boolean?,
    val harFasteUtgifter: Boolean?,
    val erHistoriskUtenReduksjonsberegning: Boolean
)
