package no.nav.tilbakekreving.api

import no.nav.familie.tilbake.sikkerhet.ValideringContext
import no.nav.security.token.support.core.api.ProtectedWithClaims
import no.nav.tilbakekreving.TilbakekrevingService
import no.nav.tilbakekreving.breeeev.mottaker.Addresse
import no.nav.tilbakekreving.breeeev.mottaker.Hovedmottaker
import no.nav.tilbakekreving.breeeev.mottaker.ManuellAddresse
import no.nav.tilbakekreving.breeeev.mottaker.Tilleggsmottaker
import no.nav.tilbakekreving.brev.mottaker.Poststed
import no.nav.tilbakekreving.kontrakter.frontend.apis.BrevmottakerApi
import no.nav.tilbakekreving.kontrakter.frontend.models.FregAdresseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FullmektigDto
import no.nav.tilbakekreving.kontrakter.frontend.models.FullmektigMottakerDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedmottakerAdresseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.ManuellAdresseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.ManuellMottakerDto
import no.nav.tilbakekreving.kontrakter.frontend.models.NorskAdresseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OpprettFullmektigDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OpprettTilleggsmottakerDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OpprettVergeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.OrganisasjonDto
import no.nav.tilbakekreving.kontrakter.frontend.models.PersonDto
import no.nav.tilbakekreving.kontrakter.frontend.models.TilleggsmottakerDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UtenlandskAdresseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VergeDto
import no.nav.tilbakekreving.kontrakter.frontend.models.VergeMottakerDto
import no.nav.tilbakekreving.repository.TilbakekrevingFilter
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import java.util.UUID

@Component
@ProtectedWithClaims(issuer = "azuread")
class BrevmottakerApiController(
    private val tilbakekrevingService: TilbakekrevingService,
) : BrevmottakerApi {
    override fun brevmottakerHentPoststeder(): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(Poststed.alle)
    }

    override fun brevmottakerEndreHovedmottaker(
        tilbakekrevingId: String,
        hovedmottakerAdresseDto: HovedmottakerAdresseDto,
    ): ResponseEntity<HovedmottakerAdresseDto> {
        val hovedmottaker = hovedmottakerAdresseDto.tilDomene()
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.tilbakekreving(tilbakekrevingId),
            valideringContext = ValideringContext.EndreBrevmottaker,
        ) { tilbakekreving, sideeffektContext ->
            ResponseEntity.ok(tilbakekreving.brevmottakere.oppdaterBrevmottaker(sideeffektContext, hovedmottaker))
        } ?: ResponseEntity.notFound().build()
    }

    override fun brevmottakerEndreTilleggsmottaker(tilbakekrevingId: String, brevmottakerId: UUID, tilleggsmottakerDto: TilleggsmottakerDto): ResponseEntity<TilleggsmottakerDto> {
        val tilleggsmottaker = when (tilleggsmottakerDto) {
            is FullmektigDto -> tilleggsmottakerDto.mottaker.tilFullmektig(tilleggsmottakerDto.id)
            is VergeDto -> tilleggsmottakerDto.mottaker.tilVerge(tilleggsmottakerDto.id)
        }
        return oppdaterTilleggsmottaker(tilbakekrevingId, tilleggsmottaker)
    }

    override fun brevmottakerLeggTilTilleggsmottaker(tilbakekrevingId: String, opprettTilleggsmottakerDto: OpprettTilleggsmottakerDto): ResponseEntity<TilleggsmottakerDto> {
        val id = UUID.randomUUID()
        val tilleggsmottaker = when (opprettTilleggsmottakerDto) {
            is OpprettFullmektigDto -> opprettTilleggsmottakerDto.mottaker.tilFullmektig(id)
            is OpprettVergeDto -> opprettTilleggsmottakerDto.mottaker.tilVerge(id)
        }
        return oppdaterTilleggsmottaker(tilbakekrevingId, tilleggsmottaker)
    }

    private fun oppdaterTilleggsmottaker(tilbakekrevingId: String, tilleggsmottaker: Tilleggsmottaker): ResponseEntity<TilleggsmottakerDto> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.tilbakekreving(tilbakekrevingId),
            valideringContext = ValideringContext.EndreTilleggsmottaker,
        ) { tilbakekreving, sideeffektContext ->
            ResponseEntity.ok(tilbakekreving.brevmottakere.oppdaterTilleggsmottaker(sideeffektContext, tilleggsmottaker))
        } ?: ResponseEntity.notFound().build()
    }

    override fun brevmottakerSlettBrevmottaker(tilbakekrevingId: String, brevmottakerId: UUID): ResponseEntity<Unit> {
        return tilbakekrevingService.endreTilbakekreving(
            filter = TilbakekrevingFilter.tilbakekreving(tilbakekrevingId),
            valideringContext = ValideringContext.FjernTilleggsmottaker,
        ) { tilbakekreving, sideeffektContext ->
            ResponseEntity.ok(tilbakekreving.brevmottakere.fjernTilleggsmottaker(sideeffektContext, brevmottakerId, tilbakekreving.sporingsinformasjon()))
        } ?: ResponseEntity.notFound().build()
    }

    private fun VergeMottakerDto.tilVerge(id: UUID): Tilleggsmottaker = when (this) {
        is ManuellAdresseDto -> Tilleggsmottaker.VergeMedManuellAddresse(
            navn = navn,
            addresse = mottaker.tilDomene(id),
        )
        is PersonDto -> Tilleggsmottaker.VergeMedFolkeregistrertAddresse(
            id = id,
            fødselsnummer = ident,
        )
    }

    private fun FullmektigMottakerDto.tilFullmektig(id: UUID): Tilleggsmottaker = when (this) {
        is ManuellAdresseDto -> Tilleggsmottaker.FullmektigMedManuellAddresse(
            navn = navn,
            addresse = mottaker.tilDomene(id),
        )
        is OrganisasjonDto -> Tilleggsmottaker.FullmektigMedOrganisasjonsnummer(
            id = id,
            navn = navn ?: "",
            organisasjonsnummer = organisasjonsnummer,
        )
        is PersonDto -> Tilleggsmottaker.FullmektigPerson(
            id = id,
            fødselsnummer = ident,
        )
    }

    private fun ManuellMottakerDto.tilDomene(id: UUID): ManuellAddresse = when (this) {
        is NorskAdresseDto -> Addresse.Norsk(id = id, addresselinje = gate, postnummer = postnummer)
        is UtenlandskAdresseDto -> Addresse.Utenlandsk(id = id, land = land, addresselinje = adresse)
    }

    private fun HovedmottakerAdresseDto.tilDomene(): Hovedmottaker = when (this) {
        is FregAdresseDto -> Hovedmottaker.FolkeregistrertAddresse
        is ManuellMottakerDto -> tilDomene(UUID.randomUUID()) as Hovedmottaker
    }
}
