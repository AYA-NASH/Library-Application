package com.luv2code.spring_boot_library.service;

import com.luv2code.spring_boot_library.dto.DashboardDtos;
import com.luv2code.spring_boot_library.dto.LoanDtos;
import com.luv2code.spring_boot_library.entity.AppUser;
import com.luv2code.spring_boot_library.entity.Book;
import com.luv2code.spring_boot_library.entity.Checkout;
import com.luv2code.spring_boot_library.entity.Payment;
import com.luv2code.spring_boot_library.event.ActivityOccurredEvent;
import com.luv2code.spring_boot_library.exception.DuplicateResourceException;
import com.luv2code.spring_boot_library.exception.ResourceNotFoundException;
import com.luv2code.spring_boot_library.mapper.LoanMapper;
import com.luv2code.spring_boot_library.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@Transactional
@RequiredArgsConstructor
public class BookLoanService {

    private final BookRepository bookRepository;
    private final CheckoutRepository checkoutRepository;
    private final HistoryRepository historyRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final LoanMapper loanMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public Page<LoanDtos.ShelfResponse> currentLoans(String userEmail, Pageable pageable) {
        Page<Checkout> checkoutList = checkoutRepository.findAllByUserEmailWithBooks(userEmail, pageable);
        return checkoutList.map(loanMapper::toShelfResponse);
    }

    public LoanDtos.ShelfResponse checkoutBook(String userEmail, Long bookId) {

        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));

        validateUserEligibility(userEmail, bookId, book);

        book.setCopiesAvailable(book.getCopiesAvailable() - 1);
        bookRepository.save(book);

        Checkout checkout = new Checkout();
        checkout.setUser(userRepository.findByEmail(userEmail));
        checkout.setBook(book);
        checkout.setCheckoutDate(LocalDate.now());
        checkout.setReturnDate(LocalDate.now().plusDays(7));

        checkoutRepository.save(checkout);

        DashboardDtos.RecentActivity activity = new DashboardDtos.RecentActivity(
                DashboardDtos.EventCategory.CIRCULATION,
                DashboardDtos.ActionType.CHECKOUT_BORROW,
                userEmail,
                book.getTitle(),
                LocalDateTime.now()
        );

        eventPublisher.publishEvent(new ActivityOccurredEvent(activity));

        return loanMapper.toShelfResponse(checkout);
    }

    public void returnBook(String userEmail, Long bookId) {
        AppUser user = userRepository.findByEmail(userEmail);
        if (user == null) throw new ResourceNotFoundException("User not found");

        Checkout checkout = checkoutRepository.findByUserEmailAndBookId(userEmail, bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan record not found"));

        // 1. Calculate Late Fees (1 unit per day late)
        long overdueDays = ChronoUnit.DAYS.between(checkout.getReturnDate(), LocalDate.now());
        if (overdueDays > 0) {
            handleLatePayment(user, overdueDays);
        }

        // 2. Archive to History (The Snapshot)
        historyRepository.save(loanMapper.toHistoryEntity(checkout));

        // 3. Replenish Inventory and Cleanup
        Book book = checkout.getBook();
        book.setCopiesAvailable(book.getCopiesAvailable() + 1);
        bookRepository.save(book);

        checkoutRepository.delete(checkout);

        DashboardDtos.RecentActivity activity = new DashboardDtos.RecentActivity(
                DashboardDtos.EventCategory.CIRCULATION,
                DashboardDtos.ActionType.CHECKOUT_RETURN,
                userEmail,
                book.getTitle(),
                LocalDateTime.now()
        );

        eventPublisher.publishEvent(new ActivityOccurredEvent(activity));
    }

    public void renewLoan(String userEmail, Long bookId) {
        Checkout checkout = checkoutRepository.findByUserEmailAndBookId(userEmail, bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found"));

        if (checkout.getReturnDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Overdue books cannot be renewed. Please return it first.");
        }

        checkout.setReturnDate(LocalDate.now().plusDays(7));
        checkoutRepository.save(checkout);

        DashboardDtos.RecentActivity activity = new DashboardDtos.RecentActivity(
                DashboardDtos.EventCategory.CIRCULATION,
                DashboardDtos.ActionType.CHECKOUT_RENEW,
                userEmail,
                checkout.getBook().getTitle(),
                LocalDateTime.now()
        );

        eventPublisher.publishEvent(new ActivityOccurredEvent(activity));
    }

    public int countCheckouts(String userEmail) {
        return checkoutRepository.countByUserEmail(userEmail);
    }

    public boolean isBookCheckedOutByUser(String userEmail, Long bookId) {
        return checkoutRepository.findByUserEmailAndBookId(userEmail, bookId).isPresent();
    }

    private void validateUserEligibility(String userEmail, Long bookId, Book book) {
        AppUser user = userRepository.findByEmail(userEmail);
        if (user == null) throw new ResourceNotFoundException("User not found");

        if (book.getCopiesAvailable() <= 0) throw new IllegalArgumentException("No copies available");

        if (checkoutRepository.countByUserEmail(userEmail) >= 5)
            throw new IllegalArgumentException("Maximum loan limit reached (5 books).");

        if (checkoutRepository.existsByUserEmailAndReturnDateBefore(userEmail, LocalDate.now()))
            throw new IllegalArgumentException("You have overdue books. Return them before checking out new ones.");

        if (checkoutRepository.findByUserEmailAndBookId(userEmail, bookId).isPresent())
            throw new DuplicateResourceException("You already have this book checked out.");

        paymentRepository.findByUserId(user.getId()).ifPresent(payment -> {
            if (payment.getLateFees() != null && payment.getLateFees() > 0) {
                double dollars = payment.getLateFees() / 100.0;
                throw new IllegalArgumentException(
                        String.format("Outstanding fees: $%.2f. Please pay at the billing section.", dollars)
                );
            }
        });
    }

    private void handleLatePayment(AppUser user, long overdueDays) {
        long feeToAdd = overdueDays * 100L;

        Payment payment = paymentRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    Payment newPayment = new Payment();
                    newPayment.setUser(user);
                    newPayment.setLateFees(0L);
                    return newPayment;
                });
        payment.setLateFees(payment.getLateFees() + feeToAdd);
        paymentRepository.save(payment);

        String target =String.format("Assessed Fee: $%.2f", feeToAdd / 100.0);
        DashboardDtos.RecentActivity activity = new DashboardDtos.RecentActivity(
                DashboardDtos.EventCategory.TRANSACTIONAL,
                DashboardDtos.ActionType.FEE_LATE,
                user.getEmail(),
                target,
                LocalDateTime.now()
        );

        eventPublisher.publishEvent(new ActivityOccurredEvent(activity));
    }
}
