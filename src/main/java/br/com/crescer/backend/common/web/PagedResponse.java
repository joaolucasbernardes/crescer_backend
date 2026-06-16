package br.com.crescer.backend.common.web;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Envelope de listagem paginada, estável para a API (evita serializar {@code Page} do Spring Data
 * diretamente, cujo formato não é garantido entre versões).
 */
public record PagedResponse<T>(
    List<T> content, int page, int size, long totalElements, int totalPages) {

  public static <E, T> PagedResponse<T> from(Page<E> page, Function<E, T> mapper) {
    return new PagedResponse<>(
        page.getContent().stream().map(mapper).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages());
  }
}
