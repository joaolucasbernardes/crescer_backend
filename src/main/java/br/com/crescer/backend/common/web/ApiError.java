package br.com.crescer.backend.common.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

/** Envelope de erro padrão da API: mensagem ao usuário e, quando houver, erros por campo. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String message, Map<String, String> errors) {

  public static ApiError of(String message) {
    return new ApiError(message, null);
  }
}
