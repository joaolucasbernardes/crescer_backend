package br.com.crescer.backend.user;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

  Optional<User> findByEmail(String email);

  boolean existsByEmail(String email);

  /** Usuários da clínica (escopo administrativo). User não é filtrado por tenant; escopo manual. */
  @Query("select u from User u where u.clinic.id = :clinicId order by u.name asc")
  List<User> findAllByClinic(@Param("clinicId") UUID clinicId);

  /** Busca escopada por clínica — evita gestão cruzada entre clínicas (P-06). */
  @Query("select u from User u where u.id = :id and u.clinic.id = :clinicId")
  Optional<User> findScopedById(@Param("id") UUID id, @Param("clinicId") UUID clinicId);

  /**
   * Conta administradores ativos da clínica, exceto um usuário — usado para impedir remover o
   * último admin (deixar a clínica sem quem administre).
   */
  @Query(
      "select count(u) from User u join u.roles r "
          + "where u.clinic.id = :clinicId and u.active = true and r = br.com.crescer.backend.user.Role.ADMIN "
          + "and u.id <> :excludeId")
  long countOtherActiveAdmins(@Param("clinicId") UUID clinicId, @Param("excludeId") UUID excludeId);
}
