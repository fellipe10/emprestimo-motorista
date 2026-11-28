package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.config.CobrancaProperties;
import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.FichaAdesao;
import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.StatusFicha;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.FichaAdesaoRepository;
import br.com.emprestimosmotoristas.repository.MotoristaRepository;
import br.com.emprestimosmotoristas.util.Extenso;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ficha de Cadastro e Termo de Adesão.
 *
 * Aceite eletrônico (assinatura simples): o motorista confirma com a própria senha e o
 * sistema guarda data/hora, IP, navegador e o SHA-256 do texto exato que foi aceito.
 * Depois do aceite a ficha fica travada; qualquer alteração exige novo aceite.
 */
@Service
@RequiredArgsConstructor
public class FichaService {

    private static final List<StatusFicha> EM_ANDAMENTO = List.of(StatusFicha.RASCUNHO, StatusFicha.EM_ANALISE);
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final DateTimeFormatter DATA_EXTENSO =
            DateTimeFormatter.ofPattern("dd 'de' MMMM 'de' yyyy", new Locale("pt", "BR"));

    public static final String DECLARACAO =
            "Declaro que li, compreendi e concordo com todos os termos, prazos e penalidades por atraso contidos neste documento.";

    private final FichaAdesaoRepository fichaRepository;
    private final MotoristaRepository motoristaRepository;
    private final EmprestimoRepository emprestimoRepository;
    private final EmprestimoService emprestimoService;
    private final CobrancaService cobrancaService;
    private final CobrancaProperties props;
    private final ConfiguracaoService configuracaoService;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;

    // ═════════════════════════════════════════════════════════════════════
    //  CONSULTAS
    // ═════════════════════════════════════════════════════════════════════
    public FichaAdesao buscar(Long id) {
        return fichaRepository.findById(id)
                              .orElseThrow(() -> new RuntimeException("Ficha não encontrada: " + id));
    }

    /** Busca garantindo que a ficha é do motorista (segurança). */
    public FichaAdesao buscarDoMotorista(Long id, Long motoristaId) {
        FichaAdesao f = buscar(id);
        if (!f.getMotorista().getId().equals(motoristaId)) {
            throw new SecurityException("Esta ficha não pertence a você.");
        }
        return f;
    }

    public List<FichaAdesao> listarDoMotorista(Long motoristaId) {
        return fichaRepository.findAllByMotoristaIdOrderByIdDesc(motoristaId);
    }

    public List<FichaAdesao> listar(StatusFicha status) {
        return status == null ? fichaRepository.findAllByOrderByIdDesc()
                              : fichaRepository.findAllByStatusOrderByIdDesc(status);
    }

    public boolean podeSolicitar(Long motoristaId) {
        return !temEmprestimoEmAberto(motoristaId)
               && !fichaRepository.existsByMotoristaIdAndStatusIn(motoristaId, EM_ANDAMENTO);
    }

    private boolean temEmprestimoEmAberto(Long motoristaId) {
        return !emprestimoRepository.findAllByMotoristaIdAndStatusIn(motoristaId, CobrancaService.EM_ABERTO).isEmpty();
    }

    // ═════════════════════════════════════════════════════════════════════
    //  CRIAÇÃO (preenchimento automático)
    // ═════════════════════════════════════════════════════════════════════

    /** Cria uma ficha em rascunho já preenchida com o cadastro do motorista e os valores padrão. */
    @Transactional
    public FichaAdesao criar(Long motoristaId) {
        Motorista m = motoristaRepository.findById(motoristaId)
                                         .orElseThrow(() -> new RuntimeException("Motorista não encontrado."));
        if (!m.isAtivo()) {
            throw new RuntimeException("Motorista inativo não pode solicitar empréstimo.");
        }
        if (temEmprestimoEmAberto(motoristaId)) {
            throw new RuntimeException("Já existe um empréstimo em aberto para este motorista.");
        }
        if (fichaRepository.existsByMotoristaIdAndStatusIn(motoristaId, EM_ANDAMENTO)) {
            throw new RuntimeException("Já existe uma ficha em andamento (rascunho ou em análise) para este motorista.");
        }

        FichaAdesao f = FichaAdesao.builder()
                                   .motorista(m)
                                   .status(StatusFicha.RASCUNHO)
                                   // 1. Dados do emitente — vêm do cadastro
                                   .nomeCompleto(m.getNome())
                                   .cpf(m.getCpf())
                                   .rgCnh(m.getRgCnh())
                                   .celular(m.getTelefone())
                                   .chavePixRecebimento(m.getChavePix())
                                   .modeloAnoVeiculo(m.getModeloAnoVeiculo())
                                   .placa(m.getPlacaVeiculo())
                                   // 2 e 3. Condições — valores padrão (editáveis pelo admin)
                                   .valorEmprestimo(props.getValorEmprestimo())
                                   .quantidadeParcelas(props.getQuantidadeParcelas())
                                   .valorParcela(props.getValorParcela())
                                   .horarioLimite(props.getHorarioLimite())
                                   .chavePixPagamento(configuracaoService.getChavePixPagamento())
                                   .multaDiaria(props.getMultaDiaria())
                                   .diasVencimentoAntecipado(props.getDiasVencimentoAntecipado())
                                   // 5. Local
                                   .localAssinatura(m.getEndereco() != null && m.getEndereco().getCidade() != null
                                                    && !m.getEndereco().getCidade().isBlank()
                                                    ? m.getEndereco().getCidade() : props.getCidadePadrao())
                                   .build();
        return fichaRepository.save(f);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  EDIÇÃO
    // ═════════════════════════════════════════════════════════════════════

    /** Motorista corrige os próprios dados (bloco 1) e o local. Só em rascunho. */
    @Transactional
    public FichaAdesao salvarDadosMotorista(Long fichaId, Long motoristaId, FichaAdesao dados) {
        FichaAdesao f = buscarDoMotorista(fichaId, motoristaId);
        exigirStatus(f, StatusFicha.RASCUNHO, "Só é possível editar a ficha enquanto ela está em rascunho.");

        f.setNomeCompleto(limpar(dados.getNomeCompleto()));
        f.setRgCnh(limpar(dados.getRgCnh()));
        f.setCelular(limpar(dados.getCelular()));
        f.setChavePixRecebimento(limpar(dados.getChavePixRecebimento()));
        f.setModeloAnoVeiculo(limpar(dados.getModeloAnoVeiculo()));
        f.setPlaca(limpar(dados.getPlaca()));
        f.setLocalAssinatura(limpar(dados.getLocalAssinatura()));
        // CPF não é editável pelo motorista (é o login dele)

        // Completa o cadastro do motorista com o que estava faltando (não sobrescreve o que já existe)
        Motorista m = f.getMotorista();
        boolean alterou = false;
        if (vazio(m.getRgCnh()) && !vazio(f.getRgCnh())) { m.setRgCnh(f.getRgCnh()); alterou = true; }
        if (vazio(m.getModeloAnoVeiculo()) && !vazio(f.getModeloAnoVeiculo())) { m.setModeloAnoVeiculo(f.getModeloAnoVeiculo()); alterou = true; }
        if (alterou) motoristaRepository.save(m);

        return fichaRepository.save(f);
    }

    /**
     * Admin ajusta as condições (valor, parcelas, multa...).
     * Se a ficha já estava assinada, a assinatura é anulada e ela volta para rascunho.
     * @return true se a assinatura foi anulada
     */
    @Transactional
    public boolean salvarCondicoes(Long fichaId, FichaAdesao dados) {
        FichaAdesao f = buscar(fichaId);
        if (f.getStatus() != StatusFicha.RASCUNHO && f.getStatus() != StatusFicha.EM_ANALISE) {
            throw new RuntimeException("As condições só podem ser alteradas em fichas em rascunho ou em análise.");
        }
        if (dados.getValorEmprestimo() == null || dados.getValorEmprestimo().signum() <= 0
            || dados.getValorParcela() == null || dados.getValorParcela().signum() <= 0
            || dados.getQuantidadeParcelas() == null || dados.getQuantidadeParcelas() < 1
            || dados.getMultaDiaria() == null || dados.getMultaDiaria().signum() < 0
            || dados.getDiasVencimentoAntecipado() == null || dados.getDiasVencimentoAntecipado() < 1
            || dados.getHorarioLimite() == null) {
            throw new RuntimeException("Preencha todas as condições com valores válidos.");
        }

        boolean mudou = !igual(f.getValorEmprestimo(), dados.getValorEmprestimo())
                        || !f.getQuantidadeParcelas().equals(dados.getQuantidadeParcelas())
                        || !igual(f.getValorParcela(), dados.getValorParcela())
                        || !f.getHorarioLimite().equals(dados.getHorarioLimite())
                        || !igual(f.getMultaDiaria(), dados.getMultaDiaria())
                        || !f.getDiasVencimentoAntecipado().equals(dados.getDiasVencimentoAntecipado())
                        || !textoIgual(f.getChavePixPagamento(), dados.getChavePixPagamento());

        f.setValorEmprestimo(dados.getValorEmprestimo().setScale(2, RoundingMode.HALF_UP));
        f.setQuantidadeParcelas(dados.getQuantidadeParcelas());
        f.setValorParcela(dados.getValorParcela().setScale(2, RoundingMode.HALF_UP));
        f.setHorarioLimite(dados.getHorarioLimite());
        f.setMultaDiaria(dados.getMultaDiaria().setScale(2, RoundingMode.HALF_UP));
        f.setDiasVencimentoAntecipado(dados.getDiasVencimentoAntecipado());
        f.setChavePixPagamento(limpar(dados.getChavePixPagamento()));

        boolean anulou = false;
        if (mudou && f.isAssinada()) {
            limparAceite(f);
            f.setStatus(StatusFicha.RASCUNHO);
            f.setMotivoReprovacao("Condições alteradas pelo administrador — é necessário um novo aceite.");
            anulou = true;
        }
        fichaRepository.save(f);
        return anulou;
    }

    @Transactional
    public void cancelarPeloMotorista(Long fichaId, Long motoristaId) {
        FichaAdesao f = buscarDoMotorista(fichaId, motoristaId);
        exigirStatus(f, StatusFicha.RASCUNHO, "Só é possível cancelar fichas em rascunho.");
        f.setStatus(StatusFicha.CANCELADA);
        fichaRepository.save(f);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  ACEITE (assinatura eletrônica do motorista)
    // ═════════════════════════════════════════════════════════════════════

    /** Campos obrigatórios que ainda faltam (para mostrar antes do aceite). */
    public List<String> pendencias(FichaAdesao f) {
        Set<ConstraintViolation<FichaAdesao>> v = validator.validate(f);
        List<String> lista = v.stream().map(ConstraintViolation::getMessage).sorted().collect(Collectors.toList());
        if (vazio(f.getLocalAssinatura())) lista.add("Local da assinatura obrigatório");
        return lista;
    }

    @Transactional
    public FichaAdesao aceitar(Long fichaId, Usuario usuario, Long motoristaId, boolean concordo,
                               String senha, String ip, String userAgent) {
        FichaAdesao f = buscarDoMotorista(fichaId, motoristaId);
        exigirStatus(f, StatusFicha.RASCUNHO, "Esta ficha não está aguardando assinatura.");

        if (f.getMotorista().getUsuario() == null || !f.getMotorista().getUsuario().getId().equals(usuario.getId())) {
            throw new SecurityException("Somente o próprio motorista pode assinar a ficha.");
        }
        if (!concordo) {
            throw new RuntimeException("Marque a declaração \"Li, compreendi e concordo\" para assinar.");
        }
        if (senha == null || senha.isBlank() || !passwordEncoder.matches(senha, usuario.getSenha())) {
            throw new RuntimeException("Senha incorreta. A assinatura não foi registrada.");
        }
        List<String> faltando = pendencias(f);
        if (!faltando.isEmpty()) {
            throw new RuntimeException("Complete a ficha antes de assinar: " + String.join("; ", faltando) + ".");
        }
        if (temEmprestimoEmAberto(motoristaId)) {
            throw new RuntimeException("Você já possui um empréstimo em aberto.");
        }

        f.setAceiteEm(cobrancaService.agora().withNano(0));
        f.setAceiteUsuario(usuario);
        f.setAceiteIp(cortar(ip, 64));
        f.setAceiteUserAgent(cortar(userAgent, 400));
        f.setTextoAceito(montarTexto(f));
        f.setAceiteHash(sha256(f.getTextoAceito()));
        f.setMotivoReprovacao(null);
        f.setStatus(StatusFicha.EM_ANALISE);
        return fichaRepository.save(f);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  ANÁLISE (admin)
    // ═════════════════════════════════════════════════════════════════════

    @Transactional
    public Emprestimo aprovar(Long fichaId, LocalDate dataLiberacao, LocalDate dataPrimeiraParcela, Usuario admin) {
        FichaAdesao f = buscar(fichaId);
        exigirStatus(f, StatusFicha.EM_ANALISE, "Só é possível aprovar fichas em análise.");
        if (!integridadeOk(f)) {
            throw new RuntimeException("A ficha foi alterada depois da assinatura (integridade inválida). Devolva para novo aceite.");
        }
        if (dataLiberacao == null || dataPrimeiraParcela == null) {
            throw new RuntimeException("Informe a data de liberação e a data da 1ª parcela.");
        }
        if (dataPrimeiraParcela.isBefore(dataLiberacao)) {
            throw new RuntimeException("A 1ª parcela não pode ser antes da data de liberação.");
        }

        Emprestimo e = new Emprestimo();
        e.setValorEmprestado(f.getValorEmprestimo());
        e.setValorDiaria(f.getValorParcela());
        e.setQuantidadeParcelas(f.getQuantidadeParcelas());
        e.setAcrescimoPorAtraso(f.getMultaDiaria());
        e.setHorarioLimitePagamento(f.getHorarioLimite());
        e.setDiasVencimentoAntecipado(f.getDiasVencimentoAntecipado());
        e.setChavePixPagamento(f.getChavePixPagamento());
        e.setDataInicio(dataLiberacao);
        e.setDataPrimeiraParcela(dataPrimeiraParcela);
        e.setObservacoes("Gerado a partir da Ficha de Adesão nº " + f.getId() + ".");

        Emprestimo criado = emprestimoService.criar(e, f.getMotorista().getId());

        f.setDataLiberacao(dataLiberacao);
        f.setDataPrimeiraParcela(dataPrimeiraParcela);
        f.setEmprestimo(criado);
        f.setStatus(StatusFicha.APROVADA);
        f.setAnalisadoPor(admin);
        f.setAnalisadoEm(cobrancaService.agora());
        fichaRepository.save(f);
        return criado;
    }

    @Transactional
    public void reprovar(Long fichaId, String motivo, Usuario admin) {
        FichaAdesao f = buscar(fichaId);
        exigirStatus(f, StatusFicha.EM_ANALISE, "Só é possível reprovar fichas em análise.");
        if (vazio(motivo)) {
            throw new RuntimeException("Informe o motivo da reprovação.");
        }
        f.setStatus(StatusFicha.REPROVADA);
        f.setMotivoReprovacao(motivo.trim());
        f.setAnalisadoPor(admin);
        f.setAnalisadoEm(cobrancaService.agora());
        fichaRepository.save(f);
    }

    /** Devolve para o motorista corrigir: anula a assinatura e volta para rascunho. */
    @Transactional
    public void devolver(Long fichaId, String motivo, Usuario admin) {
        FichaAdesao f = buscar(fichaId);
        exigirStatus(f, StatusFicha.EM_ANALISE, "Só é possível devolver fichas em análise.");
        if (vazio(motivo)) {
            throw new RuntimeException("Informe o que precisa ser corrigido.");
        }
        limparAceite(f);
        f.setStatus(StatusFicha.RASCUNHO);
        f.setMotivoReprovacao("Devolvida para correção: " + motivo.trim());
        f.setAnalisadoPor(admin);
        f.setAnalisadoEm(cobrancaService.agora());
        fichaRepository.save(f);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  TEXTO / HASH / INTEGRIDADE
    // ═════════════════════════════════════════════════════════════════════

    /**
     * Texto canônico da ficha (seções 1, 2, 3 e 5). É exatamente este texto que o
     * motorista aceita e que gera o hash. O cronograma (seção 4) é definido pelo admin
     * na aprovação, por isso não entra no texto assinado.
     */
    public String montarTexto(FichaAdesao f) {
        String limite = f.getHorarioLimite().format(DateTimeFormatter.ofPattern("HH:mm")) + "h";
        String n = "\n";
        StringBuilder sb = new StringBuilder();
        sb.append("FICHA DE CADASTRO E TERMO DE ADESÃO – EMPRÉSTIMO").append(n);
        sb.append("Ficha nº ").append(f.getId()).append(n).append(n);

        sb.append("1. DADOS DO EMITENTE (MOTORISTA)").append(n);
        sb.append("Nome Completo: ").append(nz(f.getNomeCompleto())).append(n);
        sb.append("CPF: ").append(nz(f.getCpf())).append(n);
        sb.append("RG/CNH: ").append(nz(f.getRgCnh())).append(n);
        sb.append("Celular/WhatsApp: ").append(nz(f.getCelular())).append(n);
        sb.append("Chave PIX Recebimento: ").append(nz(f.getChavePixRecebimento())).append(n);
        sb.append("Modelo/Ano do Carro: ").append(nz(f.getModeloAnoVeiculo())).append(n);
        sb.append("Placa: ").append(nz(f.getPlaca())).append(n).append(n);

        sb.append("2. CONDIÇÕES DO CRÉDITO E REGRAS DE PAGAMENTO").append(n);
        sb.append("Valor do Empréstimo: ").append(Extenso.moeda(f.getValorEmprestimo()))
          .append(" (").append(capitalizar(Extenso.reais(f.getValorEmprestimo()))).append(")").append(n);
        sb.append("Forma de Pagamento: ").append(f.getQuantidadeParcelas())
          .append(f.getQuantidadeParcelas() == 1 ? " parcela diária" : " parcelas diárias e consecutivas").append(n);
        sb.append("Regime de Dias: Dias Corridos (incluindo sábados, domingos e feriados)").append(n);
        sb.append("Valor da Parcela Diária: ").append(Extenso.moeda(f.getValorParcela())).append(n);
        sb.append("Total a Pagar: ").append(Extenso.moeda(f.getTotalAPagar())).append(n);
        sb.append("Horário Limite de Pagamento: Até as ").append(limite).append(" de cada dia.").append(n);
        sb.append("Chave PIX para Pagamento das Parcelas: ").append(nz(f.getChavePixPagamento())).append(n).append(n);

        sb.append("3. CLÁUSULA DE ATRASO E PENALIDADE").append(n);
        sb.append("O não pagamento da parcela diária até o horário limite estabelecido (").append(limite)
          .append(") configurará quebra de prazo imediata.").append(n);
        sb.append("Será aplicada uma multa fixa de ").append(Extenso.moeda(f.getMultaDiaria()))
          .append(" (").append(Extenso.reais(f.getMultaDiaria())).append(")")
          .append(" por cada dia de atraso, somada ao valor da parcela vencida.").append(n);
        sb.append("O atraso superior a ").append(f.getDiasVencimentoAntecipado())
          .append(f.getDiasVencimentoAntecipado() == 1 ? " dia" : " dias")
          .append(" consecutivos autoriza a cobrança imediata de todo o saldo devedor restante em sua totalidade.")
          .append(n).append(n);

        sb.append("4. CRONOGRAMA GERAL").append(n);
        sb.append("Data de liberação e datas das parcelas definidas pelo credor na aprovação desta ficha.").append(n).append(n);

        sb.append("5. DECLARAÇÃO E ACEITE").append(n);
        sb.append(DECLARACAO).append(n);
        LocalDateTime quando = f.getAceiteEm();
        sb.append("Local e Data: ").append(nz(f.getLocalAssinatura())).append(", ")
          .append(quando != null ? quando.toLocalDate().format(DATA_EXTENSO) : "").append(".").append(n);
        sb.append("Aceite eletrônico do emitente: ")
          .append(f.getAceiteUsuario() != null ? f.getAceiteUsuario().getUsername() : "")
          .append(" em ").append(quando != null ? quando.format(DATA_HORA) : "").append(n);
        return sb.toString();
    }

    /**
     * A ficha está íntegra se:
     *  1) o hash guardado confere com o texto guardado; e
     *  2) o texto remontado a partir dos dados atuais é igual ao texto aceito.
     */
    public boolean integridadeOk(FichaAdesao f) {
        if (!f.isAssinada() || f.getTextoAceito() == null) return false;
        return sha256(f.getTextoAceito()).equals(f.getAceiteHash())
               && montarTexto(f).equals(f.getTextoAceito());
    }

    public static String sha256(String texto) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ═════════════════════════════════════════════════════════════════════
    //  AJUDANTES
    // ═════════════════════════════════════════════════════════════════════
    private void limparAceite(FichaAdesao f) {
        f.setAceiteEm(null);
        f.setAceiteHash(null);
        f.setAceiteIp(null);
        f.setAceiteUserAgent(null);
        f.setAceiteUsuario(null);
        f.setTextoAceito(null);
    }

    private static void exigirStatus(FichaAdesao f, StatusFicha esperado, String msg) {
        if (f.getStatus() != esperado) throw new RuntimeException(msg);
    }

    private static boolean igual(java.math.BigDecimal a, java.math.BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private static boolean textoIgual(String a, String b) {
        return nz(limpar(a)).equals(nz(limpar(b)));
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }

    private static String limpar(String s) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() ? null : s;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String cortar(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String capitalizar(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
