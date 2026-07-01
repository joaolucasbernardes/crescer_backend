package br.com.crescer.backend.admin;

import br.com.crescer.backend.admin.dto.AdminUserResponse;
import br.com.crescer.backend.user.User;
import org.mapstruct.Mapper;

/** Converte {@link User} para o DTO administrativo, sem expor senha nem segredo de MFA. */
@Mapper(componentModel = "spring")
public interface AdminUserMapper {

  AdminUserResponse toResponse(User user);
}
