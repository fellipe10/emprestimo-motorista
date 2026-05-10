package br.com.emprestimosmotoristas.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
    
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                                               // Recursos estáticos liberados
                                               .requestMatchers("/css/**", "/js/**", "/img/**").permitAll()
                                               // Login liberado
                                               .requestMatchers("/login", "/login?error", "/login?logout").permitAll()
                                               // Rotas do admin — apenas ADMIN
                                               .requestMatchers("/admin/**").hasRole("ADMIN")
                                               // Rotas do motorista — apenas MOTORISTA
                                               .requestMatchers("/motorista/**").hasRole("MOTORISTA")
                                               // Qualquer outra rota precisa estar autenticado
                                               .anyRequest().authenticated()
                                      )
                .formLogin(form -> form
                                   .loginPage("/login")
                                   .loginProcessingUrl("/login")
                                   .successHandler((request, response, authentication) -> {
                                       // Redireciona conforme o perfil após login
                                       boolean isAdmin = authentication.getAuthorities().stream()
                                                                       .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
                                       if (isAdmin) {
                                           response.sendRedirect("/admin/dashboard");
                                       } else {
                                           response.sendRedirect("/motorista/dashboard");
                                       }
                                   })
                                   .failureUrl("/login?error=true")
                                   .permitAll()
                          )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout=true")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                       );
        
        return http.build();
    }
}