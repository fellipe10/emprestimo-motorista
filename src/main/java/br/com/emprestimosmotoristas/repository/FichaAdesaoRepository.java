package br.com.emprestimosmotoristas.repository;

import br.com.emprestimosmotoristas.entity.FichaAdesao;
import br.com.emprestimosmotoristas.enums.StatusFicha;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FichaAdesaoRepository extends JpaRepository<FichaAdesao, Long> {
    
    List<FichaAdesao> findAllByMotoristaIdOrderByIdDesc(Long motoristaId);
    
    List<FichaAdesao> findAllByOrderByIdDesc();
    
    List<FichaAdesao> findAllByStatusOrderByIdDesc(StatusFicha status);
    
    boolean existsByMotoristaIdAndStatusIn(Long motoristaId, Collection<StatusFicha> statuses);
    
    long countByStatus(StatusFicha status);
    
    Optional<FichaAdesao> findByEmprestimoId(Long emprestimoId);
}
