package com.alura.forumhub.service;

import com.alura.forumhub.domain.curso.Curso;
import com.alura.forumhub.domain.topico.Topico;
import com.alura.forumhub.dto.topico.TopicoCreateRequest;
import com.alura.forumhub.dto.topico.TopicoResponse;
import com.alura.forumhub.dto.topico.TopicoUpdateRequest;
import com.alura.forumhub.exception.ForbiddenOperationException;
import com.alura.forumhub.repository.CursoRepository;
import com.alura.forumhub.repository.TopicoRepository;
import com.alura.forumhub.repository.UsuarioRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TopicoService {
    private final TopicoRepository topicos;
    private final CursoRepository cursos;
    private final UsuarioRepository usuarios;

    public TopicoService(TopicoRepository topicos, CursoRepository cursos, UsuarioRepository usuarios) {
        this.topicos = topicos;
        this.cursos = cursos;
        this.usuarios = usuarios;
    }

    public Page<TopicoResponse> list(String curso, Pageable pageable) {
        var page = curso == null || curso.isBlank()
                ? topicos.findAll(pageable)
                : topicos.findByCurso_NomeIgnoreCase(curso.strip(), pageable);
        return page.map(this::toResponse);
    }

    public TopicoResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public TopicoResponse create(TopicoCreateRequest request, Authentication auth) {
        var author = usuarios.findByEmail(auth.getName())
                .orElseThrow(() -> new EntityNotFoundException("Author not found"));
        String name = request.nomeCurso().strip();
        var course = cursos.findByNomeIgnoreCase(name)
                .orElseGet(() -> cursos.save(new Curso(null, name)));
        return toResponse(topicos.save(new Topico(null, request.titulo(), request.mensagem(),
                null, course, author)));
    }

    @Transactional
    public TopicoResponse update(Long id, TopicoUpdateRequest request, Authentication auth) {
        var topic = ownedTopic(id, auth);
        if (request.titulo() != null) {
            topic.setTitulo(request.titulo());
        }
        if (request.mensagem() != null) {
            topic.setMensagem(request.mensagem());
        }
        return toResponse(topic);
    }

    @Transactional
    public void delete(Long id, Authentication auth) {
        topicos.delete(ownedTopic(id, auth));
    }

    private Topico find(Long id) {
        return topicos.findById(id).orElseThrow(() -> new EntityNotFoundException("Topic not found"));
    }

    private Topico ownedTopic(Long id, Authentication auth) {
        var topic = find(id);
        if (!topic.getAutor().getEmail().equals(auth.getName())) {
            throw new ForbiddenOperationException("Only the author may change this topic");
        }
        return topic;
    }

    private TopicoResponse toResponse(Topico topic) {
        return new TopicoResponse(topic.getId(), topic.getTitulo(), topic.getMensagem(),
                topic.getDataCriacao(), topic.getCurso().getId(), topic.getCurso().getNome(),
                topic.getAutor().getId(), topic.getAutor().getNome());
    }
}
