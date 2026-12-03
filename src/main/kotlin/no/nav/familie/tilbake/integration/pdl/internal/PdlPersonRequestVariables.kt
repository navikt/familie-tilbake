package no.nav.familie.tilbake.integration.pdl.internal

data class PdlHentPersonRequestVariables(
    val ident: String,
    val hentKjoenn: Boolean,
)

data class PdlPersonRequestVariables(
    var ident: String,
)

data class PdlPersonBolkRequestVariables(
    var identer: List<String>,
)
