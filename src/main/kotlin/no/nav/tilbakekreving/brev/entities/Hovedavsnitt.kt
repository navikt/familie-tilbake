package no.nav.tilbakekreving.brev.entities

import no.nav.tilbakekreving.kontrakter.frontend.models.PakrevdBegrunnelseDto
import no.nav.tilbakekreving.kontrakter.frontend.models.PakrevdBegrunnelseUpdateItemDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RentekstElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RotElementDto
import no.nav.tilbakekreving.kontrakter.frontend.models.RotElementUpdateItemDto
import no.nav.tilbakekreving.kontrakter.frontend.models.UnderavsnittElementDto

data class HovedavsnittEntity(
    val underavsnitt: List<UnderavsnittEntity>,
)

data class UnderavsnittEntity(
    val type: Type,
    val tittel: String?,
    val tekst: String?,
    val underavsnitt: List<UnderavsnittEntity>?,
) {
    enum class Type {
        RENTEKST,
        UNDERAVSNITT,
    }
}

fun tilEntity(dto: RotElementUpdateItemDto): UnderavsnittEntity? {
    return when (dto) {
        is RentekstElementDto -> UnderavsnittEntity(
            type = UnderavsnittEntity.Type.RENTEKST,
            tittel = null,
            tekst = dto.tekst,
            underavsnitt = null,
        )

        is UnderavsnittElementDto -> UnderavsnittEntity(
            type = UnderavsnittEntity.Type.UNDERAVSNITT,
            tittel = dto.tittel,
            tekst = null,
            underavsnitt = dto.underavsnitt.mapNotNull(::tilEntity),
        )

        is PakrevdBegrunnelseDto, is PakrevdBegrunnelseUpdateItemDto -> null
    }
}

fun mapUnderavsnitt(
    avsnitt: UnderavsnittEntity,
): RotElementDto {
    return when (avsnitt.type) {
        UnderavsnittEntity.Type.RENTEKST -> RentekstElementDto(
            tekst = avsnitt.tekst!!,
        )

        UnderavsnittEntity.Type.UNDERAVSNITT -> UnderavsnittElementDto(
            tittel = avsnitt.tittel!!,
            underavsnitt = avsnitt.underavsnitt!!.map { RentekstElementDto(it.tekst!!) },
        )
    }
}
