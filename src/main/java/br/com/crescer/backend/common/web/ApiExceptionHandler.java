package br.com.crescer.backend.common.web;

import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Tratamento central de erros: mensagens genéricas ao cliente, sem vazar stack/detalhe interno
 * (P-07, A10). Erros de validação retornam o campo problemático.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
    Map<String, String> errors = new HashMap<>();
    for (var error : ex.getBindingResult().getFieldErrors()) {
      errors.putIfAbsent(error.getField(), error.getDefaultMessage());
    }
    return ResponseEntity.badRequest().body(new ApiError("Dados inválidos.", errors));
  }

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ApiError> handleAuthentication(AuthenticationException ex) {
    // Mensagem genérica: não distinguir e-mail inexistente de senha errada (P-07).
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(ApiError.of("Credenciais inválidas."));
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of("Acesso negado."));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex) {
    return ResponseEntity.badRequest().body(ApiError.of("Corpo da requisição inválido."));
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ApiError> handleNotFound(NoResourceFoundException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("Recurso não encontrado."));
  }

  // Cobre ResponseStatusException (ex.: 429 do rate limit, 401 de refresh) e exceções de
  // framework como NoResourceFoundException (404) — preservando o status correto.
  @ExceptionHandler(ErrorResponseException.class)
  public ResponseEntity<ApiError> handleErrorResponse(ErrorResponseException ex) {
    String detail = ex.getBody().getDetail();
    String message = detail != null ? detail : "Erro na requisição.";
    return ResponseEntity.status(ex.getStatusCode()).body(ApiError.of(message));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
    // O detalhe fica só no log interno; o cliente recebe mensagem genérica.
    LOG.error("Erro não tratado", ex);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(ApiError.of("Erro interno. Tente novamente mais tarde."));
  }
}
