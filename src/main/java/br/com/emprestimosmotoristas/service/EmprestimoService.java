package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.MotoristaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EmprestimoService {
    
    private final EmprestimoRepository emprestimoRepository;
    private final MotoristaRepository motoristaRepository;
    
    public List<Emprestimo> listarTodos() {
        return emprestimoRepository.findAll();
    }
    
    public List<Emprestimo> listarPorMotorista(Long motoristaId) {
        return emprestimoRepository.findAllByMotoristaIdAndStatusIn(
                motoristaId,
                List.of(StatusEmprestimo.ATIVO, StatusEmprestimo.ATRASADO)
                                                                   );
    }
    
    public List<Emprestimo> listarPorStatus(StatusEmprestimo status) {
        return emprestimoRepository.findAllByStatusIn(List.of(status));
    }
    
    public Emprestimo buscarPorId(Long id) {
        return emprestimoRepository.findById(id)
                                   .orElseThrow(() -> new RuntimeException("Empréstimo não encontrado: " + id));
    }
    
    @Transactional
    public Emprestimo criar(Emprestimo emprestimo, Long motoristaId) {

        Motorista motorista = motoristaRepository.findById(motoristaId)
                                                 .orElseThrow(() -> new RuntimeException("Motorista não encontrado: " + motoristaId));

        boolean temAtivo = emprestimoRepository
                .findAllByMotoristaIdAndStatusIn(
                        motoristaId,
                        List.of(StatusEmprestimo.ATIVO, StatusEmprestimo.ATRASADO)
                                                )
                .stream()
                .findAny()
                .isPresent();

        if (temAtivo) {
            throw new RuntimeException("Motorista já possui um empréstimo ativo ou atrasado.");
        }

        emprestimo.setMotorista(motorista);

        if (emprestimo.getStatus() == null) {
            emprestimo.setStatus(StatusEmprestimo.ATIVO);
        }

        if (emprestimo.getSaldoDevedor() == null) {
            emprestimo.setSaldoDevedor(emprestimo.getValorEmprestado());
        }

        return emprestimoRepository.save(emprestimo);
    }
    
    @Transactional
    public void cancelar(Long id) {
        
        Emprestimo emprestimo = buscarPorId(id);
        
        if (emprestimo.getStatus() == StatusEmprestimo.QUITADO) {
            throw new RuntimeException("Empréstimo quitado não pode ser cancelado.");
        }
        
        emprestimo.setStatus(StatusEmprestimo.CANCELADO);
        
        emprestimoRepository.save(emprestimo);
    }
    
    @Transactional
    public void verificarEAtualizarAtrasos() {
        
        List<Emprestimo> ativos = emprestimoRepository.findAllByStatusIn(
                List.of(StatusEmprestimo.ATIVO)
                                                                        );
        
        // futura rotina de atraso
    }
}