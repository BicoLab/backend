package br.com.bicoja.admin;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** The paging shared by the back office lists. */
final class AdminPages {

    private static final int MAX_PAGE_SIZE = 100;

    private AdminPages() {
    }

    /** Newest first, with out-of-range values brought back to the limits. */
    static Pageable newestFirst(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
