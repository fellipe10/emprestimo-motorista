package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.enums.StatusFicha;
import br.com.emprestimosmotoristas.enums.StatusPagamento;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.FichaAdesaoRepository;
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
    private final FichaAdesaoRepository fichaAdesaoRepository;
    
    public long totalMotoristasAtivos() {
        return motoristaRepository.countByAtivoTrue();
    }
    
    public long totalEmprestimosAtivos() {
        return emprestimoRepository.countByStatus(StatusEmprestimo.ATIVO);
    }
    
    /** Atrasados + vencidos antecipadamente. */
    public long totalEmprestimosAtrasados() {
        return emprestimoRepository.countByStatusIn(List.of(StatusEmprestimo.ATRASADO, StatusEmprestimo.VENCIDO));
    }
    
    public long totalPagamentosPendentes() {
        return pagamentoRepository.countByStatusAndConfirmadoEmIsNull(StatusPagamento.PAGAMENTO);
    }
    
    public long totalFichasEmAnalise() {
        return fichaAdesaoRepository.countByStatus(StatusFicha.EM_ANALISE);
    }
    
    public BigDecimal totalAReceber() {
        BigDecimal total = emprestimoRepository.sumSaldoDevedorByStatusIn(CobrancaService.EM_ABERTO);
        return total != null ? total : BigDecimal.ZERO;
    }
    
    public Map<String, Object> resumo() {
        return Map.of(
                "motoristasAtivos", totalMotoristasAtivos(),
                "emprestimosAtivos", totalEmprestimosAtivos(),
                "emprestimosAtrasados", totalEmprestimosAtrasados(),
                "pagamentosPendentes", totalPagamentosPendentes(),
                "fichasEmAnalise", totalFichasEmAnalise(),
                "totalAReceber", totalAReceber()
                     );
    }
}
