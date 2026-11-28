package br.com.emprestimosmotoristas.repository;

import br.com.emprestimosmotoristas.entity.Pagamento;
import br.com.emprestimosmotoristas.enums.StatusPagamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {
    
    List<Pagamento> findAllByEmprestimoId(Long emprestimoId);
    
    List<Pagamento> findAllByEmprestimoIdOrderByInformadoEmDesc(Long emprestimoId);
    
    List<Pagamento> findAllByEmprestimoIdAndStatus(Long emprestimoId, StatusPagamento status);
    
    List<Pagamento> findAllByStatus(StatusPagamento status);
    
    List<Pagamento> findAllByStatusAndConfirmadoEmIsNullOrderByInformadoEmAsc(StatusPagamento status);
    
    List<Pagamento> findAllByOrderByInformadoEmDesc();
    
    List<Pagamento> findAllByEmprestimoMotoristaId(Long motoristaId);
    
    List<Pagamento> findAllByEmprestimoMotoristaIdOrderByInformadoEmDesc(Long motoristaId);
    
    long countByStatus(StatusPagamento status);
    
    long countByStatusAndConfirmadoEmIsNull(StatusPagamento status);
    
    boolean existsByEmprestimoIdAndStatus(Long emprestimoId, StatusPagamento status);
}
