package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.FichaAdesao;
import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.service.CobrancaService;
import br.com.emprestimosmotoristas.service.FichaService;
import br.com.emprestimosmotoristas.service.UsuarioLogadoService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Área do motorista: solicitar empréstimo preenchendo e assinando a ficha. */
@Controller
@RequestMapping("/motorista/fichas")
@RequiredArgsConstructor
public class FichaMotoristaController {
    
    private final FichaService fichaService;
    private final CobrancaService cobrancaService;
    private final UsuarioLogadoService usuarioLogado;
    
    @GetMapping
    public String listar(@AuthenticationPrincipal UserDetails ud, Model model) {
        Motorista m = usuarioLogado.motoristaObrigatorio(ud);
        model.addAttribute("fichas", fichaService.listarDoMotorista(m.getId()));
        model.addAttribute("podeSolicitar", fichaService.podeSolicitar(m.getId()));
        model.addAttribute("pageTitle", "Solicitar Empréstimo");
        model.addAttribute("paginaAtiva", "fichas");
        return "motorista/fichas/lista";
    }
    
    @PostMapping("/nova")
    public String nova(@AuthenticationPrincipal UserDetails ud, RedirectAttributes redirect) {
        try {
            Motorista m = usuarioLogado.motoristaObrigatorio(ud);
            FichaAdesao f = fichaService.criar(m.getId());
            redirect.addFlashAttribute("successMsg", "Ficha criada e preenchida com seus dados. Confira, complete e assine.");
            return "redirect:/motorista/fichas/" + f.getId();
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/motorista/fichas";
        }
    }
    
    @GetMapping("/{id}")
    public String detalhe(@PathVariable Long id, @AuthenticationPrincipal UserDetails ud, Model model) {
        Motorista m = usuarioLogado.motoristaObrigatorio(ud);
        FichaAdesao f = fichaService.buscarDoMotorista(id, m.getId());
        model.addAttribute("ficha", f);
        model.addAttribute("pendencias", f.isEditavel() ? fichaService.pendencias(f) : java.util.List.of());
        model.addAttribute("integridadeOk", f.isAssinada() && fichaService.integridadeOk(f));
        model.addAttribute("declaracao", FichaService.DECLARACAO);
        model.addAttribute("hoje", cobrancaService.hoje());
        model.addAttribute("pageTitle", "Ficha nº " + f.getId());
        model.addAttribute("paginaAtiva", "fichas");
        return "motorista/fichas/detalhe";
    }
    
    @PostMapping("/{id}/salvar")
    public String salvar(@PathVariable Long id, @AuthenticationPrincipal UserDetails ud,
                         @ModelAttribute("dados") FichaAdesao dados, RedirectAttributes redirect) {
        try {
            Motorista m = usuarioLogado.motoristaObrigatorio(ud);
            fichaService.salvarDadosMotorista(id, m.getId(), dados);
            redirect.addFlashAttribute("successMsg", "Dados salvos.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/motorista/fichas/" + id;
    }
    
    @PostMapping("/{id}/aceitar")
    public String aceitar(@PathVariable Long id, @AuthenticationPrincipal UserDetails ud,
                          @RequestParam(defaultValue = "false") boolean concordo,
                          @RequestParam(required = false) String senha,
                          HttpServletRequest request, RedirectAttributes redirect) {
        try {
            Usuario u = usuarioLogado.usuario(ud);
            Motorista m = usuarioLogado.motoristaObrigatorio(ud);
            fichaService.aceitar(id, u, m.getId(), concordo, senha,
                                 RequisicaoUtil.ipCliente(request), request.getHeader("User-Agent"));
            redirect.addFlashAttribute("successMsg", "Ficha assinada eletronicamente e enviada para análise!");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/motorista/fichas/" + id;
    }
    
    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, @AuthenticationPrincipal UserDetails ud, RedirectAttributes redirect) {
        try {
            Motorista m = usuarioLogado.motoristaObrigatorio(ud);
            fichaService.cancelarPeloMotorista(id, m.getId());
            redirect.addFlashAttribute("successMsg", "Ficha cancelada.");
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/motorista/fichas";
    }
    
    @GetMapping("/{id}/imprimir")
    public String imprimir(@PathVariable Long id, @AuthenticationPrincipal UserDetails ud, Model model) {
        Motorista m = usuarioLogado.motoristaObrigatorio(ud);
        FichaAdesao f = fichaService.buscarDoMotorista(id, m.getId());
        FichaAdminController.prepararImpressao(model, f, fichaService, cobrancaService, "/motorista/fichas/" + id, false);
        return "fichas/imprimir";
    }
}
