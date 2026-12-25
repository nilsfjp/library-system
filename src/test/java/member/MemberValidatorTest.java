package member;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MemberValidatorTest {

    @Test
    void validateIdAcceptsPositiveInteger() {
        assertDoesNotThrow(() -> MemberValidator.validateId(1));
    }

    @Test
    void validateIdRejectsNullAndNonPositiveValues() {
        assertEquals("Member id is required.",
                assertThrows(IllegalArgumentException.class, () -> MemberValidator.validateId(null)).getMessage());
        assertEquals("Member id must be greater than 0.",
                assertThrows(IllegalArgumentException.class, () -> MemberValidator.validateId(0)).getMessage());
        assertEquals("Member id must be greater than 0.",
                assertThrows(IllegalArgumentException.class, () -> MemberValidator.validateId(-5)).getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"emma.hill88@email.com", "user-name@sub.example.se", "a_b@domain.org"})
    void validateEmailAcceptsValidFormats(String email) {
        assertDoesNotThrow(() -> MemberValidator.validateEmail(email));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void validateEmailRejectsBlank(String email) {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.validateEmail(email)
        );
        assertEquals("Email cannot be empty.", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-an-email", "missing@tld", "@domain.com", "user@domain.c", "user name@domain.com"})
    void validateEmailRejectsInvalidFormats(String email) {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.validateEmail(email)
        );
        assertEquals("Email format is invalid.", ex.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void validatePasswordRejectsBlank(String password) {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.validatePassword(password)
        );
        assertEquals("Password cannot be empty.", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"active", "SUSPENDED", "Expired", " active "})
    void validateStatusAcceptsAllowedValuesCaseInsensitively(String status) {
        assertDoesNotThrow(() -> MemberValidator.validateStatus(status));
    }

    @ParameterizedTest
    @ValueSource(strings = {"banned", "inactive", "pending"})
    void validateStatusRejectsUnknownValues(String status) {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.validateStatus(status)
        );
        assertEquals("Invalid status. Allowed: active, suspended, expired.", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"standard", "PREMIUM", " Standard "})
    void validateMembershipTypeAcceptsAllowedValues(String type) {
        assertDoesNotThrow(() -> MemberValidator.validateMembershipType(type));
    }

    @ParameterizedTest
    @ValueSource(strings = {"vip", "gold"})
    void validateMembershipTypeRejectsUnknownValues(String type) {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.validateMembershipType(type)
        );
        assertEquals("Invalid membership type. Allowed: standard, premium.", ex.getMessage());
    }

    @Test
    void validateChangePasswordDtoEnforcesConfirmationAndDifference() {
        ChangePasswordDto samePassword = new ChangePasswordDto();
        samePassword.setMemberId(1);
        samePassword.setCurrentPassword("Secret123");
        samePassword.setNewPassword("Secret123");
        samePassword.setConfirmNewPassword("Secret123");

        IllegalArgumentException sameEx = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.validateChangePasswordDto(samePassword)
        );
        assertEquals("New password must be different from current password.", sameEx.getMessage());

        ChangePasswordDto mismatch = new ChangePasswordDto();
        mismatch.setMemberId(1);
        mismatch.setCurrentPassword("OldPass123");
        mismatch.setNewPassword("NewPass123");
        mismatch.setConfirmNewPassword("DifferentPass");

        IllegalArgumentException mismatchEx = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.validateChangePasswordDto(mismatch)
        );
        assertEquals("New password confirmation does not match.", mismatchEx.getMessage());

        mismatch.setConfirmNewPassword("NewPass123");
        assertDoesNotThrow(() -> MemberValidator.validateChangePasswordDto(mismatch));
    }

    @Test
    void validateAdminChangePasswordDtoEnforcesConfirmation() {
        AdminChangePasswordDto dto = new AdminChangePasswordDto();
        dto.setMemberId(5);
        dto.setNewPassword("ResetPass1");
        dto.setConfirmNewPassword("WrongPass2");

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.validateAdminChangePasswordDto(dto)
        );
        assertEquals("Password confirmation does not match.", ex.getMessage());

        dto.setConfirmNewPassword("ResetPass1");
        assertDoesNotThrow(() -> MemberValidator.validateAdminChangePasswordDto(dto));
    }

    @Test
    void validateDtosAcceptValidDataAndRejectNull() {
        assertThrows(IllegalArgumentException.class, () -> MemberValidator.validateCreateMemberDto(null));
        assertThrows(IllegalArgumentException.class, () -> MemberValidator.validateUpdateMemberAdminDto(null));
        assertThrows(IllegalArgumentException.class, () -> MemberValidator.validateUpdateMyProfileDto(null));

        CreateMemberDto createDto = new CreateMemberDto();
        createDto.setFirstName("Ada");
        createDto.setLastName("Lovelace");
        createDto.setEmail("ada@example.com");
        createDto.setPassword("Pass1234");
        assertDoesNotThrow(() -> MemberValidator.validateCreateMemberDto(createDto));

        UpdateMemberDto updateDto = new UpdateMemberDto();
        updateDto.setId(3);
        updateDto.setFirstName("Ada");
        updateDto.setLastName("Lovelace");
        updateDto.setEmail("ada@example.com");
        updateDto.setMembershipDate(LocalDate.of(2024, 1, 15));
        updateDto.setMembershipType("premium");
        updateDto.setStatus("active");
        assertDoesNotThrow(() -> MemberValidator.validateUpdateMemberAdminDto(updateDto));

        UpdateMyProfileDto profileDto = new UpdateMyProfileDto();
        profileDto.setFirstName("Ada");
        profileDto.setLastName("Lovelace");
        profileDto.setEmail("ada@example.com");
        assertDoesNotThrow(() -> MemberValidator.validateUpdateMyProfileDto(profileDto));
    }

    @Test
    void validateLoginAccessAllowsActiveAndSuspendedButBlocksExpired() {
        Member active = memberWithStatus("active");
        Member suspended = memberWithStatus("suspended");
        Member expired = memberWithStatus("expired");

        assertDoesNotThrow(() -> MemberValidator.validateLoginAccess(active));
        assertDoesNotThrow(() -> MemberValidator.validateLoginAccess(suspended));

        MemberException ex = assertThrows(
                MemberException.class,
                () -> MemberValidator.validateLoginAccess(expired)
        );
        assertEquals("Your membership has expired. Login is not allowed.", ex.getMessage());
    }

    @Test
    void validateReaderActionAccessBlocksSuspendedAndExpiredAccounts() {
        Member active = memberWithStatus("ACTIVE");
        Member suspended = memberWithStatus("suspended");
        Member expired = memberWithStatus("expired");

        assertDoesNotThrow(() -> MemberValidator.validateReaderActionAccess(active));

        MemberException suspendedEx = assertThrows(
                MemberException.class,
                () -> MemberValidator.validateReaderActionAccess(suspended)
        );
        assertEquals("Your account is suspended. Borrowing, reserving, and renewing are not allowed.",
                suspendedEx.getMessage());

        MemberException expiredEx = assertThrows(
                MemberException.class,
                () -> MemberValidator.validateReaderActionAccess(expired)
        );
        assertEquals("Your membership has expired. Borrowing, reserving, and renewing are not allowed.",
                expiredEx.getMessage());
    }

    @Test
    void getNormalizedStatusRejectsNullOrBlankStatus() {
        Member missingStatus = memberWithStatus("   ");
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> MemberValidator.getNormalizedStatus(missingStatus)
        );
        assertEquals("Member status is missing.", ex.getMessage());
    }

    private static Member memberWithStatus(String status) {
        return new Member(1, "Test", "User", "test@example.com",
                LocalDate.of(2023, 5, 1), "standard", status, "secret", "READER");
    }
}
