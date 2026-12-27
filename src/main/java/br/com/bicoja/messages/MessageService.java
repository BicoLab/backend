package br.com.bicoja.messages;

import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobRole;
import br.com.bicoja.jobs.JobService;
import br.com.bicoja.jobs.dto.PersonRef;
import br.com.bicoja.messages.dto.ConversationView;
import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.users.User;
import br.com.bicoja.users.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MessageService {

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final JobService jobService;
    private final UserService userService;
    private final Clock clock;

    public MessageService(ConversationRepository conversations, MessageRepository messages, JobService jobService,
                          UserService userService, Clock clock) {
        this.conversations = conversations;
        this.messages = messages;
        this.jobService = jobService;
        this.userService = userService;
        this.clock = clock;
    }

    /** Opens the conversation of an application; the first message is optional. */
    @Transactional
    public Conversation open(Job job, UUID professionalId, String firstMessage) {
        Conversation conversation = conversations.save(new Conversation(job, professionalId, Instant.now(clock)));
        if (firstMessage != null && !firstMessage.isBlank()) {
            send(professionalId, conversation.getId(), firstMessage);
        }

        return conversation;
    }

    /**
     * Before the payment, contacts are refused and the account must be active.
     * After it the conversation is free, so a hired job can go on even if an account is sent back.
     */
    @Transactional
    public Message send(UUID senderId, UUID conversationId, String text) {
        Conversation conversation = requireMember(senderId, conversationId);
        if (!jobService.get(conversation.getJobId()).contactUnlockedFor(conversation.getProfessionalId())) {
            userService.requireActive(senderId);
            if (ContactFilter.containsContact(text)) {
                throw ApiException.unprocessable("Telefone e redes sociais só aparecem depois do pagamento");
            }
        }

        return messages.save(new Message(conversationId, senderId, text.trim(), Instant.now(clock)));
    }

    /** The person's conversations, most recent first; a null role means both sides. */
    @Transactional(readOnly = true)
    public List<ConversationView> list(UUID userId, JobRole role) {
        List<Conversation> found = conversations.findByClientIdOrProfessionalId(userId, userId).stream()
                .filter(conversation -> role == null || conversation.roleOf(userId) == role)
                .toList();
        List<UUID> ids = found.stream().map(Conversation::getId).toList();
        Map<UUID, Job> jobs = byId(jobService.listByIds(found.stream().map(Conversation::getJobId).toList()),
                Job::getId);
        Map<UUID, User> others = byId(
                userService.listByIds(found.stream().map(conversation -> conversation.otherSide(userId)).toList()),
                User::getId);
        Map<UUID, Message> lastMessages = byId(messages.findLast(ids), Message::getConversationId);
        Map<UUID, Long> unread = messages.countUnread(userId, ids).stream()
                .collect(Collectors.toMap(UnreadCount::conversationId, UnreadCount::total));

        return found.stream()
                .sorted(Comparator.comparing(
                        (Conversation conversation) -> lastActivity(conversation, lastMessages.get(conversation.getId())))
                        .reversed())
                .map(conversation -> view(conversation, userId, jobs.get(conversation.getJobId()),
                        others.get(conversation.otherSide(userId)), lastMessages.get(conversation.getId()),
                        unread.getOrDefault(conversation.getId(), 0L)))
                .toList();
    }

    /** The messages in the order they were sent, optionally only the newer ones; marks them as read. */
    @Transactional
    public List<Message> messages(UUID userId, UUID conversationId, Instant after) {
        requireMember(userId, conversationId);
        List<Message> found = after == null
                ? messages.findByConversationIdOrderByCreatedAt(conversationId)
                : messages.findByConversationIdAndCreatedAtAfterOrderByCreatedAt(conversationId, after);
        Instant now = Instant.now(clock);
        found.forEach(message -> message.readBy(userId, now));

        return found;
    }

    /** What each professional wrote first, by conversation; those who wrote nothing are left out. */
    @Transactional(readOnly = true)
    public Map<UUID, String> firstMessages(Collection<UUID> conversationIds) {
        return messages.findFirstFromProfessional(conversationIds).stream()
                .collect(Collectors.toMap(Message::getConversationId, Message::getText));
    }

    private Conversation requireMember(UUID userId, UUID conversationId) {
        Conversation conversation = conversations.findById(conversationId)
                .orElseThrow(() -> ApiException.notFound("Conversa não encontrada"));
        if (conversation.roleOf(userId) == JobRole.VIEWER) {
            throw ApiException.forbidden("Você não participa desta conversa");
        }

        return conversation;
    }

    private static ConversationView view(Conversation conversation, UUID userId, Job job, User other,
                                         Message lastMessage, long unread) {
        boolean unlocked = job.contactUnlockedFor(conversation.getProfessionalId());

        return new ConversationView(conversation.getId(), conversation.roleOf(userId),
                ConversationView.JobRef.from(job), PersonRef.from(other),
                lastMessage == null ? null : ConversationView.LastMessage.from(lastMessage, userId),
                unread, unlocked, unlocked ? other.getPhone() : null);
    }

    private static Instant lastActivity(Conversation conversation, Message lastMessage) {
        return lastMessage == null ? conversation.getCreatedAt() : lastMessage.getCreatedAt();
    }

    private static <T> Map<UUID, T> byId(List<T> items, Function<T, UUID> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity()));
    }
}
