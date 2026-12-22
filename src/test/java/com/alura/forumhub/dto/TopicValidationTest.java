package com.alura.forumhub.dto;

import com.alura.forumhub.dto.topico.TopicoCreateRequest;
import com.alura.forumhub.dto.topico.TopicoUpdateRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TopicValidationTest {
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    @AfterAll
    static void closeFactory() {
        FACTORY.close();
    }

    @Test
    void acceptsExactColumnLimits() {
        var request = new TopicoCreateRequest("A".repeat(100), "B".repeat(500), "C".repeat(50));
        assertThat(VALIDATOR.validate(request)).isEmpty();
    }

    @Test
    void rejectsEveryOversizedFieldBeforePersistence() {
        var request = new TopicoCreateRequest("A".repeat(101), "B".repeat(501), "C".repeat(51));
        assertThat(VALIDATOR.validate(request)).extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("titulo", "mensagem", "nomeCurso");
    }

    @Test
    void partialUpdateRequiresAtLeastOneChangeAndNoBlanks() {
        assertThat(VALIDATOR.validate(new TopicoUpdateRequest(null, "new"))).isEmpty();
        assertThat(VALIDATOR.validate(new TopicoUpdateRequest("new", null))).isEmpty();
        assertThat(VALIDATOR.validate(new TopicoUpdateRequest(null, null))).isNotEmpty();
        assertThat(VALIDATOR.validate(new TopicoUpdateRequest(" ", "new"))).isNotEmpty();
        assertThat(VALIDATOR.validate(new TopicoUpdateRequest("new", "\t"))).isNotEmpty();
    }
}
