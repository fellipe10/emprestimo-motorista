package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.config.CobrancaProperties;
import br.com.emprestimosmotoristas.entity.ConfiguracaoSistema;
import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.repository.ConfiguracaoSistemaRepository;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Configurações que o admin altera pela tela (sem mexer no servidor).
 * Se ainda não foi salva nenhuma configuração, vale o valor padrão do
 * application.properties / variável de ambiente (CHAVE_PIX_PAGAMENTO).
 */
@Service
@RequiredArgsConstructor
public class ConfiguracaoService {

    public static final int TAMANHO_MAXIMO_CHAVE = 200;

    private final ConfiguracaoSistemaRepository configuracaoRepository;
    private final EmprestimoRepository emprestimoRepository;
    private final CobrancaProperties props;

    /** Chave PIX atual para pagamento das parcelas (usada em novas fichas e novos empréstimos). */
    @Transactional(readOnly = true)
    public String getChavePixPagamento() {
        return configuracaoRepository.findById(ConfiguracaoSistema.ID_UNICO)
                                     .map(ConfiguracaoSistema::getChavePixPagamento)
                                     .map(c -> c == null ? "" : c)
                                     .orElseGet(() -> props.getChavePixPagamento() == null ? "" : props.getChavePixPagamento());
    }

    @Transactional(readOnly = true)
    public ConfiguracaoSistema atual() {
        return configuracaoRepository.findById(ConfiguracaoSistema.ID_UNICO)
                                     .orElseGet(() -> ConfiguracaoSistema.builder()
                                                                         .id(ConfiguracaoSistema.ID_UNICO)
                                                                         .chavePixPagamento(props.getChavePixPagamento())
                                                                         .build());
    }

    /** Quantos empréstimos em aberto estão com uma chave diferente da atual. */
    @Transactional(readOnly = true)
    public long contarEmAbertoComChaveDiferente() {
        String atual = getChavePixPagamento();
        return emprestimoRepository.findAllByStatusIn(CobrancaService.EM_ABERTO).stream()
                                   .filter(e -> !Objects.equals(normalizar(e.getChavePixPagamento()), atual))
                                   .count();
    }

    /**
     * Salva a nova chave PIX.
     *
     * @param aplicarNosEmAberto se true, troca também a chave dos empréstimos em aberto
     *                           (ativos, atrasados e vencidos). Fichas já assinadas não mudam,
     *                           pois o texto aceito pelo motorista não pode ser alterado.
     * @return quantidade de empréstimos atualizados
     */
    @Transactional
    public int salvarChavePix(String novaChave, boolean aplicarNosEmAberto, String usuario) {
        String chave = normalizar(novaChave);
        if (chave.isEmpty()) {
            throw new RuntimeException("Informe a chave PIX.");
        }
        if (chave.length() > TAMANHO_MAXIMO_CHAVE) {
            throw new RuntimeException("A chave PIX pode ter no máximo " + TAMANHO_MAXIMO_CHAVE + " caracteres.");
        }

        ConfiguracaoSistema cfg = configuracaoRepository.findById(ConfiguracaoSistema.ID_UNICO)
                                                        .orElseGet(() -> ConfiguracaoSistema.builder()
                                                                                            .id(ConfiguracaoSistema.ID_UNICO)
                                                                                            .build());
        cfg.setChavePixPagamento(chave);
        cfg.setAtualizadoEm(LocalDateTime.now());
        cfg.setAtualizadoPor(usuario);
        configuracaoRepository.save(cfg);

        if (!aplicarNosEmAberto) {
            return 0;
        }
        List<Emprestimo> emAberto = emprestimoRepository.findAllByStatusIn(CobrancaService.EM_ABERTO);
        int alterados = 0;
        for (Emprestimo e : emAberto) {
            if (!chave.equals(normalizar(e.getChavePixPagamento()))) {
                e.setChavePixPagamento(chave);
                alterados++;
            }
        }
        emprestimoRepository.saveAll(emAberto);
        return alterados;
    }

    private static String normalizar(String s) {
        return s == null ? "" : s.trim();
    }
}
