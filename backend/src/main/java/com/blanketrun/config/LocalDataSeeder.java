package com.blanketrun.config;

import com.blanketrun.chat.ChatService;
import com.blanketrun.chat.dto.ConversationResponse;
import com.blanketrun.common.CodeSecurityUtil;
import com.blanketrun.common.GeohashUtil;
import com.blanketrun.inventory.InventoryItem;
import com.blanketrun.inventory.InventoryRepository;
import com.blanketrun.request.RequestRepository;
import com.blanketrun.request.ResourceRequest;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Seeds realistic Portland-area Volunteers, Organizers, Requests, Inventory, and Chat threads
 * in the {@code local} profile when the database is empty.
 */
@Component
@Profile("local")
@Order(2)
public class LocalDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalDataSeeder.class);

    private final UserRepository userRepository;
    private final RequestRepository requestRepository;
    private final InventoryRepository inventoryRepository;
    private final ChatService chatService;
    private final PasswordEncoder passwordEncoder;
    private final CodeSecurityUtil codeSecurityUtil;

    public LocalDataSeeder(
            UserRepository userRepository,
            RequestRepository requestRepository,
            InventoryRepository inventoryRepository,
            ChatService chatService,
            PasswordEncoder passwordEncoder,
            CodeSecurityUtil codeSecurityUtil
    ) {
        this.userRepository = userRepository;
        this.requestRepository = requestRepository;
        this.inventoryRepository = inventoryRepository;
        this.chatService = chatService;
        this.passwordEncoder = passwordEncoder;
        this.codeSecurityUtil = codeSecurityUtil;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.findByEmail("alex.morgan@email.com").isPresent()) {
            log.debug("Local seed data already present; skipping");
            return;
        }

        String now = Instant.now().toString();
        String passHash = passwordEncoder.encode("Password123!");

        User alex = createUser("usr_seed_alex", "Alex Morgan", "AM", "alex.morgan@email.com",
                "(555) 010-2486", "VOLUNTEER", "Portland, Oregon", 45.5152, -122.6784, "sage", passHash, now);
        createUser("usr_seed_maya", "Maya Lin", "ML", "maya.lin@email.com",
                "(555) 010-3911", "VOLUNTEER", "Pearl District, Portland", 45.5260, -122.6830, "gold", passHash, now);

        User harbor = createUser("usr_seed_harbor", "Harbor House", "HH", "harbor@example.org",
                "(555) 013-2048", "ORGANIZER", "18 Maple Street, Portland", 45.5202, -122.6742, "rose", passHash, now);
        User northside = createUser("usr_seed_northside", "Northside Community", "NC", "northside@example.org",
                "(555) 018-3351", "ORGANIZER", "220 Oak Avenue, Portland", 45.5310, -122.6680, "sage", passHash, now);
        User opendoor = createUser("usr_seed_opendoor", "Open Door Outreach", "OD", "opendoor@example.org",
                "(555) 014-7820", "ORGANIZER", "5 River Walk, Portland", 45.5090, -122.6710, "gold", passHash, now);

        createRequest("req_seed_1", harbor, "Winter blankets",
                "We are preparing warm beds for families arriving this week.", 40, 24, now);
        createRequest("req_seed_2", northside, "Warm jackets",
                "Adult and children’s coats are both welcome.", 18, 12, now);
        createRequest("req_seed_3", opendoor, "Sleeping bags",
                "Any size or style helps. Thank you for showing up.", 8, 8, now);

        createInventory("inv_seed_1", alex, "Clean wool blankets", 8,
                "Washed and folded, ready for pickup.", "Riverside collection point", "▰", now);
        createInventory("inv_seed_2", alex, "Kids’ winter coats", 5,
                "Ages 5–10, gently used.", "My location", "♧", now);

        ConversationResponse c1 = chatService.startOrGetConversation(harbor.getUserId(), alex.getUserId());
        chatService.sendMessage(c1.conversationId(), harbor.getUserId(),
                "Hi there! Thanks for helping our neighbors. Let me know if you have any questions.");

        ConversationResponse c2 = chatService.startOrGetConversation(northside.getUserId(), alex.getUserId());
        chatService.sendMessage(c2.conversationId(), northside.getUserId(),
                "Pickup is at the side entrance.");

        log.info("Seeded local Volunteers, Organizers, Requests, Inventory, and Chat threads");
    }

    private User createUser(
            String id, String name, String initials, String email, String phone,
            String role, String location, double lat, double lng, String color,
            String passHash, String now
    ) {
        User u = new User();
        u.setUserId(id);
        u.setName(name);
        u.setInitials(initials);
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(passHash);
        u.setRole(role);
        u.setAccountStatus("ACTIVE");
        u.setLocation(location);
        u.setLatitude(lat);
        u.setLongitude(lng);
        u.setGeohash4(GeohashUtil.encode(lat, lng, 4));
        u.setColor(color);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        return userRepository.saveWithUniqueEmail(u);
    }

    private void createRequest(
            String id, User org, String title, String note,
            int original, int remaining, String now
    ) {
        ResourceRequest r = new ResourceRequest();
        r.setRequestId(id);
        r.setOrganizerId(org.getUserId());
        r.setOrg(org.getName());
        r.setInitials(org.getInitials());
        r.setColor(org.getColor());
        r.setTitle(title);
        r.setNote(note);
        r.setOriginal(original);
        r.setAmount(remaining);
        r.setAddress(org.getLocation());
        r.setLatitude(org.getLatitude());
        r.setLongitude(org.getLongitude());
        r.setGeohash4(org.getGeohash4());
        r.setPhone(org.getPhone());
        r.setContactEmail(org.getEmail());
        r.setImageUrls(List.of());
        r.setPrivateCodeHash(codeSecurityUtil.hashCode("123456"));
        r.setStatus("PENDING");
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        requestRepository.save(r);
    }

    private void createInventory(
            String id, User volunteer, String title, int amount,
            String note, String location, String icon, String now
    ) {
        InventoryItem item = new InventoryItem();
        item.setInventoryId(id);
        item.setVolunteerId(volunteer.getUserId());
        item.setTitle(title);
        item.setAmount(amount);
        item.setUnit("items");
        item.setNote(note);
        item.setLocation(location);
        item.setLatitude(volunteer.getLatitude());
        item.setLongitude(volunteer.getLongitude());
        item.setGeohash4(volunteer.getGeohash4());
        item.setPhone(volunteer.getPhone());
        item.setEmail(volunteer.getEmail());
        item.setIcon(icon);
        item.setImageUrls(List.of());
        item.setStatus("ACTIVE");
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        inventoryRepository.save(item);
    }
}
