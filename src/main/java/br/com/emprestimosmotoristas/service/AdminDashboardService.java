package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.enums.StatusPagamento;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.MotoristaRepository;
import br.com.emprestimosmotoristas.repository.PagamentoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminDashboardService {
    
    private final MotoristaRepository motoristaRepository;
    private final EmprestimoRepository emprestimoRepository;
    private final PagamentoRepository pagamentoRepository;
    
    public long totalMotoristasAtivos() {
        return motoristaRepository.countByAtivoTrue();
    }
    
    public long totalEmprestimosAtivos() {
        return emprestimoRepository.countByStatus(StatusEmprestimo.ATIVO);
    }
    
    public long totalEmprestimosAtrasados() {
        return emprestimoRepository.countByStatus(StatusEmprestimo.ATRASADO);
    }
    
    public long totalPagamentosPendentes() {
        return pagamentoRepository.countByStatusAndConfirmadoEmIsNull(StatusPagamento.PAGAMENTO);
    }
    
    public BigDecimal totalAReceber() {
        return emprestimoRepository.sumSaldoDevedorByStatusIn(
                List.of(StatusEmprestimo.ATIVO, StatusEmprestimo.ATRASADO));
    }
    
    public Map<String, Object> resumo() {
        return Map.of(
                "motoristasAtivos", totalMotoristasAtivos(),
                "emprestimosAtivos", totalEmprestimosAtivos(),
                "emprestimosAtrasados", totalEmprestimosAtrasados(),
                "pagamentosPendentes", totalPagamentosPendentes(),
                "totalAReceber", totalAReceber() != null ? totalAReceber() : BigDecimal.ZERO
                     );
    }
}