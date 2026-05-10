package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.PagamentoRepository;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import br.com.emprestimosmotoristas.service.AdminDashboardService;
import br.com.emprestimosmotoristas.service.MotoristaDashboardService;
import br.com.emprestimosmotoristas.service.PagamentoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
    private final PagamentoRepository pagamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PagamentoService pagamentoService;
    
    @GetMapping("/admin/dashboard")
    public String adminDashboard(Model model) {
        model.addAttribute("resumo",               adminDashboardService.resumo());
        model.addAttribute("emprestimosRecentes",  emprestimoRepository.findTop10ByOrderByDataInicioDesc());
        model.addAttribute("emprestimosAtrasados", emprestimoRepository.findAllByStatusIn(List.of(StatusEmprestimo.ATRASADO)));
        model.addAttribute("pendentes",            pagamentoService.listarPendentes());
        model.addAttribute("paginaAtiva",          "dashboard");
        return "admin/dashboard";
    }
    
    @GetMapping("/motorista/dashboard")
    public String motoristaDashboard(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Usuario usuario = usuarioRepository.findByUsername(userDetails.getUsername())
                                           .orElseThrow(() -> new IllegalStateException("Usuário não encontrado"));
        
        Optional<Motorista> motorista = motoristaDashboardService.buscarPorUsuarioId(usuario.getId());
        if (motorista.isEmpty()) {
            model.addAttribute("semCadastro", true);
            return "motorista/dashboard";
        }
        
        model.addAttribute("motorista", motorista.get());
        
        Optional<Emprestimo> emprestimoAtivo = motoristaDashboardService.emprestimoAtivo(motorista.get().getId());
        emprestimoAtivo.ifPresent(e -> {
            model.addAttribute("emprestimo", e);
            model.addAttribute("historico",
                               motoristaDashboardService.historicoPagamentos(e.getId()));
        });
        
        return "motorista/dashboard";
    }
    
    @GetMapping("/motorista/minha-divida")
    public String minhaDivida(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Usuario usuario = usuarioRepository.findByUsername(userDetails.getUsername())
                                           .orElseThrow();
        Optional<Motorista> motorista = motoristaDashboardService.buscarPorUsuarioId(usuario.getId());
        motorista.flatMap(m -> motoristaDashboardService.emprestimoAtivo(m.getId()))
                 .ifPresent(e -> model.addAttribute("emprestimo", e));
        motorista.ifPresent(m -> model.addAttribute("motorista", m));
        return "motorista/minha-divida";
    }
    
    @GetMapping("/motorista/pagamentos")
    public String meusPagamentos(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Usuario usuario = usuarioRepository.findByUsername(userDetails.getUsername())
                                           .orElseThrow();
        Optional<Motorista> motorista = motoristaDashboardService.buscarPorUsuarioId(usuario.getId());
        motorista.flatMap(m -> motoristaDashboardService.emprestimoAtivo(m.getId()))
                 .ifPresent(e -> {
                     model.addAttribute("emprestimo", e);
                     model.addAttribute("pagamentos",
                                        motoristaDashboardService.historicoPagamentos(e.getId()));
                 });
        motorista.ifPresent(m -> model.addAttribute("motorista", m));
        return "motorista/pagamentos";
    }
    
    @GetMapping("/motorista/informar-pagamento")
    public String informarPagamentoForm(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        Usuario usuario = usuarioRepository.findByUsername(userDetails.getUsername())
                                           .orElseThrow();
        Optional<Motorista> motorista = motoristaDashboardService.buscarPorUsuarioId(usuario.getId());
        motorista.flatMap(m -> motoristaDashboardService.emprestimoAtivo(m.getId()))
                 .ifPresent(e -> model.addAttribute("emprestimo", e));
        motorista.ifPresent(m -> model.addAttribute("motorista", m));
        return "motorista/informar-pagamento";
    }

    @PostMapping("/motorista/informar-pagamento")
    public String informarPagamento(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam Long emprestimoId,
            @RequestParam BigDecimal valor,
            @RequestParam(required = false) String observacao,
            RedirectAttributes redirect
    ) {
        try {
            pagamentoService.registrar(emprestimoId, valor, observacao);
            redirect.addFlashAttribute("successMsg", "Pagamento informado! Aguardando confirmação do administrador.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/motorista/informar-pagamento";
    }

}