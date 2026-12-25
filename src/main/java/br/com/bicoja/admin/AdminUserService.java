package br.com.bicoja.admin;

import br.com.bicoja.admin.dto.AdminDocument;
import br.com.bicoja.admin.dto.AdminUserDetail;
import br.com.bicoja.admin.dto.AdminUserSummary;
import br.com.bicoja.admin.dto.RatingSummary;
import br.com.bicoja.shared.PageResponse;
import br.com.bicoja.users.DocumentService;
import br.com.bicoja.users.DocumentType;
import br.com.bicoja.users.User;
import br.com.bicoja.users.UserDocument;
import br.com.bicoja.users.UserService;
import br.com.bicoja.users.UserStatus;
import br.com.bicoja.users.dto.AddressDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** What the back office sees of the users: lists, details and the review decisions. */
@Service
public class AdminUserService {

    private final UserService userService;
    private final DocumentService documentService;
    private final Clock clock;

    public AdminUserService(UserService userService, DocumentService documentService, Clock clock) {
        this.userService = userService;
        this.documentService = documentService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserSummary> list(UserStatus status, Boolean works, Pageable pageable) {
        Page<User> page = userService.search(status, works, pageable);
        Map<UUID, List<UserDocument>> documents = documentService.listFor(page.map(User::getId).getContent()).stream()
                .collect(Collectors.groupingBy(UserDocument::getUserId));

        return PageResponse.of(page, user -> summary(user, documents.getOrDefault(user.getId(), List.of())));
    }

    @Transactional(readOnly = true)
    public AdminUserDetail detail(UUID userId) {
        User user = userService.get(userId);
        List<AdminDocument> documents = documentService.list(userId).stream()
                .map(d -> new AdminDocument(d.getType(), d.getFileKey(), d.getUploadedAt()))
                .toList();

        return new AdminUserDetail(user.getId(), user.getName(), user.getCpf(), user.getBirthDate(), age(user),
                user.getPhone(), user.getEmail(), AddressDto.from(user.getAddress()), user.getStatus(),
                user.getRejectionReason(), false, List.of(), user.getCreatedAt(), documents,
                RatingSummary.none(), RatingSummary.none(), null);
    }

    private AdminUserSummary summary(User user, List<UserDocument> documents) {
        var documentsSentAt = documents.stream().map(UserDocument::getUploadedAt).max(Comparator.naturalOrder());
        var documentType = documents.stream().map(UserDocument::getType).filter(DocumentType::isIdentity).findFirst();

        return new AdminUserSummary(user.getId(), user.getName(), user.getCpf(), user.getStatus(), age(user), false,
                user.getAddress().getNeighborhood(), user.getCreatedAt(), documentsSentAt.orElse(null),
                documentType.orElse(null), List.of(), RatingSummary.none(), RatingSummary.none(), 0, false, null);
    }

    private int age(User user) {
        return UserService.ageOn(user.getBirthDate(), LocalDate.now(clock));
    }
}
