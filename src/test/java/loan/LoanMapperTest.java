package loan;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoanMapperTest {

    @Test
    void toSummaryDtoMapsActiveAndOverdueLoans() {
        LocalDate today = LocalDate.now();
        Loan onTimeLoan = new Loan(10, 5, 2, today.minusDays(3), today.plusDays(11), null);
        Loan overdueLoan = new Loan(11, 6, 2, today.minusDays(20), today.minusDays(6), null);

        LoanSummaryDto onTimeDto = LoanMapper.toSummaryDto(onTimeLoan, "Dune");
        assertEquals(10, onTimeDto.id());
        assertEquals("Dune", onTimeDto.bookTitle());
        assertEquals(onTimeLoan.getLoanDate(), onTimeDto.loanDate());
        assertEquals(onTimeLoan.getDueDate(), onTimeDto.dueDate());
        assertFalse(onTimeDto.overdue());

        LoanSummaryDto overdueDto = LoanMapper.toSummaryDto(overdueLoan, "Foundation");
        assertEquals(11, overdueDto.id());
        assertEquals("Foundation", overdueDto.bookTitle());
        assertTrue(overdueDto.overdue());
    }

    @Test
    void toHistoryDtoMapsReturnedLoan() {
        LocalDate loanDate = LocalDate.of(2025, 1, 10);
        LocalDate dueDate = LocalDate.of(2025, 1, 24);
        LocalDate returnDate = LocalDate.of(2025, 1, 20);
        Loan returnedLoan = new Loan(22, 8, 4, loanDate, dueDate, returnDate);

        assertFalse(returnedLoan.isOverdue());
        assertTrue(returnedLoan.isReturned());
        assertFalse(returnedLoan.isActive());

        LoanHistoryDto dto = LoanMapper.toHistoryDto(returnedLoan, "Solaris");
        assertEquals(22, dto.id());
        assertEquals("Solaris", dto.bookTitle());
        assertEquals(loanDate, dto.loanDate());
        assertEquals(dueDate, dto.dueDate());
        assertEquals(returnDate, dto.returnDate());
    }

    @Test
    void toActiveLoanDtoMapsBookTitleMemberNameAndOverdueStatus() {
        LocalDate today = LocalDate.now();
        Loan overdueLoan = new Loan(30, 9, 7, today.minusWeeks(3), today.minusWeeks(1), null);

        ActiveLoanDto dto = LoanMapper.toActiveLoanDto(overdueLoan, "Neuromancer", "Emma Hill");

        assertEquals(30, dto.id());
        assertEquals("Neuromancer", dto.bookTitle());
        assertEquals("Emma Hill", dto.memberName());
        assertEquals(overdueLoan.getLoanDate(), dto.loanDate());
        assertEquals(overdueLoan.getDueDate(), dto.dueDate());
        assertTrue(dto.overdue());
    }
}
