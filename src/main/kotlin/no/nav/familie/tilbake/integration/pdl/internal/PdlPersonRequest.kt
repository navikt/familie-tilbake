package no.nav.familie.tilbake.integration.pdl.internal

data class PdlPersonRequest<T>(
    val variables: T,
    val query: String,
)

data class PdlPersonBolkRequest(
    val variables: PdlPersonBolkRequestVariables,
    val query: String,
)
