package br.com.emprestimosmotoristas.repository;

import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.PerfilUsuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    
    Optional<Usuario> findByUsername(String username);
    
    boolean existsByUsername(String username);

    List<Usuario> findAllByPerfilOrderByNomeAsc(PerfilUsuario perfil);

    long countByPerfilAndAtivoTrue(PerfilUsuario perfil);
}