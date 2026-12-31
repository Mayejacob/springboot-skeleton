package com.mayeconcept.skeleton.common.response;

import java.util.List;
import org.springframework.data.domain.Page;

public record PageData<T>(
        List<T> items,
        int page,
        int perPage,
        long totalItems,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious) {
    public static <T> PageData<T> from(Page<T> p) {
        return new PageData<>(
                p.getContent(),
                p.getNumber(),
                p.getSize(),
                p.getTotalElements(),
                p.getTotalPages(),
                p.hasNext(),
                p.hasPrevious());
    }
}
