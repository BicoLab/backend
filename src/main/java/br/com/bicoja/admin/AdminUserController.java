package br.com.bicoja.admin;

import br.com.bicoja.admin.dto.AdminUserDetail;
import br.com.bicoja.admin.dto.AdminUserSummary;
import br.com.bicoja.admin.dto.RejectRequest;
import br.com.bicoja.shared.PageResponse;
import br.com.bicoja.users.UserService;
import br.com.bicoja.users.UserStatus;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminUserService adminUsers;
    private final UserService userService;

    public AdminUserController(AdminUserService adminUsers, UserService userService) {
        this.adminUsers = adminUsers;
        this.userService = userService;
    }

    @GetMapping
    public PageResponse<AdminUserSummary> list(@RequestParam(required = false) UserStatus status,
                                               @RequestParam(required = false) Boolean works,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt"));

        return adminUsers.list(status, works, pageable);
    }

    @GetMapping("/{id}")
    public AdminUserDetail detail(@PathVariable UUID id) {
        return adminUsers.detail(id);
    }

    @PostMapping("/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@PathVariable UUID id) {
        userService.approve(id);
    }

    @PostMapping("/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@PathVariable UUID id, @Valid @RequestBody RejectRequest request) {
        userService.reject(id, request.reason());
    }
}
