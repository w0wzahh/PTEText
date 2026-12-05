package com.ptetext.service;

import com.ptetext.entity.chat.ConversationEntity;
import com.ptetext.entity.chat.MessageEntity;
import com.ptetext.entity.chat.ParticipantEntity;
import com.ptetext.repository.chat.ConversationRepository;
import com.ptetext.repository.chat.MessageRepository;
import com.ptetext.repository.chat.ParticipantRepository;
import com.ptetext.repository.users.ContactRepository;
import com.ptetext.repository.users.UserRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ChatService extends AbstractChatService {

    private static final int DEFAULT_MESSAGE_LIMIT = 50;
    private static final int MAX_MESSAGE_LIMIT = 200;
    private static final int MAX_BODY_LENGTH = 4000;

    private final ConversationRepository conversations;
    private final ParticipantRepository participants;
    private final MessageRepository messages;
    private final UserRepository users;
    private final ContactRepository contacts;

    public record ConversationSummary(int conversationId, String label, boolean group,
                                      int unreadCount, LocalDateTime lastReadAt) {
    }

    public record ChatMessage(long messageId, String senderName, String body,
                              LocalDateTime sentAt, LocalDateTime editedAt, boolean read) {
    }

    public ChatService(ConversationRepository conversations, ParticipantRepository participants,
                       MessageRepository messages, UserRepository users, AuditLogger audit,
                       ContactRepository contacts) {
        super(audit);
        this.conversations = conversations;
        this.participants = participants;
        this.messages = messages;
        this.users = users;
        this.contacts = contacts;
    }

    @Transactional("chatTransactionManager")
    public int openOrCreateDirectChat(int me, int otherUserId) {
        if (me == otherUserId) {
            fail("You cannot start a direct chat with yourself.");
        }
        if (!users.existsById(otherUserId)) {
            fail("No user with id " + otherUserId);
        }
        List<Integer> existing = conversations.findDirectConversationIds(me, otherUserId);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        if (!contacts.existsByOwnerIdAndContactId(me, otherUserId)) {
            fail("That user is not in your contacts. Add them first, then start the chat.");
        }
        return createConversation(null, false, me, List.of(me, otherUserId));
    }

    @Transactional("chatTransactionManager")
    public int createGroup(String title, int creatorId, List<Integer> memberIds) {
        if (title == null || title.isBlank()) {
            fail("Group chat needs a title.");
        }
        LinkedHashSet<Integer> members = new LinkedHashSet<>();
        members.add(creatorId);
        if (memberIds != null) {
            for (Integer id : memberIds) {
                if (id != null) {
                    members.add(id);
                }
            }
        }
        if (members.size() < 2) {
            fail("Group needs at least one other member.");
        }
        for (int memberId : members) {
            if (!users.existsById(memberId)) {
                fail("Unknown member id: " + memberId);
            }
        }
        String trimmed = title.trim();
        if (trimmed.length() > 100) {
            fail("Group title must be at most 100 characters.");
        }
        int conversationId = createConversation(trimmed, true, creatorId, new ArrayList<>(members));
        logAudit(creatorId, "GROUP_CREATED",
                "Created group '" + trimmed + "' (conversation " + conversationId + ")");
        return conversationId;
    }

    @Transactional("chatTransactionManager")
    public long sendMessage(int conversationId, int senderId, String body) {
        String text = requireNonBlankBody(body);
        requireParticipant(conversationId, senderId);
        MessageEntity saved = messages.save(new MessageEntity(conversationId, senderId, text));
        markConversationRead(conversationId, senderId);
        logAudit(senderId, "MESSAGE_SENT",
                "Sent message to conversation " + conversationId);
        return saved.getMessageId();
    }

    @Transactional("chatTransactionManager")
    public void markConversationRead(int conversationId, int userId) {
        ParticipantEntity me = participants
                .findByConversationIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "You are not a member of this conversation."));
        LocalDateTime now = LocalDateTime.now();
        if (me.getLastReadAt() == null || me.getLastReadAt().isBefore(now)) {
            me.setLastReadAt(now);
            participants.save(me);
        }
    }

    @Transactional("chatTransactionManager")
    public MessageEntity rewriteMessage(int conversationId, long messageId, int userId, String body) {
        requireParticipant(conversationId, userId);
        String text = requireNonBlankBody(body);
        MessageEntity message = loadOwnedMessage(conversationId, messageId, userId);
        if (message.isDeleted()) {
            fail("That message was deleted.");
        }
        if (message.getBody() != null && message.getBody().startsWith("[attachment] ")) {
            fail("Attachment messages can't be edited - the file reference would break.");
        }
        message.replaceBody(text);
        MessageEntity saved = messages.save(message);
        logAudit(userId, "MESSAGE_EDITED",
                "Rewrote message " + messageId + " in conversation " + conversationId);
        return saved;
    }

    @Transactional("chatTransactionManager")
    public void hideMessage(int conversationId, long messageId, int userId) {
        requireParticipant(conversationId, userId);
        MessageEntity message = loadOwnedMessage(conversationId, messageId, userId);
        if (message.isDeleted()) {
            fail("That message was already deleted.");
        }
        if (message.getBody() != null && message.getBody().startsWith("[attachment] ")) {
            fail("Attachment messages can't be deleted here - delete the attachment itself so the file goes too.");
        }
        message.softDelete();
        messages.save(message);
        logAudit(userId, "MESSAGE_DELETED",
                "Hid message " + messageId + " in conversation " + conversationId);
    }

    @Transactional("chatTransactionManager")
    public long sendAttachment(int conversationId, int senderId, String fileName) {
        if (fileName == null || fileName.isBlank()) {
            fail("File name is required.");
        }
        if (fileName.trim().length() > 255) {
            fail("File name too long (max 255 characters).");
        }
        requireParticipant(conversationId, senderId);
        String body = "[attachment] " + fileName.trim();
        MessageEntity saved = messages.save(new MessageEntity(conversationId, senderId, body));
        logAudit(senderId, "MESSAGE_SENT",
                "Sent message to conversation " + conversationId);
        return saved.getMessageId();
    }

    @Transactional(value = "chatTransactionManager", readOnly = true)
    public List<ChatMessage> getMessages(int conversationId, int viewerId, int limit) {
        requireParticipant(conversationId, viewerId);
        int cap = limit < 1 ? DEFAULT_MESSAGE_LIMIT : Math.min(limit, MAX_MESSAGE_LIMIT);
        List<MessageEntity> rows = new ArrayList<>(
                messages.findByConversationIdAndDeletedFalseOrderBySentAtDesc(
                        conversationId, PageRequest.of(0, cap)));
        Collections.reverse(rows);

        List<Integer> senderIds = new ArrayList<>();
        for (MessageEntity row : rows) {
            if (!senderIds.contains(row.getSenderId())) {
                senderIds.add(row.getSenderId());
            }
        }
        Map<Integer, String> names = displayNamesFor(senderIds);

        List<ParticipantEntity> others = participants.findByConversationId(conversationId)
                .stream().filter(p -> p.getUserId() != viewerId).toList();

        List<ChatMessage> result = new ArrayList<>(rows.size());
        for (MessageEntity row : rows) {
            String name = names.getOrDefault(row.getSenderId(), "User #" + row.getSenderId());
            boolean read = !others.isEmpty() && others.stream().allMatch(
                    p -> p.getLastReadAt() != null && !p.getLastReadAt().isBefore(row.getSentAt()));
            result.add(new ChatMessage(row.getMessageId(), name, row.getBody(),
                    row.getSentAt(), row.getEditedAt(), read));
        }
        return result;
    }

    @Transactional(value = "chatTransactionManager", readOnly = true)
    public List<ConversationSummary> listConversations(int userId) {
        List<ParticipantEntity> mine = participants.findByUserId(userId);
        if (mine.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = mine.stream().map(ParticipantEntity::getConversationId).toList();
        List<ConversationEntity> convos = conversations.findByConversationIdIn(ids);

        List<Integer> otherIds = new ArrayList<>();
        Map<Integer, List<Integer>> membersByConv = new HashMap<>();
        for (ConversationEntity c : convos) {
            List<Integer> memberIds = participants.findByConversationId(c.getConversationId())
                    .stream().map(ParticipantEntity::getUserId).toList();
            membersByConv.put(c.getConversationId(), memberIds);
            if (!c.isGroup()) {
                for (int id : memberIds) {
                    if (id != userId && !otherIds.contains(id)) {
                        otherIds.add(id);
                    }
                }
            }
        }
        Map<Integer, String> names = displayNamesFor(otherIds);

        Map<Integer, LocalDateTime> myReadMarks = new HashMap<>();
        for (ParticipantEntity p : mine) {
            myReadMarks.put(p.getConversationId(), p.getLastReadAt());
        }

        List<ConversationSummary> summaries = new ArrayList<>();
        for (ConversationEntity c : convos) {
            String label;
            if (c.isGroup()) {
                label = (c.getTitle() == null || c.getTitle().isBlank()) ? "Group chat" : c.getTitle();
            } else {
                int otherId = userId;
                for (int id : membersByConv.getOrDefault(c.getConversationId(), List.of())) {
                    if (id != userId) {
                        otherId = id;
                        break;
                    }
                }
                label = names.getOrDefault(otherId, "User #" + otherId);
            }
            LocalDateTime myMark = myReadMarks.get(c.getConversationId());
            int unread = messages.countByConversationIdAndDeletedFalseAndSentAtAfter(
                    c.getConversationId(),
                    myMark == null ? LocalDateTime.of(1970, 1, 1, 0, 0) : myMark);
            summaries.add(new ConversationSummary(
                    c.getConversationId(), label, c.isGroup(), unread, myMark));
        }
        return summaries;
    }

    public void requireParticipant(int conversationId, int userId) {
        if (!conversations.existsById(conversationId)) {
            fail("No conversation with id " + conversationId);
        }
        if (!participants.existsByConversationIdAndUserId(conversationId, userId)) {
            fail("You are not a member of this conversation.");
        }
    }

    private String requireNonBlankBody(String body) {
        if (body == null || body.isBlank()) {
            fail("Message body is required.");
        }
        String text = body.trim();
        if (text.length() > MAX_BODY_LENGTH) {
            fail("Message too long (max " + MAX_BODY_LENGTH + " characters).");
        }
        return text;
    }

    private MessageEntity loadOwnedMessage(int conversationId, long messageId, int userId) {
        MessageEntity message = messages.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("No message with id " + messageId));
        if (message.getConversationId() != conversationId) {
            fail("Message " + messageId + " is not in conversation " + conversationId);
        }
        if (message.getSenderId() != userId) {
            fail("Only the sender can change this message.");
        }
        return message;
    }

    private int createConversation(String title, boolean group, int createdBy,
                                   List<Integer> memberIds) {
        ConversationEntity saved = conversations.save(new ConversationEntity(title, group, createdBy));
        int conversationId = saved.getConversationId();
        Set<Integer> unique = new LinkedHashSet<>(memberIds);
        unique.add(createdBy);
        for (int userId : unique) {
            String role = userId == createdBy ? "admin" : "member";
            participants.save(new ParticipantEntity(conversationId, userId, role));
        }
        return conversationId;
    }

    private Map<Integer, String> displayNamesFor(List<Integer> ids) {
        Map<Integer, String> names = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return names;
        }
        for (Object[] row : users.findDisplayNamesByIds(ids)) {
            names.put((Integer) row[0], (String) row[1]);
        }
        return names;
    }
}
