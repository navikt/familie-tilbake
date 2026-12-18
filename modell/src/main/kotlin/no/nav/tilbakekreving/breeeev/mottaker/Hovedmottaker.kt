package no.nav.tilbakekreving.breeeev.mottaker

import no.nav.tilbakekreving.entities.AddresseEntity
import no.nav.tilbakekreving.kontrakter.frontend.models.FregAdresseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.HovedmottakerAdresseDto

sealed interface Hovedmottaker : Addresse, Brevmottaker {
    fun tilFrontendDto(): HovedmottakerAdresseDto

    data object FolkeregistrertAddresse : Hovedmottaker {
        override fun tilFrontendDto(): HovedmottakerAdresseDto {
            return FregAdresseDto
        }

        override fun tilEntity(tilbakekrevingRef: String, navn: String?, tilleggsmottakerType: Tilleggsmottaker.TilleggsmottakerType?): AddresseEntity? {
            return null
        }
    }
}
