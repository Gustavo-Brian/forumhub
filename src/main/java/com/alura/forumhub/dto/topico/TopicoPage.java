package com.alura.forumhub.dto.topico;

import org.springframework.data.domain.Page;

import java.util.List;

/** Keep the public pagination contract independent of Spring Data's internal PageImpl. */
public record TopicoPage(List<TopicoResponse> content, int number, int size, long totalElements,
                         int totalPages, boolean first, boolean last) {
    public static TopicoPage from(Page<TopicoResponse> page) {
        return new TopicoPage(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages(), page.isFirst(), page.isLast());
    }
}
