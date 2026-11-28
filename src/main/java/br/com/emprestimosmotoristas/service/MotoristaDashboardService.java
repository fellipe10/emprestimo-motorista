package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.entity.Pagamento;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.MotoristaRepository;
import br.com.emprestimosmotoristas.repository.PagamentoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MotoristaDashboardService {
    
    private final MotoristaRepository motoristaRepository;
    private final EmprestimoRepository emprestimoRepository;
    private final PagamentoRepository pagamentoRepository;
    
    public Optional<Motorista> buscarPorUsuarioId(Long usuarioId) {
        return motoristaRepository.findByUsuarioId(usuarioId);
    }
    
    /** Empréstimo em aberto (ativo, atrasado ou vencido antecipadamente). */
    public Optional<Emprestimo> emprestimoAtivo(Long motoristaId) {
        return emprestimoRepository
                .findAllByMotoristaIdAndStatusIn(motoristaId, CobrancaService.EM_ABERTO)
                .stream().findFirst();
    }
    
    public List<Pagamento> historicoPagamentos(Long emprestimoId) {
        return pagamentoRepository.findAllByEmprestimoIdOrderByInformadoEmDesc(emprestimoId);
    }
}
