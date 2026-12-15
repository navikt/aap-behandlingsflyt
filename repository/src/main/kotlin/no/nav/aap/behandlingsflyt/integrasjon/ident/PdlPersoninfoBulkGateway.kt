package no.nav.aap.behandlingsflyt.integrasjon.ident

import no.nav.aap.behandlingsflyt.integrasjon.pdl.IdentVariables
import no.nav.aap.behandlingsflyt.integrasjon.pdl.PdlGatewayImpl
import no.nav.aap.behandlingsflyt.integrasjon.pdl.PdlNavnDataBolk
import no.nav.aap.behandlingsflyt.integrasjon.pdl.PdlParser
import no.nav.aap.behandlingsflyt.integrasjon.pdl.PdlPersonNavnDataResponse
import no.nav.aap.behandlingsflyt.integrasjon.pdl.PdlRequest
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoBulkGateway
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.adapters.Personinfo
import org.intellij.lang.annotations.Language

@Suppress("GraphQLUnresolvedReference")
object PdlPersoninfoBulkGateway : PersoninfoBulkGateway {


    override fun hentPersoninfoForIdenter(identer: List<Ident>): List<Personinfo> {
        val request = PdlRequest(PERSONINFO_BOLK_QUERY, IdentVariables(identer = identer.map { it.identifikator }))
        val response: PdlPersonNavnDataResponse = PdlGatewayImpl.query(request)

        return response.data?.hentPersonBolk?.map { person -> mapPersoninformasjon(person) }.orEmpty()
    }

    private fun mapPersoninformasjon(data: PdlNavnDataBolk): Personinfo {
        val navn = data.person?.navn?.firstOrNull()
        val fødselsdato = PdlParser.utledFødselsdato(data.person?.foedselsdato)?.toLocalDate()

        if (navn == null) {
            return Personinfo(
                Ident(data.ident!!),
                fødselsdato = fødselsdato,
                fornavn = "Ukjent",
                mellomnavn = null,
                etternavn = null
            )
        }

        return Personinfo(
            Ident(data.ident!!),
            fødselsdato = fødselsdato,
            fornavn = navn.fornavn,
            mellomnavn = navn.mellomnavn,
            etternavn = navn.etternavn
        )
    }
}


@Language("GraphQL")
val PERSONINFO_BOLK_QUERY = $$"""
        query($identer: [ID!]!) {
            hentPersonBolk(identer: $identer) {
                ident,
                person {
                    navn(historikk: false) {
                        fornavn
                        mellomnavn
                        etternavn
                    }
                    foedselsdato {
                        foedselsdato
                    }
                },
                code
            }
        }
    """.trimIndent()






