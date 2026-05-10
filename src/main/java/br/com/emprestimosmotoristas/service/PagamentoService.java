package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Pagamento;
import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.enums.StatusPagamento;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.PagamentoRepository;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PagamentoService {
    
    private final PagamentoRepository pagamentoRepository;
    private final EmprestimoRepository emprestimoRepository;
    private final UsuarioRepository usuarioRepository;
    
    public List<Pagamento> listarTodos() {
        return pagamentoRepository.findAll();
    }
    
    public List<Pagamento> listarPorEmprestimo(Long emprestimoId) {
        return pagamentoRepository.findAllByEmprestimoIdOrderByInformadoEmDesc(emprestimoId);
    }
    
    public List<Pagamento> listarPendentes() {
        return pagamentoRepository.findAllByStatus(StatusPagamento.PAGAMENTO)
                                  .stream()
                                  .filter(p -> p.getConfirmadoEm() == null)
                                  .toList();
    }
    
    public List<Pagamento> listarPorMotorista(Long motoristaId) {
        return pagamentoRepository.findAllByEmprestimoMotoristaId(motoristaId);
    }
    
    public Pagamento buscarPorId(Long id) {
        return pagamentoRepository.findById(id)
                                  .orElseThrow(() -> new RuntimeException("Pagamento não encontrado: " + id));
    }
    
    // ── REGISTRAR PAGAMENTO (motorista ou admin) ──────────────────────────────
    @Transactional
    public Pagamento registrar(Long emprestimoId, BigDecimal valor, String observacoes) {
        Emprestimo emprestimo = buscarEmprestimoAtivo(emprestimoId);
        
        Pagamento pagamento = Pagamento.builder()
                                       .emprestimo(emprestimo)
                                       .valor(valor)
                                       .observacoes(observacoes)
                                       .status(StatusPagamento.PAGAMENTO)
                                       .build();
        
        // @PrePersist define informadoEm e acrescimo = ZERO
        return pagamentoRepository.save(pagamento);
    }
    
    // ── CONFIRMAR PAGAMENTO (admin) ───────────────────────────────────────────
    @Transactional
    public void confirmar(Long pagamentoId) {
        Pagamento pagamento = buscarPorId(pagamentoId);
        
        if (pagamento.getConfirmadoEm() != null) {
            throw new RuntimeException("Pagamento já foi confirmado.");
        }
        
        if (pagamento.getStatus() == StatusPagamento.CANCELAMENTO) {
            throw new RuntimeException("Pagamento cancelado não pode ser confirmado.");
        }
        
        Emprestimo emprestimo = pagamento.getEmprestimo();
        
        // Abate o valor do saldo devedor
        BigDecimal novoSaldo = emprestimo.getSaldoDevedor().subtract(pagamento.getValor());
        
        // Garante que saldo não fique negativo
        if (novoSaldo.compareTo(BigDecimal.ZERO) < 0) {
            novoSaldo = BigDecimal.ZERO;
        }
        
        emprestimo.setSaldoDevedor(novoSaldo);
        
        // Se zerou, quita o empréstimo
        if (novoSaldo.compareTo(BigDecimal.ZERO) == 0) {
            emprestimo.setStatus(StatusEmprestimo.QUITADO);
            
            // Registra movimentação de quitação
            Pagamento quitacao = Pagamento.builder()
                                          .emprestimo(emprestimo)
                                          .valor(BigDecimal.ZERO)
                                          .status(StatusPagamento.QUITACAO)
                                          .observacoes("Empréstimo quitado automaticamente.")
                                          .build();
            pagamentoRepository.save(quitacao);
        }
        
        // Marca confirmação
        pagamento.setConfirmadoEm(LocalDateTime.now());
        pagamento.setConfirmadoPor(getUsuarioLogado());
        
        emprestimoRepository.save(emprestimo);
        pagamentoRepository.save(pagamento);
    }
    
    // ── LANÇAR ACRÉSCIMO POR ATRASO (admin) ──────────────────────────────────
    @Transactional
    public void lancarAcrescimo(Long emprestimoId) {
        Emprestimo emprestimo = emprestimoRepository.findById(emprestimoId)
                                                    .orElseThrow(() -> new RuntimeException("Empréstimo não encontrado."));
        
        if (emprestimo.getStatus() == StatusEmprestimo.QUITADO
            || emprestimo.getStatus() == StatusEmprestimo.CANCELADO) {
            throw new RuntimeException("Empréstimo não está ativo para lançar acréscimo.");
        }
        
        BigDecimal acrescimo = emprestimo.getAcrescimoPorAtraso();
        
        // Adiciona acréscimo ao saldo devedor
        emprestimo.setSaldoDevedor(emprestimo.getSaldoDevedor().add(acrescimo));
        emprestimo.setStatus(StatusEmprestimo.ATRASADO);
        
        // Registra movimentação de acréscimo
        Pagamento movimentacao = Pagamento.builder()
                                          .emprestimo(emprestimo)
                                          .valor(acrescimo)
                                          .acrescimo(acrescimo)
                                          .status(StatusPagamento.ACRESCIMO_ATRASO)
                                          .observacoes("Acréscimo por atraso lançado pelo administrador.")
                                          .confirmadoEm(LocalDateTime.now())
                                          .confirmadoPor(getUsuarioLogado())
                                          .build();
        
        emprestimoRepository.save(emprestimo);
        pagamentoRepository.save(movimentacao);
    }
    
    // ── CANCELAR PAGAMENTO (admin) ────────────────────────────────────────────
    @Transactional
    public void cancelar(Long pagamentoId) {
        Pagamento pagamento = buscarPorId(pagamentoId);
        
        if (pagamento.getConfirmadoEm() != null) {
            throw new RuntimeException("Pagamento já confirmado não pode ser cancelado. Entre em contato com o suporte.");
        }
        
        pagamento.setStatus(StatusPagamento.CANCELAMENTO);
        pagamentoRepository.save(pagamento);
    }
    
    // ── HELPERS ───────────────────────────────────────────────────────────────
    private Emprestimo buscarEmprestimoAtivo(Long emprestimoId) {
        Emprestimo emprestimo = emprestimoRepository.findById(emprestimoId)
                                                    .orElseThrow(() -> new RuntimeException("Empréstimo não encontrado."));
        
        if (emprestimo.getStatus() == StatusEmprestimo.QUITADO) {
            throw new RuntimeException("Este empréstimo já está quitado.");
        }
        
        if (emprestimo.getStatus() == StatusEmprestimo.CANCELADO) {
            throw new RuntimeException("Este empréstimo foi cancelado.");
        }
        
        return emprestimo;
    }
    
    private Usuario getUsuarioLogado() {
        String username = SecurityContextHolder.getContext()
                                               .getAuthentication().getName();
        return usuarioRepository.findByUsername(username).orElse(null);
    }
}