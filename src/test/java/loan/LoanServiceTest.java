package loan;

import book.Book;
import book.BookRepository;
import member.Member;
import member.MemberException;
import member.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private BookRepository bookRepository;

    private LoanService loanService;
    private Member librarian;
    private Member activeReader;
    private Member otherReader;
    private Member suspendedReader;
    private Member expiredReader;

    @BeforeEach
    void setUp() {
        loanService = new LoanService(loanRepository, memberRepository, bookRepository);
        librarian = new Member(1, "Emma", "Hill", "emma.hill88@email.com",
                LocalDate.of(2022, 10, 14), "standard", "active", "hash", "LIBRARIAN");
        activeReader = new Member(8, "Abigail", "Thomas", "abigail.thomas4@email.com",
                LocalDate.of(2021, 7, 30), "standard", "active", "hash", "READER");
        otherReader = new Member(10, "Mason", "Anderson", "mason.anderson13@email.com",
                LocalDate.of(2020, 10, 12), "standard", "active", "hash", "READER");
        suspendedReader = new Member(17, "Amelia", "Wright", "amelia.wright8@email.com",
                LocalDate.of(2018, 3, 31), "standard", "suspended", "hash", "READER");
        expiredReader = new Member(36, "Ava", "White", "ava.white25@email.com",
                LocalDate.of(2022, 8, 4), "standard", "expired", "hash", "READER");
    }

    @Test
    void createLoanSucceedsForActiveReaderWithTwoWeekDueDate() throws SQLException {
        Book availableBook = bookWithCopies(5, "Wild Night of Ice", 2, 1);
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(bookRepository.getById(5)).thenReturn(Optional.of(availableBook));

        loanService.createLoan(activeReader, 8, 5);

        ArgumentCaptor<Loan> loanCaptor = ArgumentCaptor.forClass(Loan.class);
        verify(loanRepository).createLoan(loanCaptor.capture());

        Loan created = loanCaptor.getValue();
        assertEquals(5, created.getBookId());
        assertEquals(8, created.getMemberId());
        assertEquals(created.getLoanDate().plusWeeks(2), created.getDueDate());
    }

    @Test
    void createLoanAllowsLibrarianToBorrowOnBehalfOfReader() throws SQLException {
        Book availableBook = bookWithCopies(5, "Wild Night of Ice", 2, 1);
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(bookRepository.getById(5)).thenReturn(Optional.of(availableBook));

        loanService.createLoan(librarian, 8, 5);

        verify(loanRepository).createLoan(any(Loan.class));
    }

    @Test
    void createLoanRejectsReaderBorrowingForAnotherMemberOrNullCaller() throws SQLException {
        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> loanService.createLoan(null, 8, 5)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> loanService.createLoan(activeReader, 10, 5)).getMessage());

        verify(loanRepository, never()).createLoan(any());
    }

    @Test
    void createLoanBlocksSuspendedAndExpiredAccounts() throws SQLException {
        when(memberRepository.getById(17)).thenReturn(Optional.of(suspendedReader));
        when(memberRepository.getById(36)).thenReturn(Optional.of(expiredReader));

        MemberException suspendedEx = assertThrows(
                MemberException.class,
                () -> loanService.createLoan(suspendedReader, 17, 5)
        );
        assertTrue(suspendedEx.getMessage().contains("suspended"));

        MemberException expiredEx = assertThrows(
                MemberException.class,
                () -> loanService.createLoan(librarian, 36, 5)
        );
        assertTrue(expiredEx.getMessage().contains("expired"));

        verify(loanRepository, never()).createLoan(any());
    }

    @Test
    void createLoanBlocksWhenNoBookCopiesAreAvailable() throws SQLException {
        Book unavailableBook = bookWithCopies(1, "Wild Throne of Secrets", 1, 0);
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(bookRepository.getById(1)).thenReturn(Optional.of(unavailableBook));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> loanService.createLoan(activeReader, 8, 1)
        );
        assertEquals("Book is not available for loan.", ex.getMessage());
        verify(loanRepository, never()).createLoan(any());
    }

    @Test
    void extendLoanAddsTwoWeeksForActiveNonOverdueLoan() throws SQLException {
        LocalDate loanDate = LocalDate.now().minusDays(3);
        LocalDate dueDate = loanDate.plusWeeks(2);
        Loan activeLoan = new Loan(40, 5, 8, loanDate, dueDate, null);

        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(loanRepository.getById(40)).thenReturn(Optional.of(activeLoan));

        loanService.extendLoanForMember(activeReader, 40);

        verify(loanRepository).extendLoan(40, dueDate.plusWeeks(2));
    }

    @Test
    void extendLoanBlocksOverdueLoan() throws SQLException {
        LocalDate loanDate = LocalDate.now().minusWeeks(3);
        LocalDate dueDate = loanDate.plusWeeks(2);
        Loan overdueLoan = new Loan(41, 5, 8, loanDate, dueDate, null);

        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(loanRepository.getById(41)).thenReturn(Optional.of(overdueLoan));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> loanService.extendLoanForMember(activeReader, 41)
        );
        assertEquals("Overdue loans cannot be extended.", ex.getMessage());
        verify(loanRepository, never()).extendLoan(anyInt(), any());
    }

    @Test
    void extendLoanBlocksSecondExtension() throws SQLException {
        LocalDate loanDate = LocalDate.now().minusDays(2);
        LocalDate alreadyExtendedDueDate = loanDate.plusWeeks(4);
        Loan alreadyExtendedLoan = new Loan(42, 5, 8, loanDate, alreadyExtendedDueDate, null);

        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(loanRepository.getById(42)).thenReturn(Optional.of(alreadyExtendedLoan));

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> loanService.extendLoanForMember(activeReader, 42)
        );
        assertEquals("Loan has already been extended once.", ex.getMessage());
        verify(loanRepository, never()).extendLoan(anyInt(), any());
    }

    @Test
    void extendLoanBlocksSuspendedMemberAndForeignOrReturnedLoans() throws SQLException {
        when(memberRepository.getById(17)).thenReturn(Optional.of(suspendedReader));
        assertThrows(MemberException.class, () -> loanService.extendLoanForMember(suspendedReader, 40));

        LocalDate today = LocalDate.now();
        Loan foreignLoan = new Loan(43, 5, 10, today, today.plusWeeks(2), null);
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(loanRepository.getById(43)).thenReturn(Optional.of(foreignLoan));
        assertEquals("That loan does not belong to the current member.",
                assertThrows(IllegalArgumentException.class, () -> loanService.extendLoanForMember(activeReader, 43)).getMessage());

        Loan returnedLoan = new Loan(44, 5, 8, today.minusDays(5), today.plusDays(9), today.minusDays(1));
        when(loanRepository.getById(44)).thenReturn(Optional.of(returnedLoan));
        assertEquals("Loan has already been returned.",
                assertThrows(IllegalStateException.class, () -> loanService.extendLoanForMember(activeReader, 44)).getMessage());
    }

    @Test
    void returnLoanForMemberValidatesOwnershipAndActiveState() throws SQLException {
        LocalDate today = LocalDate.now();
        Loan ownActiveLoan = new Loan(50, 5, 8, today.minusDays(2), today.plusDays(12), null);
        Loan otherMemberLoan = new Loan(51, 5, 10, today.minusDays(2), today.plusDays(12), null);

        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(loanRepository.getById(50)).thenReturn(Optional.of(ownActiveLoan));
        when(loanRepository.getById(51)).thenReturn(Optional.of(otherMemberLoan));

        loanService.returnLoanForMember(activeReader, 50);
        verify(loanRepository).returnLoan(50);

        assertEquals("That loan does not belong to the current member.",
                assertThrows(IllegalArgumentException.class, () -> loanService.returnLoanForMember(activeReader, 51)).getMessage());
    }

    @Test
    void memberScopedLoanOperationsEnforceCallerIdentity() throws SQLException {
        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> loanService.getActiveLoansByMember(null, 8)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> loanService.getActiveLoansByMember(activeReader, 10)).getMessage());
        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> loanService.getLoanHistoryByMember(null, 8)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> loanService.getLoanHistoryByMember(activeReader, 10)).getMessage());
        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> loanService.returnLoanForMember(null, 50)).getMessage());
        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> loanService.extendLoanForMember(null, 50)).getMessage());

        verify(loanRepository, never()).getActiveLoansByMember(anyInt());
        verify(loanRepository, never()).getLoanHistoryByMember(anyInt());
        verify(loanRepository, never()).returnLoan(anyInt());
        verify(loanRepository, never()).extendLoan(anyInt(), any());
    }

    @Test
    void adminLoanOperationsEnforceLibrarianRole() throws SQLException {
        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> loanService.getAllActiveLoans(null)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> loanService.getAllActiveLoans(activeReader)).getMessage());
        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> loanService.returnLoan(null, 50)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> loanService.returnLoan(otherReader, 50)).getMessage());

        verify(loanRepository, never()).getActiveLoans();
        verify(loanRepository, never()).returnLoan(anyInt());
    }

    @Test
    void librarianCanViewAllActiveLoansAndRegisterReturn() throws SQLException {
        LocalDate today = LocalDate.now();
        Loan activeLoan = new Loan(60, 5, 8, today.minusDays(2), today.plusDays(12), null);
        Loan returnedLoan = new Loan(61, 5, 8, today.minusDays(10), today.plusDays(4), today.minusDays(1));

        when(loanRepository.getActiveLoans()).thenReturn(List.of(activeLoan));
        when(bookRepository.getById(5)).thenReturn(Optional.of(bookWithCopies(5, "Dune", 3, 2)));
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));

        List<ActiveLoanDto> activeDtos = loanService.getAllActiveLoans(librarian);
        assertEquals(1, activeDtos.size());
        assertEquals("Dune", activeDtos.getFirst().bookTitle());
        assertEquals("Abigail Thomas", activeDtos.getFirst().memberName());

        when(loanRepository.getById(60)).thenReturn(Optional.of(activeLoan));
        loanService.returnLoan(librarian, 60);
        verify(loanRepository).returnLoan(60);

        when(loanRepository.getById(61)).thenReturn(Optional.of(returnedLoan));
        assertEquals("Loan has already been returned.",
                assertThrows(IllegalStateException.class, () -> loanService.returnLoan(librarian, 61)).getMessage());
    }

    @Test
    void extendLoanAllowsExtensionOnDueDateBoundary() throws SQLException {
        LocalDate dueDateToday = LocalDate.now();
        LocalDate loanDate = dueDateToday.minusWeeks(2);
        Loan dueTodayLoan = new Loan(70, 5, 8, loanDate, dueDateToday, null);

        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(loanRepository.getById(70)).thenReturn(Optional.of(dueTodayLoan));

        loanService.extendLoanForMember(activeReader, 70);

        verify(loanRepository).extendLoan(70, dueDateToday.plusWeeks(2));
    }

    @Test
    void getActiveLoansAndLoanHistoryMapDtosWithFallbackForMissingBook() throws SQLException {
        LocalDate today = LocalDate.now();
        Loan active = new Loan(80, 99, 8, today.minusDays(1), today.plusDays(13), null);
        Loan returned = new Loan(81, 5, 8, today.minusDays(20), today.minusDays(6), today.minusDays(10));

        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(loanRepository.getActiveLoansByMember(8)).thenReturn(List.of(active));
        when(bookRepository.getById(99)).thenReturn(Optional.empty());
        when(loanRepository.getLoanHistoryByMember(8)).thenReturn(List.of(returned));
        when(bookRepository.getById(5)).thenReturn(Optional.of(bookWithCopies(5, "Dune", 3, 2)));

        List<LoanSummaryDto> activeDtos = loanService.getActiveLoansByMember(activeReader, 8);
        assertEquals(1, activeDtos.size());
        assertEquals("Unknown book", activeDtos.getFirst().bookTitle());

        List<LoanHistoryDto> historyDtos = loanService.getLoanHistoryByMember(librarian, 8);
        assertEquals(1, historyDtos.size());
        assertEquals("Dune", historyDtos.getFirst().bookTitle());

        when(memberRepository.getById(999)).thenReturn(Optional.empty());
        assertEquals("Member not found.",
                assertThrows(IllegalArgumentException.class, () -> loanService.getActiveLoansByMember(librarian, 999)).getMessage());
    }

    @Test
    void createLoanRejectsInvalidIdsAndMissingEntities() throws SQLException {
        assertThrows(IllegalArgumentException.class, () -> loanService.createLoan(librarian, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> loanService.createLoan(librarian, 8, -1));

        when(memberRepository.getById(999)).thenReturn(Optional.empty());
        assertEquals("Member not found.",
                assertThrows(IllegalArgumentException.class, () -> loanService.createLoan(librarian, 999, 5)).getMessage());

        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(bookRepository.getById(999)).thenReturn(Optional.empty());
        assertEquals("Book not found.",
                assertThrows(IllegalArgumentException.class, () -> loanService.createLoan(activeReader, 8, 999)).getMessage());
    }

    private static Book bookWithCopies(int id, String title, int total, int available) {
        Book book = new Book();
        book.setId(id);
        book.setTitle(title);
        book.setTotalCopies(total);
        book.setAvailableCopies(available);
        return book;
    }
}
