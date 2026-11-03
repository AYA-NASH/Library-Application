package com.luv2code.spring_boot_library.config.seeder;

import com.luv2code.spring_boot_library.config.seeder.dto.SeedPayloads.MessageJson;
import com.luv2code.spring_boot_library.config.seeder.dto.SeedPayloads.ReviewJson;
import com.luv2code.spring_boot_library.dto.DashboardDtos;
import com.luv2code.spring_boot_library.entity.*;
import com.luv2code.spring_boot_library.repository.ActivityLogRepository;
import com.luv2code.spring_boot_library.repository.MessageRepository;
import com.luv2code.spring_boot_library.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class InteractionSeeder {

    private final ReviewRepository reviewRepository;
    private final MessageRepository messageRepository;
    private final ActivityLogRepository activityLogRepository;

    public void seedReviews(List<ReviewJson> reviewJsons, Map<String, AppUser> userMap, Map<String, Book> bookMap) {
        List<Review> reviews = new ArrayList<>();
        Set<String> uniquePair = new HashSet<>();

        for (ReviewJson json : reviewJsons) {
            AppUser user = userMap.get(json.getUserEmail());
            Book book = bookMap.get(json.getBookTitle());

            if (user != null && book != null) {
                String pairKey = user.getId() + "|||" + book.getId();
                if (!uniquePair.contains(pairKey)) {
                    uniquePair.add(pairKey);
                    Review review = new Review();
                    review.setUser(user);
                    review.setBook(book);
                    review.setRating(json.getRating());
                    review.setReviewDescription(json.getReviewDescription());
                    reviews.add(review);
                }
            }
        }
        reviewRepository.saveAll(reviews);
        log.info(">> Seeded {} reviews.", reviews.size());
    }

    public void seedMessages(List<MessageJson> messageJsons, Map<String, AppUser> userMap) {
        AppUser admin = userMap.get("admin@example.com");
        List<Message> messages = new ArrayList<>();

        for (MessageJson json : messageJsons) {
            AppUser user = userMap.get(json.getUserEmail());
            if (user != null) {
                Message message = new Message();
                message.setUser(user);
                message.setTitle(json.getTitle());
                message.setQuestion(json.getQuestion());
                message.setResponse(json.getResponse());
                message.setClosed(json.isClosed());
                if (json.isClosed()) {
                    message.setAdmin(admin);
                }
                messages.add(message);
            }
        }
        messageRepository.saveAll(messages);
        log.info(">> Seeded {} support messages.", messages.size());
    }

    public void seedActivityLogs(Map<String, AppUser> userMap, Map<String, Book> bookMap) {
        List<ActivityLog> logs = new ArrayList<>();
        List<Book> books = new ArrayList<>(bookMap.values());
        LocalDateTime now = LocalDateTime.now();

        AppUser admin = userMap.get("admin@example.com");
        AppUser alex = userMap.get("alex@demo.com");

        if (admin != null) {
            logs.add(createLog(
                    DashboardDtos.EventCategory.USER_MANAGEMENT,
                    DashboardDtos.ActionType.USER_REGISTRATION,
                    admin.getEmail(),
                    "Admin initialized demo user accounts",
                    now.minusHours(1)
            ));
        }
        if (alex != null && !books.isEmpty()) {
            logs.add(createLog(
                    DashboardDtos.EventCategory.CIRCULATION,
                    DashboardDtos.ActionType.CHECKOUT_BORROW,
                    alex.getEmail(),
                    books.get(0).getTitle(),
                    now.minusHours(3)
            ));
        }
        if (!books.isEmpty()) {
            logs.add(createLog(
                    DashboardDtos.EventCategory.INVENTORY,
                    DashboardDtos.ActionType.BOOK_ADDED,
                    admin != null ? admin.getEmail() : "system",
                    books.get(0).getTitle(),
                    now.minusHours(6)
            ));
        }

        activityLogRepository.saveAll(logs);
        log.info(">> Seeded {} initial audit activity logs.", logs.size());
    }

    private ActivityLog createLog(
            DashboardDtos.EventCategory category,
            DashboardDtos.ActionType actionType,
            String actor,
            String target,
            LocalDateTime timestamp) {
        ActivityLog log = new ActivityLog();
        log.setCategory(category);
        log.setActionType(actionType);
        log.setActor(actor);
        log.setTarget(target);
        log.setTimestamp(timestamp);
        return log;
    }
}
