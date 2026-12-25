package br.com.bicoja.admin;

import br.com.bicoja.admin.dto.AdminDocument;
import br.com.bicoja.admin.dto.AdminUserDetail;
import br.com.bicoja.admin.dto.AdminUserSummary;
import br.com.bicoja.shared.PageResponse;
import br.com.bicoja.users.DocumentService;
import br.com.bicoja.users.DocumentType;
import br.com.bicoja.users.ProfessionalProfile;
import br.com.bicoja.users.ProfessionalProfileService;
import br.com.bicoja.users.User;
import br.com.bicoja.users.UserDocument;
import br.com.bicoja.users.UserService;
import br.com.bicoja.users.UserStatus;
import br.com.bicoja.users.dto.AddressDto;
import br.com.bicoja.users.dto.RatingSummary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What the back office sees of the users: lists, details and the review decisions. */
@Service
public class AdminUserService {

    private final UserService userService;
    private final DocumentService documentService;
    private final ProfessionalProfileService profileService;
    private final Clock clock;

    public AdminUserService(UserService userService, DocumentService documentService,
                            ProfessionalProfileService profileService, Clock clock) {
        this.userService = userService;
        this.documentService = documentService;
        this.profileService = profileService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserSummary> list(UserStatus status, Boolean works, Pageable pageable) {
        Page<User> page = userService.search(status, works, pageable);
        List<UUID> userIds = page.map(User::getId).getContent();
        Map<UUID, List<UserDocument>> documents = documentService.listFor(userIds).stream()
                .collect(Collectors.groupingBy(UserDocument::getUserId));
        Map<UUID, ProfessionalProfile> profiles = profileService.listFor(userIds).stream()
                .collect(Collectors.toMap(ProfessionalProfile::getUserId, Function.identity()));

        return PageResponse.of(page, user -> summary(user, documents.getOrDefault(user.getId(), List.of()),
                Optional.ofNullable(profiles.get(user.getId()))));
    }

    @Transactional(readOnly = true)
    public AdminUserDetail detail(UUID userId) {
        User user = userService.get(userId);
        Optional<ProfessionalProfile> profile = profileService.find(userId);
        List<AdminDocument> documents = documentService.list(userId).stream()
                .map(d -> new AdminDocument(d.getType(), d.getFileKey(), d.getUploadedAt()))
                .toList();

        return new AdminUserDetail(user.getId(), user.getName(), user.getCpf(), user.getBirthDate(), age(user),
                user.getPhone(), user.getEmail(), AddressDto.from(user.getAddress()), user.getStatus(),
                user.getRejectionReason(), profile.isPresent(), skillNames(profile), user.getCreatedAt(), documents,
                RatingSummary.none(), RatingSummary.none(), null);
    }

    private AdminUserSummary summary(User user, List<UserDocument> documents,
                                     Optional<ProfessionalProfile> profile) {
        var documentsSentAt = documents.stream().map(UserDocument::getUploadedAt).max(Comparator.naturalOrder());
        var documentType = documents.stream().map(UserDocument::getType).filter(DocumentType::isIdentity).findFirst();

        return new AdminUserSummary(user.getId(), user.getName(), user.getCpf(), user.getStatus(), age(user),
                profile.isPresent(),
                user.getAddress().getNeighborhood(), user.getCreatedAt(), documentsSentAt.orElse(null),
                documentType.orElse(null), skillNames(profile), RatingSummary.none(), RatingSummary.none(), 0, false, null);
    }

    private static List<String> skillNames(Optional<ProfessionalProfile> profile) {
        return profile.map(ProfessionalProfile::skillNames).orElse(List.of());
    }

    private int age(User user) {
        return UserService.ageOn(user.getBirthDate(), LocalDate.now(clock));
    }
}
