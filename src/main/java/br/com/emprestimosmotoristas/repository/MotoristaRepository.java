package br.com.emprestimosmotoristas.repository;

import br.com.emprestimosmotoristas.entity.Motorista;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MotoristaRepository extends JpaRepository<Motorista, Long> {
    
    Optional<Motorista> findByCpf(String cpf);
    
    Optional<Motorista> findByUsuarioId(Long usuarioId);
    
    List<Motorista> findAllByAtivoTrue();
    
    boolean existsByCpf(String cpf);
    
    long countByAtivoTrue();
}