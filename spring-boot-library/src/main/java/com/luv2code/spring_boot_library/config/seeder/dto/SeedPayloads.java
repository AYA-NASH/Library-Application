package com.luv2code.spring_boot_library.config.seeder.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

public final class SeedPayloads {

    private SeedPayloads() {}

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CatalogPayload {
        private String generatedAt;
        private List<String> categories;
        private List<BookJson> books;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BookJson {
        private String title;
        private String author;
        private String description;
        private int copies;
        private int copiesAvailable;
        private List<String> categories;
        private String img;
        private String imagePublicId;
        private String dataSource;
        private String bookUrl;
        private String pdfPublicId;
        private String previewUrl;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InteractionsPayload {
        private String generatedAt;
        private List<UserJson> users;
        private List<ReviewJson> reviews;
        private List<MessageJson> messages;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class UserJson {
        private String username;
        private String email;
        private String password;
        private String role;
        private String type;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ReviewJson {
        private String userEmail;
        private String bookTitle;
        private double rating;
        private String reviewDescription;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class MessageJson {
        private String userEmail;
        private String title;
        private String question;
        private String response;
        private boolean closed;
    }
}

