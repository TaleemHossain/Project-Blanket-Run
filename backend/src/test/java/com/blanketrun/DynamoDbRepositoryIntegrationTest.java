package com.blanketrun;

import com.blanketrun.chat.ChatMessage;
import com.blanketrun.chat.ChatRepository;
import com.blanketrun.chat.Conversation;
import com.blanketrun.chat.UserConversation;
import com.blanketrun.common.DuplicateEmailException;
import com.blanketrun.delivery.Delivery;
import com.blanketrun.delivery.DeliveryRepository;
import com.blanketrun.inventory.InventoryItem;
import com.blanketrun.inventory.InventoryRepository;
import com.blanketrun.request.RequestRepository;
import com.blanketrun.request.ResourceRequest;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("local")
@TestPropertySource(properties = "app.aws.dynamodb.table-prefix=test_")
class DynamoDbRepositoryIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RequestRepository requestRepository;

    @Autowired
    private DeliveryRepository deliveryRepository;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private ChatRepository chatRepository;

    @Test
    void saveAndRetrieveUserByIdAndEmail() {
        String id = "usr_" + UUID.randomUUID();
        String email = "vol-" + UUID.randomUUID() + "@example.com";

        User user = new User();
        user.setUserId(id);
        user.setName("Alex Morgan");
        user.setInitials("AM");
        user.setEmail(email);
        user.setRole("VOLUNTEER");
        user.setGeohash4("c20f");
        user.setCreatedAt(Instant.now().toString());

        userRepository.saveWithUniqueEmail(user);

        assertThat(userRepository.findById(id)).isPresent()
                .get()
                .extracting(User::getName)
                .isEqualTo("Alex Morgan");

        assertThat(userRepository.findByEmail(email.toUpperCase())).isPresent()
                .get()
                .extracting(User::getUserId)
                .isEqualTo(id);
    }

    @Test
    void duplicateEmailThrowsDuplicateEmailException() {
        String email = "dup-" + UUID.randomUUID() + "@example.com";

        User first = new User();
        first.setUserId("usr_" + UUID.randomUUID());
        first.setEmail(email);
        first.setName("First User");
        first.setRole("VOLUNTEER");
        first.setCreatedAt(Instant.now().toString());
        userRepository.saveWithUniqueEmail(first);

        User second = new User();
        second.setUserId("usr_" + UUID.randomUUID());
        second.setEmail("  " + email.toUpperCase() + " ");
        second.setName("Second User");
        second.setRole("ORGANIZER");
        second.setCreatedAt(Instant.now().toString());

        assertThatThrownBy(() -> userRepository.saveWithUniqueEmail(second))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void saveAndQueryRequestsByOrganizerAndStatus() {
        String orgId = "org_" + UUID.randomUUID();
        String reqId = "req_" + UUID.randomUUID();
        String now = Instant.now().toString();

        ResourceRequest req = new ResourceRequest();
        req.setRequestId(reqId);
        req.setOrganizerId(orgId);
        req.setOrg("Harbor House");
        req.setTitle("Winter blankets");
        req.setOriginal(40);
        req.setAmount(24);
        req.setStatus("PENDING");
        req.setGeohash4("c20f");
        req.setCreatedAt(now);
        req.setUpdatedAt(now);

        requestRepository.save(req);

        assertThat(requestRepository.findById(reqId)).isPresent();
        assertThat(requestRepository.findByOrganizerId(orgId))
                .extracting(ResourceRequest::getRequestId)
                .contains(reqId);
        assertThat(requestRepository.findByStatus("PENDING"))
                .extracting(ResourceRequest::getRequestId)
                .contains(reqId);
    }

    @Test
    void saveAndQueryDeliveriesByVolunteerOrganizerAndExpiry() {
        String deliveryId = "del_" + UUID.randomUUID();
        String volunteerId = "vol_" + UUID.randomUUID();
        String organizerId = "org_" + UUID.randomUUID();
        String createdAt = "2026-12-17T10:00:00Z";
        String expiresAt = "2026-12-18T10:00:00Z";

        Delivery delivery = new Delivery();
        delivery.setDeliveryId(deliveryId);
        delivery.setRequestId("req_" + UUID.randomUUID());
        delivery.setVolunteerId(volunteerId);
        delivery.setOrganizerId(organizerId);
        delivery.setTitle("Winter blankets");
        delivery.setOrg("Harbor House");
        delivery.setAmount(10);
        delivery.setStatus("PENDING_DELIVERY");
        delivery.setStatusCreatedAt("PENDING_DELIVERY#" + createdAt);
        delivery.setExpiresAt(expiresAt);
        delivery.setCreatedAt(createdAt);

        deliveryRepository.save(delivery);

        assertThat(deliveryRepository.findById(deliveryId)).isPresent();
        assertThat(deliveryRepository.findByVolunteerId(volunteerId))
                .extracting(Delivery::getDeliveryId)
                .contains(deliveryId);
        assertThat(deliveryRepository.findByOrganizerIdAndStatus(organizerId, "PENDING_DELIVERY"))
                .extracting(Delivery::getDeliveryId)
                .contains(deliveryId);
        assertThat(deliveryRepository.findExpiredByStatus("PENDING_DELIVERY", "2026-12-18T10:00:01Z"))
                .extracting(Delivery::getDeliveryId)
                .contains(deliveryId);
    }

    @Test
    void saveAndQueryInventoryByVolunteer() {
        String volunteerId = "vol_" + UUID.randomUUID();
        String invId = "inv_" + UUID.randomUUID();
        String now = Instant.now().toString();

        InventoryItem item = new InventoryItem();
        item.setInventoryId(invId);
        item.setVolunteerId(volunteerId);
        item.setTitle("Clean wool blankets");
        item.setAmount(8);
        item.setUnit("items");
        item.setStatus("ACTIVE");
        item.setGeohash4("c20f");
        item.setCreatedAt(now);
        item.setUpdatedAt(now);

        inventoryRepository.save(item);

        List<InventoryItem> items = inventoryRepository.findByVolunteerId(volunteerId);
        assertThat(items).hasSize(1);
        assertThat(items.get(0).getTitle()).isEqualTo("Clean wool blankets");
    }

    @Test
    void persistConversationsUserInboxAndMessages() {
        String convId = "conv_" + UUID.randomUUID();
        String userA = "usrA_" + UUID.randomUUID();
        String userB = "usrB_" + UUID.randomUUID();
        String pairKey = userA.compareTo(userB) < 0 ? userA + "#" + userB : userB + "#" + userA;

        Conversation conv = new Conversation();
        conv.setConversationId(convId);
        conv.setParticipantKey(pairKey);
        conv.setParticipant1Id(userA);
        conv.setParticipant2Id(userB);
        conv.setCreatedAt("2026-12-17T10:00:00Z");
        chatRepository.saveConversation(conv);

        assertThat(chatRepository.findConversationByParticipantKey(pairKey))
                .isPresent()
                .get()
                .extracting(Conversation::getConversationId)
                .isEqualTo(convId);

        UserConversation uc = new UserConversation();
        uc.setUserId(userA);
        uc.setConversationId(convId);
        uc.setOtherUserId(userB);
        uc.setOtherUserName("Harbor House");
        uc.setLastMessage("Hello!");
        uc.setLastMessageAt("2026-12-17T10:01:00Z");
        uc.setUnreadCount(1);
        chatRepository.saveUserConversation(uc);

        assertThat(chatRepository.findUserConversationsOrderByRecent(userA))
                .extracting(UserConversation::getConversationId)
                .contains(convId);

        ChatMessage msg1 = new ChatMessage();
        msg1.setConversationId(convId);
        msg1.setMessageId("01J0001");
        msg1.setSenderId(userB);
        msg1.setReceiverId(userA);
        msg1.setContent("Hi there!");
        msg1.setRead(false);
        msg1.setCreatedAt("2026-12-17T10:00:30Z");
        chatRepository.saveMessage(msg1);

        ChatMessage msg2 = new ChatMessage();
        msg2.setConversationId(convId);
        msg2.setMessageId("01J0002");
        msg2.setSenderId(userA);
        msg2.setReceiverId(userB);
        msg2.setContent("On my way!");
        msg2.setRead(true);
        msg2.setCreatedAt("2026-12-17T10:01:00Z");
        chatRepository.saveMessage(msg2);

        List<ChatMessage> history = chatRepository.findMessagesByConversationId(convId);
        assertThat(history).extracting(ChatMessage::getContent)
                .containsExactly("Hi there!", "On my way!");
    }
}
