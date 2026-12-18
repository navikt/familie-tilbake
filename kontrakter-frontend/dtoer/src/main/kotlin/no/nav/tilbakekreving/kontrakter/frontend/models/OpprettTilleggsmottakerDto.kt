package no.nav.tilbakekreving.kontrakter.frontend.models

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "tilleggsmottakerType")
@JsonSubTypes(
    JsonSubTypes.Type(value = OpprettFullmektigDto::class, name = "fullmektig"),
    JsonSubTypes.Type(value = OpprettVergeDto::class, name = "verge"),
)
sealed interface OpprettTilleggsmottakerDto
