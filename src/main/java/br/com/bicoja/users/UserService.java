package br.com.bicoja.users;

import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.shared.security.JwtService;
import br.com.bicoja.users.dto.RegisterRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.Locale;
import java.util.UUID;

@Service
public class UserService {

    static final int MINIMUM_AGE = 18;
    private static final String WRONG_LOGIN = "E-mail ou senha incorretos";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional
    public User register(RegisterRequest request) {
        if (!Cpf.isValid(request.cpf())) {
            throw ApiException.badRequest("CPF inválido");
        }
        if (ageOn(request.birthDate(), LocalDate.now(clock)) < MINIMUM_AGE) {
            throw ApiException.unprocessable("É preciso ter 18 anos ou mais para usar o app.");
        }
        String cpf = Cpf.normalize(request.cpf());
        String email = normalizeEmail(request.email());
        if (users.existsByCpf(cpf)) {
            throw ApiException.conflict("CPF já cadastrado");
        }
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("E-mail já cadastrado");
        }
        User user = new User(request.name().trim(), cpf, request.birthDate(), request.phone().trim(), email,
                passwordEncoder.encode(request.password()), request.address().toAddress(), Instant.now(clock));

        return users.save(user);
    }

    @Transactional(readOnly = true)
    public String login(String email, String password) {
        User user = users.findByEmail(normalizeEmail(email))
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, WRONG_LOGIN));

        return jwtService.issue(user);
    }

    @Transactional(readOnly = true)
    public User get(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("Usuário não encontrado"));
    }

    /** The user may act in the app (post, apply, be hired); otherwise 403 with the reason. */
    @Transactional(readOnly = true)
    public User requireActive(UUID id) {
        User user = get(id);
        switch (user.getStatus()) {
            case PENDING_DOCUMENTS -> throw ApiException.forbidden("Envie seu documento e sua selfie para usar o app");
            case REJECTED -> throw ApiException.forbidden(
                    "Seu cadastro foi devolvido. Veja o motivo e envie os documentos de novo");
            case PENDING_REVIEW, APPROVED -> {
            }
        }

        return user;
    }

    public boolean canUseApp(User user) {
        return user.getStatus() == UserStatus.PENDING_REVIEW || user.getStatus() == UserStatus.APPROVED;
    }

    static int ageOn(LocalDate birthDate, LocalDate today) {
        return Period.between(birthDate, today).getYears();
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
