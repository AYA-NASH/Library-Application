package com.luv2code.spring_boot_library.config.seeder;

import com.luv2code.spring_boot_library.config.seeder.dto.SeedPayloads.BookJson;
import com.luv2code.spring_boot_library.entity.Book;
import com.luv2code.spring_boot_library.entity.BookSource;
import com.luv2code.spring_boot_library.entity.Category;
import com.luv2code.spring_boot_library.repository.BookRepository;
import com.luv2code.spring_boot_library.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookCatalogSeeder {

    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;

    public Map<String, Category> seedCategories(List<String> categoryNames) {
        Map<String, Category> map = new HashMap<>();
        for (String name : categoryNames) {
            Category category = new Category();
            category.setName(name);
            category = categoryRepository.save(category);
            map.put(name, category);
        }
        log.info(">> Seeded {} categories.", map.size());
        return map;
    }

    public Map<String, Book> seedBooks(List<BookJson> bookJsons, Map<String, Category> categoryMap) {
        Map<String, Book> map = new HashMap<>();
        for (BookJson json : bookJsons) {
            Book book = new Book();
            book.setTitle(json.getTitle());
            book.setAuthor(json.getAuthor());
            book.setDescription(json.getDescription());
            book.setCopies(json.getCopies());
            book.setCopiesAvailable(json.getCopiesAvailable());
            book.setImg(json.getImg());
            book.setImagePublicId(json.getImagePublicId());
            book.setDataSource(BookSource.valueOf(json.getDataSource()));
            book.setBookUrl(json.getBookUrl());
            book.setPdfPublicId(json.getPdfPublicId());
            book.setPreviewUrl(json.getPreviewUrl());

            if (json.getCategories() != null) {
                for (String catName : json.getCategories()) {
                    Category cat = categoryMap.get(catName);
                    if (cat != null) {
                        book.addCategory(cat);
                    }
                }
            }

            book = bookRepository.save(book);
            map.put(book.getTitle(), book);
        }
        log.info(">> Seeded {} books.", map.size());
        return map;
    }
}

