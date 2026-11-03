package com.luv2code.spring_boot_library.config.seeder;

import com.luv2code.spring_boot_library.entity.*;
import com.luv2code.spring_boot_library.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class CirculationHistorySeeder {

    private final CheckoutRepository checkoutRepository;
    private final HistoryRepository historyRepository;
    private final DigitalReadHistoryRepository digitalReadHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final UserBookInteractionRepository userBookInteractionRepository;

    public void seedPayments(Map<String, AppUser> userMap) {
        List<Payment> payments = new ArrayList<>();
        for (AppUser user : userMap.values()) {
            Payment payment = new Payment();
            payment.setUser(user);
            if ("sarah@demo.com".equals(user.getEmail())) {
                payment.setLateFees(1200L); // $12.00 overdue fee
            } else {
                payment.setLateFees(0L);
            }
            payments.add(payment);
        }
        paymentRepository.saveAll(payments);
        log.info(">> Seeded {} payment records.", payments.size());
    }

    public void seedCheckouts(Map<String, AppUser> userMap, Map<String, Book> bookMap) {
        List<Book> allBooks = new ArrayList<>(bookMap.values());
        List<Checkout> checkouts = new ArrayList<>();
        LocalDate today = LocalDate.now();

        AppUser alex = userMap.get("alex@demo.com");
        AppUser sarah = userMap.get("sarah@demo.com");

        if (alex != null && allBooks.size() >= 2) {
            checkouts.add(createCheckout(alex, allBooks.get(0), today.minusDays(2), today.plusDays(5)));
            checkouts.add(createCheckout(alex, allBooks.get(1), today.minusDays(5), today.plusDays(2)));
        }

        if (sarah != null && allBooks.size() >= 3) {
            checkouts.add(createCheckout(sarah, allBooks.get(2), today.minusDays(11), today.minusDays(4)));
        }

        List<AppUser> patrons = userMap.values().stream()
                .filter(u -> "USER".equals(u.getRole()) && !"alex@demo.com".equals(u.getEmail()) && !"sarah@demo.com".equals(u.getEmail()))
                .toList();

        if (patrons.size() >= 4 && allBooks.size() >= 7) {
            checkouts.add(createCheckout(patrons.get(0), allBooks.get(3), today.minusDays(10), today.minusDays(3)));
            checkouts.add(createCheckout(patrons.get(1), allBooks.get(4), today.minusDays(1), today.plusDays(6)));
            checkouts.add(createCheckout(patrons.get(2), allBooks.get(5), today.minusDays(3), today.plusDays(4)));
            checkouts.add(createCheckout(patrons.get(3), allBooks.get(6), today.minusDays(2), today.plusDays(5)));
        }

        checkoutRepository.saveAll(checkouts);
        log.info(">> Seeded {} active checkouts.", checkouts.size());
    }

    public void seedTimeSeriesHistory(Map<String, AppUser> userMap, Map<String, Book> bookMap) {
        List<Book> books = new ArrayList<>(bookMap.values());
        List<AppUser> patrons = userMap.values().stream().filter(u -> "USER".equals(u.getRole())).toList();
        if (patrons.isEmpty() || books.isEmpty()) return;

        LocalDate today = LocalDate.now();
        List<History> physicalList = new ArrayList<>();
        List<DigitalReadHistory> digitalList = new ArrayList<>();

        for (int dayOffset = 30; dayOffset >= 1; dayOffset--) {
            LocalDate checkoutDate = today.minusDays(dayOffset);
            int physicalCount = 1 + (dayOffset % 4);
            int digitalCount = 2 + (dayOffset % 5);

            for (int i = 0; i < physicalCount; i++) {
                AppUser user = patrons.get((dayOffset + i) % patrons.size());
                Book book = books.get((dayOffset * 3 + i) % books.size());
                LocalDate returnDate = checkoutDate.plusDays(Math.min(dayOffset - 1, (i % 7) + 3));

                History history = new History();
                history.setUser(user);
                history.setBook(book);
                history.setCheckoutDate(checkoutDate);
                history.setReturnedDate(returnDate);
                physicalList.add(history);
            }

            for (int j = 0; j < digitalCount; j++) {
                AppUser user = patrons.get((dayOffset + j * 2) % patrons.size());
                Book book = books.get((dayOffset * 2 + j) % books.size());

                DigitalReadHistory dr = new DigitalReadHistory();
                dr.setUser(user);
                dr.setBook(book);
                dr.setReadDate(checkoutDate);
                digitalList.add(dr);
            }
        }

        historyRepository.saveAll(physicalList);
        digitalReadHistoryRepository.saveAll(digitalList);
        log.info(">> Seeded 30-day time-series: {} physical loans, {} digital reads.", physicalList.size(), digitalList.size());
    }

    public void seedReadingProgress(Map<String, AppUser> userMap, Map<String, Book> bookMap) {
        AppUser alex = userMap.get("alex@demo.com");
        if (alex == null) return;

        List<Book> internalBooks = bookMap.values().stream()
                .filter(b -> b.getDataSource() == BookSource.INTERNAL)
                .toList();

        List<UserBookInteraction> interactions = new ArrayList<>();
        if (!internalBooks.isEmpty()) {
            UserBookInteraction p1 = new UserBookInteraction();
            p1.setUser(alex);
            p1.setBook(internalBooks.get(0));
            p1.setLastPage(42);
            p1.setLastOpenedAt(java.time.LocalDateTime.now().minusHours(2));
            interactions.add(p1);
        }
        if (internalBooks.size() >= 2) {
            UserBookInteraction p2 = new UserBookInteraction();
            p2.setUser(alex);
            p2.setBook(internalBooks.get(1));
            p2.setLastPage(115);
            p2.setLastOpenedAt(java.time.LocalDateTime.now().minusHours(5));
            interactions.add(p2);
        }

        userBookInteractionRepository.saveAll(interactions);
        log.info(">> Seeded {} patron reading progress bookmarks.", interactions.size());
    }

    private Checkout createCheckout(AppUser user, Book book, LocalDate checkoutDate, LocalDate returnDate) {
        Checkout checkout = new Checkout();
        checkout.setUser(user);
        checkout.setBook(book);
        checkout.setCheckoutDate(checkoutDate);
        checkout.setReturnDate(returnDate);
        return checkout;
    }
}
