package com.alura.forumhub.dto.topico;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TopicoCreateRequest(
        @NotBlank @Size(max = 100) String titulo,
        @NotBlank @Size(max = 500) String mensagem,
        @NotBlank @Size(max = 50) String nomeCurso
) {}
