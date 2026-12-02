package br.edu.cesar.bloodell.suporte.dados;

import br.edu.cesar.bloodell.suporte.dados.orm.Usuario;
import java.util.Optional;
import java.util.List;
import br.edu.cesar.bloodell.suporte.negocio.dominio.Perfil;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepositoryJpa extends JpaRepository<Usuario, Long> {
    @Query("select u from Usuario u where lower(trim(u.email)) = :email")
    Optional<Usuario> buscarPorEmail(@Param("email") String email);

    List<Usuario> findByPerfil(Perfil perfil);
}
