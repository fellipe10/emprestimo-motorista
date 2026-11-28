package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.FichaAdesao;
import br.com.emprestimosmotoristas.enums.StatusFicha;
import br.com.emprestimosmotoristas.service.CobrancaService;
import br.com.emprestimosmotoristas.service.FichaService;
import br.com.emprestimosmotoristas.service.MotoristaService;
import br.com.emprestimosmotoristas.service.UsuarioLogadoService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

/** Área do admin: análise das fichas (aprovar / reprovar / devolver) e ajuste das condições. */
@Controller
@RequestMapping("/admin/fichas")
@RequiredArgsConstructor
public class FichaAdminController {
    
    private final FichaService fichaService;
    private final CobrancaService cobrancaService;
    private final MotoristaService motoristaService;
    private final UsuarioLogadoService usuarioLogado;
    
    @GetMapping
    public String listar(@RequestParam(required = false) StatusFicha status, Model model) {
        model.addAttribute("fichas", fichaService.listar(status));
        model.addAttribute("statusList", StatusFicha.values());
        model.addAttribute("statusFiltro", status);
        model.addAttribute("motoristas", motoristaService.listarAtivos());
        model.addAttribute("pageTitle", "Fichas de Adesão");
        model.addAttribute("paginaAtiva", "fichas");
        return "admin/fichas/lista";
    }
    
    /** Admin também pode abrir a ficha para um motorista (ele assina depois, no acesso dele). */
    @PostMapping("/nova")
    public String nova(@RequestParam(required = false) Long motoristaId, RedirectAttributes redirect) {
        if (motoristaId == null) {
            redirect.addFlashAttribute("errorMsg", "Selecione o motorista.");
            return "redirect:/admin/fichas";
        }
        try {
            FichaAdesao f = fichaService.criar(motoristaId);
            redirect.addFlashAttribute("successMsg", "Ficha criada. O motorista precisa entrar no sistema para conferir e assinar.");
            return "redirect:/admin/fichas/" + f.getId();
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/admin/fichas";
        }
    }
    
    @GetMapping("/{id}")
    public String detalhe(@PathVariable Long id, Model model) {
        FichaAdesao f = fichaService.buscar(id);
        model.addAttribute("ficha", f);
        model.addAttribute("integridadeOk", f.isAssinada() && fichaService.integridadeOk(f));
        model.addAttribute("pendencias", f.getStatus() == StatusFicha.RASCUNHO ? fichaService.pendencias(f) : List.of());
        model.addAttribute("declaracao", FichaService.DECLARACAO);
        model.addAttribute("hoje", cobrancaService.hoje());
        model.addAttribute("amanha", cobrancaService.hoje().plusDays(1));
        if (f.getEmprestimo() != null) {
            model.addAttribute("parcelas", cobrancaService.listarParcelas(f.getEmprestimo().getId()));
        }
        model.addAttribute("pageTitle", "Ficha nº " + f.getId());
        model.addAttribute("paginaAtiva", "fichas");
        return "admin/fichas/detalhe";
    }
    
    @PostMapping("/{id}/condicoes")
    public String condicoes(@PathVariable Long id, @ModelAttribute("dados") FichaAdesao dados, RedirectAttributes redirect) {
        try {
            boolean anulou = fichaService.salvarCondicoes(id, dados);
            redirect.addFlashAttribute("successMsg", anulou
                    ? "Condições alteradas. A assinatura anterior foi anulada: o motorista precisa assinar de novo."
                    : "Condições salvas.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/fichas/" + id;
    }
    
    @PostMapping("/{id}/aprovar")
    public String aprovar(@PathVariable Long id,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataLiberacao,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataPrimeiraParcela,
                          @AuthenticationPrincipal UserDetails ud, RedirectAttributes redirect) {
        try {
            Emprestimo e = fichaService.aprovar(id, dataLiberacao, dataPrimeiraParcela, usuarioLogado.usuario(ud));
            redirect.addFlashAttribute("successMsg", "Ficha aprovada! Empréstimo #" + e.getId()
                                                     + " criado com " + e.getQuantidadeParcelas() + " parcelas.");
            return "redirect:/admin/emprestimos/" + e.getId();
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/admin/fichas/" + id;
        }
    }
    
    @PostMapping("/{id}/reprovar")
    public String reprovar(@PathVariable Long id, @RequestParam(required = false) String motivo,
                           @AuthenticationPrincipal UserDetails ud, RedirectAttributes redirect) {
        try {
            fichaService.reprovar(id, motivo, usuarioLogado.usuario(ud));
            redirect.addFlashAttribute("successMsg", "Ficha reprovada.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/fichas/" + id;
    }
    
    @PostMapping("/{id}/devolver")
    public String devolver(@PathVariable Long id, @RequestParam(required = false) String motivo,
                           @AuthenticationPrincipal UserDetails ud, RedirectAttributes redirect) {
        try {
            fichaService.devolver(id, motivo, usuarioLogado.usuario(ud));
            redirect.addFlashAttribute("successMsg", "Ficha devolvida ao motorista para correção.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/admin/fichas/" + id;
    }
    
    @GetMapping("/{id}/imprimir")
    public String imprimir(@PathVariable Long id, Model model) {
        FichaAdesao f = fichaService.buscar(id);
        prepararImpressao(model, f, fichaService, cobrancaService, "/admin/fichas/" + id, true);
        return "fichas/imprimir";
    }
    
    static void prepararImpressao(Model model, FichaAdesao f, FichaService fichaService,
                                  CobrancaService cobrancaService, String voltarUrl, boolean usoInterno) {
        model.addAttribute("ficha", f);
        model.addAttribute("integridadeOk", f.isAssinada() && fichaService.integridadeOk(f));
        model.addAttribute("declaracao", FichaService.DECLARACAO);
        model.addAttribute("voltarUrl", voltarUrl);
        // Cartão de Controle (uso interno) só aparece para o admin
        model.addAttribute("usoInterno", usoInterno);
        model.addAttribute("valorExtenso", br.com.emprestimosmotoristas.util.Extenso.reais(f.getValorEmprestimo()));
        model.addAttribute("multaExtenso", br.com.emprestimosmotoristas.util.Extenso.reais(f.getMultaDiaria()));
        if (usoInterno && f.getEmprestimo() != null) {
            model.addAttribute("parcelas", cobrancaService.listarParcelas(f.getEmprestimo().getId()));
        }
    }
}
