package br.com.emprestimosmotoristas.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {
    
    @GetMapping("/login")
    public String login(Authentication authentication) {
        
        if (authentication != null
            && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken)) {
            
            return redirectByRole(authentication);
        }
        
        return "auth/login";
    }
    
    @GetMapping("/")
    public String root(Authentication authentication) {
        
        if (authentication != null
            && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken)) {
            
            return redirectByRole(authentication);
        }
        
        return "redirect:/login";
    }
    
    private String redirectByRole(Authentication authentication) {
        
        if (authentication.getAuthorities()
                          .contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
            
            return "redirect:/admin/dashboard";
        }
        
        return "redirect:/motorista/dashboard";
    }
}