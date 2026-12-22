package com.alura.forumhub.dto.topico;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

public record TopicoUpdateRequest(
        @Size(max = 100) String titulo,
        @Size(max = 500) String mensagem
) {
    @JsonIgnore
    @AssertTrue(message = "Supply at least one change and no blank text")
    public boolean isChangeValid() {
        return (titulo != null || mensagem != null)
                && (titulo == null || !titulo.isBlank())
                && (mensagem == null || !mensagem.isBlank());
    }
}
