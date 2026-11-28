package br.com.emprestimosmotoristas.repository;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface EmprestimoRepository extends JpaRepository<Emprestimo, Long> {
    
    List<Emprestimo> findAllByOrderByIdDesc();
    
    List<Emprestimo> findAllByStatusIn(List<StatusEmprestimo> statuses);
    
    List<Emprestimo> findAllByStatusInOrderByIdDesc(List<StatusEmprestimo> statuses);
    
    List<Emprestimo> findAllByMotoristaIdAndStatusIn(Long motoristaId, List<StatusEmprestimo> statuses);
    
    List<Emprestimo> findAllByMotoristaIdOrderByIdDesc(Long motoristaId);
    
    long countByStatus(StatusEmprestimo status);
    
    long countByStatusIn(List<StatusEmprestimo> statuses);
    
    List<Emprestimo> findTop10ByOrderByDataInicioDesc();
    
    @Query("SELECT COALESCE(SUM(e.saldoDevedor), 0) FROM Emprestimo e WHERE e.status IN :statuses")
    BigDecimal sumSaldoDevedorByStatusIn(List<StatusEmprestimo> statuses);
}
