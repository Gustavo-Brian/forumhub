package com.alura.forumhub.service;

import com.alura.forumhub.domain.usuario.Usuario;
import com.alura.forumhub.dto.auth.LoginRequest;
import com.alura.forumhub.dto.auth.RegisterRequest;
import com.alura.forumhub.dto.auth.TokenResponse;
import com.alura.forumhub.repository.UsuarioRepository;
import com.alura.forumhub.security.JwtTokenProvider;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class AuthService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authentication;
    private final JwtTokenProvider jwt;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder encoder,
                       AuthenticationManager authentication, JwtTokenProvider jwt) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.authentication = authentication;
        this.jwt = jwt;
    }

    public void register(RegisterRequest request) {
        checkPasswordSize(request.senha());
        // The unique index is authoritative even when two requests race.
        usuarios.save(new Usuario(null, request.nome(), request.email(), encoder.encode(request.senha())));
    }

    public TokenResponse login(LoginRequest request) {
        checkPasswordSize(request.senha());
        var authenticated = authentication.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.senha()));
        return new TokenResponse(jwt.generateToken(authenticated.getName()));
    }

    private void checkPasswordSize(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password exceeds the BCrypt input limit");
        }
    }
}
