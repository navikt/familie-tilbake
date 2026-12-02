package no.nav.familie.tilbake.common.exceptionhandler

import io.ktor.http.HttpStatusCode
import no.nav.familie.tilbake.kontrakter.Ressurs
import no.nav.familie.tilbake.kontrakter.objectMapper
import no.nav.familie.tilbake.log.SecureLog
import no.nav.familie.tilbake.log.TracedLogger
import no.nav.familie.tilbake.log.callId
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.integrasjoner.feil.UnexpectedResponseException
import no.nav.tilbakekreving.kontrakter.frontend.models.ErrorDto
import org.springframework.core.NestedExceptionUtils
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingRequestHeaderException
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler

@Suppress("unused")
@ControllerAdvice
class ApiExceptionHandler {
    private val logger = TracedLogger.getLogger<ApiExceptionHandler>()

    private fun rootCause(throwable: Throwable): String = NestedExceptionUtils.getMostSpecificCause(throwable).javaClass.simpleName

    @ExceptionHandler(Throwable::class)
    fun handleThrowable(throwable: Throwable): ResponseEntity<Ressurs<Nothing>> {
        val logContext = SecureLog.Context.springContext()
        SecureLog.medContext(logContext) { error("En feil har oppstått", throwable) }
        logger.medContext(logContext) { error("En feil har oppstått: {}", rootCause(throwable)) }

        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Ressurs.failure(errorMessage = "Uventet feil", frontendFeilmelding = "En uventet feil oppstod."))
    }

    @ExceptionHandler(ApiFeil::class)
    fun handleThrowable(feil: ApiFeil): ResponseEntity<Ressurs<Nothing>> = ResponseEntity.status(feil.httpStatus).body(Ressurs.failure(frontendFeilmelding = feil.feil))

    @ExceptionHandler(Feil::class)
    fun handleThrowable(feil: Feil): ResponseEntity<Ressurs<Nothing>> {
        SecureLog.medContext(feil.logContext) {
            warn("En håndtert feil har oppstått({}): {}", feil.httpStatus, feil.message, feil)
        }
        logger.medContext(feil.logContext) {
            info("En håndtert feil har oppstått({}) exception={}: {}", feil.httpStatus, rootCause(feil), feil.message)
        }
        return ResponseEntity.status(feil.httpStatus).body(
            Ressurs.failure(
                errorMessage = feil.message,
                frontendFeilmelding = feil.frontendFeilmelding,
            ),
        )
    }

    @ExceptionHandler(ModellFeil::class)
    fun handleThrowable(feil: ModellFeil): ResponseEntity<ErrorDto> {
        val logContext = SecureLog.Context.medBehandling(feil.sporing.fagsakId, feil.sporing.behandlingId)
        logger.medContext(logContext) {
            error("En håndtert feil har oppstått: {}", feil.melding, feil)
        }
        val status = when (feil) {
            is ModellFeil.UgyldigOperasjonException -> HttpStatus.INTERNAL_SERVER_ERROR
            is ModellFeil.UtenforScopeException -> HttpStatus.METHOD_NOT_ALLOWED
            is ModellFeil.IngenTilgangException -> HttpStatus.FORBIDDEN
            is ModellFeil.BehandlingIkkeEndretException -> HttpStatus.CONFLICT
            is ModellFeil.IkkeFunnetException -> HttpStatus.NOT_FOUND
        }
        return ResponseEntity.status(status)
            .body(
                ErrorDto(
                    feil.tittel,
                    feil.melding,
                    traceId = callId() ?: "ukjent",
                ),
            )
    }

    @ExceptionHandler(UnexpectedResponseException::class)
    fun håndterThrowable(exception: UnexpectedResponseException): ResponseEntity<ErrorDto> {
        val logContext = SecureLog.Context.springContext()
        SecureLog.medContext(logContext) {
            error("Fikk ugyldig svar fra {}, status {}, svar {}", exception.endpoint, exception.statusCode, exception.response, exception)
        }
        logger.medContext(logContext) {
            error("Fikk ugyldig svar fra {}, status {}", exception.endpoint, exception.statusCode, exception)
        }
        if (exception.statusCode == HttpStatusCode.Forbidden) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(
                    ErrorDto(
                        tittel = "Du har ikke tilgang",
                        melding = meldingFraRespons(exception.response) ?: exception.message ?: "Ukjent feil",
                        traceId = callId() ?: "ukjent",
                    ),
                )
        }
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
            .body(
                ErrorDto(
                    tittel = "Feilet under kall til ${exception.endpoint}",
                    melding = exception.message ?: "Ukjent feil",
                    traceId = callId() ?: "ukjent",
                ),
            )
    }

    private fun meldingFraRespons(respons: String?): String? {
        if (respons.isNullOrBlank()) return null
        return runCatching {
            objectMapper.readTree(respons).path("message").takeIf { it.isTextual }?.asText()
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    @ExceptionHandler(ForbiddenError::class)
    fun handleThrowable(feil: ForbiddenError): ResponseEntity<Ressurs<Nothing>> {
        SecureLog.medContext(feil.logContext) {
            warn("En håndtert feil har oppstått: {}", feil.message, feil)
        }
        logger.medContext(feil.logContext) {
            info("En håndtert feil har oppstått exception={}: {}", rootCause(feil), feil.message)
        }
        return ResponseEntity
            .status(HttpStatus.FORBIDDEN)
            .body(Ressurs.ikkeTilgang(melding = feil.message ?: "Ikke tilgang", frontendFeilMelding = feil.frontendFeilmelding))
    }

    @ExceptionHandler(IntegrasjonException::class)
    fun handleThrowable(feil: IntegrasjonException): ResponseEntity<Ressurs<Nothing>> {
        SecureLog.medContext(feil.logContext) {
            error("Feil i integrasjoner har oppstått: uri={} data={}", feil.uri, feil.data, feil)
        }
        SecureLog.medContext(feil.logContext) {
            error("Feil i integrasjoner har oppstått exception=${rootCause(feil)}")
        }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Ressurs.failure(frontendFeilmelding = feil.message, error = feil.cause))
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleThrowable(feil: MethodArgumentNotValidException): ResponseEntity<Ressurs<Nothing>> {
        val feilmelding = StringBuilder()
        feil.bindingResult.fieldErrors.forEach { fieldError ->
            SecureLog.utenContext().error(
                "Validering feil har oppstått: field={} message={} verdi={}",
                fieldError.field,
                fieldError.defaultMessage,
                fieldError.rejectedValue,
            )
            logger.medContext(SecureLog.Context.springContext()) {
                error("Validering feil har oppstått: field={} message={}", fieldError.field, fieldError.defaultMessage)
            }
            feilmelding.append(fieldError.defaultMessage)
            feilmelding.append(";")
        }

        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Ressurs.failure(errorMessage = feilmelding.toString(), frontendFeilmelding = feilmelding.toString()))
    }

    @ExceptionHandler(MissingRequestHeaderException::class)
    fun handleThrowable(feil: MissingRequestHeaderException): ResponseEntity<Ressurs<Nothing>> {
        logger.medContext(SecureLog.Context.springContext()) {
            info("Mangler påkrevd header: {}", feil.headerName)
        }
        if (feil.headerName.equals(HttpHeaders.AUTHORIZATION, ignoreCase = true)) {
            return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(Ressurs.failure(errorMessage = "Missing or invalid bearer token", frontendFeilmelding = "Du må være innlogget"))
        }
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Ressurs.failure(errorMessage = feil.message, frontendFeilmelding = "Mangler påkrevd header"))
    }

    @ExceptionHandler(UgyldigKravgrunnlagFeil::class)
    fun handleThrowable(feil: UgyldigKravgrunnlagFeil): ResponseEntity<Ressurs<Nothing>> {
        SecureLog.medContext(feil.logContext) { error("En håndtert feil har oppstått - {}", feil.melding, feil) }
        logger.medContext(feil.logContext) { info("En håndtert feil har oppstått - {}", feil.melding) }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Ressurs.failure(frontendFeilmelding = feil.message))
    }

    @ExceptionHandler(UgyldigStatusmeldingFeil::class)
    fun handleThrowable(feil: UgyldigStatusmeldingFeil): ResponseEntity<Ressurs<Nothing>> {
        SecureLog.medContext(feil.logContext) { error("En håndtert feil har oppstått - {}", feil.melding, feil) }
        logger.medContext(feil.logContext) { info("En håndtert feil har oppstått - {}", feil.melding) }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Ressurs.failure(frontendFeilmelding = feil.message))
    }
}
