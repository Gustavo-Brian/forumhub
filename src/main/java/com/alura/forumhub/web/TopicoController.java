package com.alura.forumhub.web;

import com.alura.forumhub.dto.topico.TopicoCreateRequest;
import com.alura.forumhub.dto.topico.TopicoPage;
import com.alura.forumhub.dto.topico.TopicoResponse;
import com.alura.forumhub.dto.topico.TopicoUpdateRequest;
import com.alura.forumhub.service.TopicoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/topicos")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "400", description = "Invalid input",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class TopicoController {
    private final TopicoService service;

    public TopicoController(TopicoService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List newest topics first, optionally filtered by course")
    @ApiResponse(responseCode = "200", description = "Topic page", useReturnTypeSchema = true)
    public TopicoPage list(@RequestParam(required = false) String curso,
                                     @RequestParam(defaultValue = "0") @Min(0) int page,
                                     @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        var order = Sort.by("dataCriacao", "id").descending();
        return TopicoPage.from(service.list(curso, PageRequest.of(page, size, order)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Read a topic")
    @ApiResponse(responseCode = "200", description = "Topic", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Topic not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public TopicoResponse get(@PathVariable @Positive Long id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "Create a topic and reuse or create its course")
    @ApiResponse(responseCode = "201", description = "Topic created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "Concurrent data conflict",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<TopicoResponse> create(@RequestBody @Valid TopicoCreateRequest request,
                                                 Authentication auth) {
        var topic = service.create(request, auth);
        return ResponseEntity.created(URI.create("/topicos/" + topic.id())).body(topic);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change your topic", description = "Supply at least one nonblank field. Null keeps the current value.")
    @ApiResponse(responseCode = "200", description = "Updated topic", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Not the author",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Topic not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public TopicoResponse update(@PathVariable @Positive Long id, @RequestBody @Valid TopicoUpdateRequest request,
                                 Authentication auth) {
        return service.update(id, request, auth);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete your topic")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Not the author",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Topic not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public void delete(@PathVariable @Positive Long id, Authentication auth) {
        service.delete(id, auth);
    }
}
