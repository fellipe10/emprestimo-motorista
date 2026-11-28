package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.repository.MotoristaRepository;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** Resolve o usuário/motorista logado a partir do Spring Security. */
@Service
@RequiredArgsConstructor
public class UsuarioLogadoService {
    
    private final UsuarioRepository usuarioRepository;
    private final MotoristaRepository motoristaRepository;
    
    public Usuario usuario(UserDetails userDetails) {
        return usuarioRepository.findByUsername(userDetails.getUsername())
                                .orElseThrow(() -> new IllegalStateException("Usuário não encontrado"));
    }
    
    public Optional<Motorista> motorista(UserDetails userDetails) {
        return motoristaRepository.findByUsuarioId(usuario(userDetails).getId());
    }
    
    public Motorista motoristaObrigatorio(UserDetails userDetails) {
        return motorista(userDetails)
                .orElseThrow(() -> new SecurityException("Seu usuário não está vinculado a um cadastro de motorista."));
    }
}
