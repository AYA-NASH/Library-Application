package com.luv2code.spring_boot_library.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.luv2code.spring_boot_library.config.seeder.BookCatalogSeeder;
import com.luv2code.spring_boot_library.config.seeder.CirculationHistorySeeder;
import com.luv2code.spring_boot_library.config.seeder.InteractionSeeder;
import com.luv2code.spring_boot_library.config.seeder.UserAccountSeeder;
import com.luv2code.spring_boot_library.config.seeder.dto.SeedPayloads.CatalogPayload;
import com.luv2code.spring_boot_library.config.seeder.dto.SeedPayloads.InteractionsPayload;
import com.luv2code.spring_boot_library.entity.AppUser;
import com.luv2code.spring_boot_library.entity.Book;
import com.luv2code.spring_boot_library.entity.Category;
import com.luv2code.spring_boot_library.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.Map;

@Slf4j
@Configuration
@Profile({"dev", "docker-dev"})
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private final BookRepository bookRepository;
    private final BookCatalogSeeder bookCatalogSeeder;
    private final UserAccountSeeder userAccountSeeder;
    private final CirculationHistorySeeder circulationHistorySeeder;
    private final InteractionSeeder interactionSeeder;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (bookRepository.count() > 0) {
            log.info(">> Demo database already seeded ({} books present). Verifying demo accounts...", bookRepository.count());
            userAccountSeeder.healDemoAccounts();
            return;
        }

        log.info(">> Starting Modular Dynamic Demo Data Seeding...");

        // 1. Load JSON assets
        CatalogPayload catalog = loadCatalog();
        InteractionsPayload interactions = loadInteractions();

        // 2. Seed Catalog & Users
        Map<String, Category> categoryMap = bookCatalogSeeder.seedCategories(catalog.getCategories());
        Map<String, Book> bookMap = bookCatalogSeeder.seedBooks(catalog.getBooks(), categoryMap);
        Map<String, AppUser> userMap = userAccountSeeder.seedUsers(interactions.getUsers());

        // 3. Seed Interactions & Community
        interactionSeeder.seedReviews(interactions.getReviews(), userMap, bookMap);
        interactionSeeder.seedMessages(interactions.getMessages(), userMap);
        interactionSeeder.seedActivityLogs(userMap, bookMap);

        // 4. Seed Circulation, History, and Bookmarks
        circulationHistorySeeder.seedPayments(userMap);
        circulationHistorySeeder.seedCheckouts(userMap, bookMap);
        circulationHistorySeeder.seedTimeSeriesHistory(userMap, bookMap);
        circulationHistorySeeder.seedReadingProgress(userMap, bookMap);

        printDemoSummary(userMap);
    }

    private CatalogPayload loadCatalog() throws Exception {
        ClassPathResource resource = new ClassPathResource("seed/demo-catalog.json");
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, CatalogPayload.class);
        }
    }

    private InteractionsPayload loadInteractions() throws Exception {
        ClassPathResource resource = new ClassPathResource("seed/demo-interactions.json");
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, InteractionsPayload.class);
        }
    }

    private void printDemoSummary(Map<String, AppUser> userMap) {
        log.info("================================================================================");
        log.info(">> DEMO ENVIRONMENT SEEDED SUCCESSFULLY!");
        log.info(">> Ready for presentation:");
        log.info(">>   Admin Account:    admin@example.com / admin123");
        log.info(">>   Primary Patron:   alex@demo.com     / Password123! (2 active checkouts, reading progress)");
        log.info(">>   Overdue Patron:   sarah@demo.com    / Password123! (1 overdue checkout, $12.00 fee)");
        log.info(">> Total Demo Users: {}", userMap.size());
        log.info("================================================================================");
    }
}
