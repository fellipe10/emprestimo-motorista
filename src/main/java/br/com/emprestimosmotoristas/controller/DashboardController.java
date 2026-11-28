package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.entity.Parcela;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.enums.StatusParcela;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final AdminDashboardService adminDashboardService;
    private final MotoristaDashboardService motoristaDashboardService;
    private final EmprestimoRepository emprestimoRepository;
    private final PagamentoService pagamentoService;
    private final EmprestimoService emprestimoService;
    private final CobrancaService cobrancaService;
    private final FichaService fichaService;
    private final UsuarioLogadoService usuarioLogado;
    private final ComprovanteStorageService comprovanteStorage;

    // ═════════════════════════ ADMIN ═════════════════════════
    @GetMapping("/admin/dashboard")
    public String adminDashboard(Model model) {
        model.addAttribute("resumo",               adminDashboardService.resumo());
        model.addAttribute("emprestimosRecentes",  emprestimoRepository.findTop10ByOrderByDataInicioDesc());
        model.addAttribute("emprestimosAtrasados", emprestimoRepository.findAllByStatusIn(
                List.of(StatusEmprestimo.ATRASADO, StatusEmprestimo.VENCIDO)));
        model.addAttribute("pendentes",            pagamentoService.listarPendentes());
        model.addAttribute("pageTitle",            "Dashboard");
        model.addAttribute("paginaAtiva",          "dashboard");
        return "admin/dashboard";
    }

    // ═════════════════════════ MOTORISTA ═════════════════════════
    @GetMapping("/motorista/dashboard")
    public String motoristaDashboard(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        model.addAttribute("paginaAtiva", "dashboard");
        model.addAttribute("pageTitle", "Meu Painel");

        Optional<Motorista> motorista = usuarioLogado.motorista(userDetails);
        if (motorista.isEmpty()) {
            model.addAttribute("semCadastro", true);
            return "motorista/dashboard";
        }
        Motorista m = motorista.get();
        model.addAttribute("motorista", m);
        model.addAttribute("fichas", fichaService.listarDoMotorista(m.getId()));
        model.addAttribute("podeSolicitar", fichaService.podeSolicitar(m.getId()));

        motoristaDashboardService.emprestimoAtivo(m.getId()).ifPresent(e -> {
            adicionarDadosEmprestimo(model, e);
            model.addAttribute("historico", motoristaDashboardService.historicoPagamentos(e.getId()));
        });
        return "motorista/dashboard";
    }

    @GetMapping("/motorista/minha-divida")
    public String minhaDivida(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Optional<Motorista> motorista = usuarioLogado.motorista(userDetails);
        motorista.flatMap(m -> motoristaDashboardService.emprestimoAtivo(m.getId()))
                 .ifPresent(e -> adicionarDadosEmprestimo(model, e));
        motorista.ifPresent(m -> model.addAttribute("motorista", m));
        model.addAttribute("pageTitle", "Minha Dívida");
        model.addAttribute("paginaAtiva", "minha-divida");
        return "motorista/minha-divida";
    }

    @GetMapping("/motorista/pagamentos")
    public String meusPagamentos(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Optional<Motorista> motorista = usuarioLogado.motorista(userDetails);
        motorista.ifPresent(m -> {
            model.addAttribute("motorista", m);
            // Histórico de todos os empréstimos do motorista, não só do atual
            model.addAttribute("pagamentos", pagamentoService.listarPorMotorista(m.getId()));
            motoristaDashboardService.emprestimoAtivo(m.getId())
                                     .ifPresent(e -> model.addAttribute("emprestimo", e));
        });
        model.addAttribute("pageTitle", "Meus Pagamentos");
        model.addAttribute("paginaAtiva", "pagamentos");
        return "motorista/pagamentos";
    }

    @GetMapping("/motorista/informar-pagamento")
    public String informarPagamentoForm(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Optional<Motorista> motorista = usuarioLogado.motorista(userDetails);
        motorista.flatMap(m -> motoristaDashboardService.emprestimoAtivo(m.getId()))
                 .ifPresent(e -> {
                     adicionarDadosEmprestimo(model, e);
                     model.addAttribute("disponivel", pagamentoService.saldoDisponivelParaInformar(e));
                     model.addAttribute("pendente", cobrancaService.totalPendente(e.getId()));
                 });
        motorista.ifPresent(m -> model.addAttribute("motorista", m));
        model.addAttribute("pageTitle", "Informar Pagamento");
        model.addAttribute("paginaAtiva", "informar");
        return "motorista/informar-pagamento";
    }

    @PostMapping("/motorista/informar-pagamento")
    public String informarPagamento(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam Long emprestimoId,
            @RequestParam(required = false) BigDecimal valor,
            @RequestParam(required = false) String observacao,
            @RequestParam(required = false) MultipartFile comprovante,
            RedirectAttributes redirect
    ) {
        try {
            Motorista m = usuarioLogado.motoristaObrigatorio(userDetails);
            // Passa o id do motorista logado: o service recusa empréstimo de outra pessoa
            // e exige o comprovante
            pagamentoService.registrar(emprestimoId, valor, observacao, m.getId(), comprovante);
            redirect.addFlashAttribute("successMsg", "Pagamento informado! Aguardando confirmação do administrador.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/motorista/informar-pagamento";
    }

    /** Motorista vê/baixa o próprio comprovante (o service recusa comprovante de outra pessoa). */
    @GetMapping("/motorista/pagamentos/{id}/comprovante")
    public ResponseEntity<Resource> meuComprovante(@AuthenticationPrincipal UserDetails userDetails,
                                                   @PathVariable Long id,
                                                   @RequestParam(defaultValue = "false") boolean baixar) {
        Motorista m = usuarioLogado.motoristaObrigatorio(userDetails);
        return ComprovanteResposta.montar(pagamentoService.buscarComComprovante(id, m.getId()), comprovanteStorage, baixar);
    }
    
    /** Dados comuns do empréstimo para as telas do motorista. */
    private void adicionarDadosEmprestimo(Model model, Emprestimo e) {
        model.addAttribute("emprestimo", e);
        model.addAttribute("percentualPago", emprestimoService.percentualPago(e));
        model.addAttribute("totalMultas", cobrancaService.totalMultas(e.getId()));
        List<Parcela> parcelas = cobrancaService.listarParcelas(e.getId());
        model.addAttribute("parcelas", parcelas);
        model.addAttribute("parcelasPagas", parcelas.stream().filter(Parcela::isPaga).count());
        model.addAttribute("parcelasAtrasadas", parcelas.stream().filter(p -> p.getStatus() == StatusParcela.ATRASADA).count());
        parcelas.stream()
                .filter(p -> p.getStatus() == StatusParcela.ATRASADA || p.getStatus() == StatusParcela.ABERTA)
                .findFirst()
                .ifPresent(p -> model.addAttribute("proximaParcela", p));
    }
}
