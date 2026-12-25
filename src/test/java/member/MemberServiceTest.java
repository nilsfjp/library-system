package member;

import loan.LoanService;
import loan.LoanSummaryDto;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private LoanService loanService;

    private MemberService memberService;
    private Member librarian;
    private Member activeReader;
    private Member suspendedReader;
    private Member expiredReader;

    @BeforeEach
    void setUp() {
        memberService = new MemberService(memberRepository, loanService, new MemberMapper());
        librarian = new Member(1, "Emma", "Hill", "emma.hill88@email.com",
                LocalDate.of(2022, 10, 14), "standard", "active", PasswordHasher.hash("QaMzTpLs"), "LIBRARIAN");
        activeReader = new Member(8, "Abigail", "Thomas", "abigail.thomas4@email.com",
                LocalDate.of(2021, 7, 30), "standard", "active", PasswordHasher.hash("PlMnBcXa"), "READER");
        suspendedReader = new Member(17, "Amelia", "Wright", "amelia.wright8@email.com",
                LocalDate.of(2018, 3, 31), "standard", "suspended", "CrFvTgBy", "READER");
        expiredReader = new Member(36, "Ava", "White", "ava.white25@email.com",
                LocalDate.of(2022, 8, 4), "standard", "expired", "NyUiOpAs", "READER");
    }

    @Test
    void authenticateSucceedsWithHashedPasswordWithoutRewritingDatabase() throws SQLException {
        when(memberRepository.getByEmail("emma.hill88@email.com")).thenReturn(Optional.of(librarian));

        Optional<Member> result = memberService.authenticate("emma.hill88@email.com", "QaMzTpLs");

        assertTrue(result.isPresent());
        assertEquals(1, result.get().getId());
        verify(memberRepository, never()).updatePassword(anyInt(), anyString());
    }

    @Test
    void authenticateSupportsAndTransparentlyUpgradesLegacyPlaintextSeedPassword() throws SQLException {
        Member legacySeedMember = new Member(1, "Emma", "Hill", "emma.hill88@email.com",
                LocalDate.of(2022, 10, 14), "standard", "active", "QaMzTpLs", "LIBRARIAN");
        when(memberRepository.getByEmail("emma.hill88@email.com")).thenReturn(Optional.of(legacySeedMember));

        Optional<Member> result = memberService.authenticate("emma.hill88@email.com", "QaMzTpLs");

        assertTrue(result.isPresent());
        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(memberRepository).updatePassword(eq(1), hashCaptor.capture());

        String upgradedHash = hashCaptor.getValue();
        assertTrue(PasswordHasher.isHashed(upgradedHash));
        assertNotEquals("QaMzTpLs", upgradedHash);
        assertTrue(PasswordHasher.verify("QaMzTpLs", upgradedHash));
        assertEquals(upgradedHash, result.get().getPassword());
    }

    @Test
    void authenticateAllowsSuspendedAccountAndUpgradesLegacyPassword() throws SQLException {
        when(memberRepository.getByEmail("amelia.wright8@email.com")).thenReturn(Optional.of(suspendedReader));

        Optional<Member> result = memberService.authenticate("amelia.wright8@email.com", "CrFvTgBy");

        assertTrue(result.isPresent());
        assertEquals("suspended", result.get().getStatus());
        verify(memberRepository).updatePassword(eq(17), anyString());
        assertTrue(PasswordHasher.isHashed(result.get().getPassword()));
    }

    @Test
    void authenticateBlocksExpiredAccountWithoutUpgradingPassword() throws SQLException {
        when(memberRepository.getByEmail("ava.white25@email.com")).thenReturn(Optional.of(expiredReader));

        MemberException ex = assertThrows(
                MemberException.class,
                () -> memberService.authenticate("ava.white25@email.com", "NyUiOpAs")
        );

        assertEquals("Your membership has expired. Login is not allowed.", ex.getMessage());
        verify(memberRepository, never()).updatePassword(anyInt(), anyString());
    }

    @Test
    void authenticateReturnsEmptyForWrongPasswordOrUnknownEmail() throws SQLException {
        when(memberRepository.getByEmail("abigail.thomas4@email.com")).thenReturn(Optional.of(activeReader));
        when(memberRepository.getByEmail("nobody@email.com")).thenReturn(Optional.empty());

        assertTrue(memberService.authenticate("abigail.thomas4@email.com", "WrongPass").isEmpty());
        assertTrue(memberService.authenticate("nobody@email.com", "AnyPass").isEmpty());
        verify(memberRepository, never()).updatePassword(anyInt(), anyString());
    }

    @Test
    void changeOwnPasswordVerifiesCurrentPasswordAndStoresPbkdf2Hash() throws SQLException {
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));

        ChangePasswordDto dto = new ChangePasswordDto();
        dto.setMemberId(8);
        dto.setCurrentPassword("PlMnBcXa");
        dto.setNewPassword("NewStrongPass99");
        dto.setConfirmNewPassword("NewStrongPass99");

        boolean changed = memberService.changeOwnPassword(activeReader, dto);

        assertTrue(changed);
        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(memberRepository).updatePassword(eq(8), hashCaptor.capture());
        assertTrue(PasswordHasher.isHashed(hashCaptor.getValue()));
        assertTrue(PasswordHasher.verify("NewStrongPass99", hashCaptor.getValue()));
    }

    @Test
    void changeOwnPasswordSupportsLegacyPlaintextCurrentPasswordAndRejectsWrongPassword() throws SQLException {
        when(memberRepository.getById(17)).thenReturn(Optional.of(suspendedReader));

        ChangePasswordDto wrongDto = new ChangePasswordDto();
        wrongDto.setMemberId(17);
        wrongDto.setCurrentPassword("WrongCurrent");
        wrongDto.setNewPassword("NewPass123");
        wrongDto.setConfirmNewPassword("NewPass123");

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> memberService.changeOwnPassword(suspendedReader, wrongDto)
        );
        assertEquals("Current password is incorrect.", ex.getMessage());

        ChangePasswordDto validDto = new ChangePasswordDto();
        validDto.setMemberId(17);
        validDto.setCurrentPassword("CrFvTgBy");
        validDto.setNewPassword("UpgradedPass456");
        validDto.setConfirmNewPassword("UpgradedPass456");

        assertTrue(memberService.changeOwnPassword(suspendedReader, validDto));
        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(memberRepository).updatePassword(eq(17), hashCaptor.capture());
        assertTrue(PasswordHasher.isHashed(hashCaptor.getValue()));
        assertTrue(PasswordHasher.verify("UpgradedPass456", hashCaptor.getValue()));
    }

    @Test
    void selfServiceMemberOperationsEnforceCallerIdentity() throws SQLException {
        ChangePasswordDto otherMemberDto = new ChangePasswordDto();
        otherMemberDto.setMemberId(17);
        otherMemberDto.setCurrentPassword("CrFvTgBy");
        otherMemberDto.setNewPassword("HijackPass1");
        otherMemberDto.setConfirmNewPassword("HijackPass1");

        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> memberService.changeOwnPassword(null, otherMemberDto)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> memberService.changeOwnPassword(activeReader, otherMemberDto)).getMessage());

        UpdateMyProfileDto profileDto = new UpdateMyProfileDto();
        profileDto.setFirstName("Abigail");
        profileDto.setLastName("Thomas");
        profileDto.setEmail("abigail.thomas4@email.com");
        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> memberService.updateOwnProfile(null, profileDto)).getMessage());

        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> memberService.getProfileById(null, 8)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> memberService.getProfileById(activeReader, 17)).getMessage());

        when(memberRepository.getById(17)).thenReturn(Optional.of(suspendedReader));
        assertTrue(memberService.getProfileById(librarian, 17).isPresent());
        verify(memberRepository, never()).updatePassword(anyInt(), anyString());
    }

    @Test
    void adminOperationsEnforceLibrarianRole() throws SQLException {
        CreateMemberDto createDto = new CreateMemberDto();
        createDto.setFirstName("New");
        createDto.setLastName("Reader");
        createDto.setEmail("new@email.com");
        createDto.setPassword("InitPass1");

        UpdateMemberDto updateDto = new UpdateMemberDto();
        updateDto.setId(8);
        updateDto.setFirstName("Abigail");
        updateDto.setLastName("Thomas");
        updateDto.setEmail("abigail.thomas4@email.com");
        updateDto.setMembershipDate(LocalDate.of(2021, 7, 30));
        updateDto.setMembershipType("standard");
        updateDto.setStatus("active");

        AdminChangePasswordDto adminPassDto = new AdminChangePasswordDto();
        adminPassDto.setMemberId(8);
        adminPassDto.setNewPassword("ResetPass1");
        adminPassDto.setConfirmNewPassword("ResetPass1");

        assertEquals("User is not authorized.",
                assertThrows(IllegalArgumentException.class, () -> memberService.getAllForAdminView(null)).getMessage());
        assertEquals("Access denied.",
                assertThrows(IllegalArgumentException.class, () -> memberService.getAllForAdminView(activeReader)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> memberService.searchMembersForAdmin(activeReader, "ema"));
        assertThrows(IllegalArgumentException.class, () -> memberService.createMemberByAdmin(activeReader, createDto));
        assertThrows(IllegalArgumentException.class, () -> memberService.updateMemberByAdmin(activeReader, updateDto));
        assertThrows(IllegalArgumentException.class, () -> memberService.deleteMemberByAdmin(activeReader, 8));
        assertThrows(IllegalArgumentException.class, () -> memberService.changeMemberPasswordByAdmin(activeReader, adminPassDto));

        verify(memberRepository, never()).save(any());
        verify(memberRepository, never()).update(any());
        verify(memberRepository, never()).deleteById(anyInt());
        verify(memberRepository, never()).updatePassword(anyInt(), anyString());
    }

    @Test
    void createMemberByAdminHashesPasswordAndRejectsDuplicateEmail() throws SQLException {
        CreateMemberDto dto = new CreateMemberDto();
        dto.setFirstName("Sven");
        dto.setLastName("Berg");
        dto.setEmail("sven.berg@email.com");
        dto.setPassword("StartPass123");

        Member persisted = new Member(51, "Sven", "Berg", "sven.berg@email.com",
                LocalDate.now(), "standard", "active", PasswordHasher.hash("StartPass123"), "READER");

        when(memberRepository.getByEmail("sven.berg@email.com"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(persisted));

        Optional<MemberAdminDto> created = memberService.createMemberByAdmin(librarian, dto);

        assertTrue(created.isPresent());
        assertEquals(51, created.get().getId());

        ArgumentCaptor<Member> memberCaptor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).save(memberCaptor.capture());
        String savedPassword = memberCaptor.getValue().getPassword();
        assertTrue(PasswordHasher.isHashed(savedPassword));
        assertNotEquals("StartPass123", savedPassword);
        assertTrue(PasswordHasher.verify("StartPass123", savedPassword));

        when(memberRepository.getByEmail("sven.berg@email.com")).thenReturn(Optional.of(persisted));
        IllegalArgumentException duplicateEx = assertThrows(
                IllegalArgumentException.class,
                () -> memberService.createMemberByAdmin(librarian, dto)
        );
        assertEquals("Email is already in use.", duplicateEx.getMessage());
    }

    @Test
    void changeMemberPasswordByAdminHashesNewPassword() throws SQLException {
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));

        AdminChangePasswordDto dto = new AdminChangePasswordDto();
        dto.setMemberId(8);
        dto.setNewPassword("AdminReset99");
        dto.setConfirmNewPassword("AdminReset99");

        assertTrue(memberService.changeMemberPasswordByAdmin(librarian, dto));

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(memberRepository).updatePassword(eq(8), hashCaptor.capture());
        assertTrue(PasswordHasher.isHashed(hashCaptor.getValue()));
        assertTrue(PasswordHasher.verify("AdminReset99", hashCaptor.getValue()));
    }

    @Test
    void deleteMemberByAdminBlocksWhenActiveLoansExistAndDeletesWhenNoneExist() throws SQLException {
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(loanService.getActiveLoansByMember(librarian, 8)).thenReturn(List.of(
                new LoanSummaryDto(1, "Dune", LocalDate.now(), LocalDate.now().plusWeeks(2), false)
        ));

        MemberException ex = assertThrows(
                MemberException.class,
                () -> memberService.deleteMemberByAdmin(librarian, 8)
        );
        assertEquals(
                "Member cannot be deleted because they have borrowed books that are not returned yet.",
                ex.getMessage()
        );
        verify(memberRepository, never()).deleteById(8);

        when(loanService.getActiveLoansByMember(librarian, 8)).thenReturn(List.of());
        assertTrue(memberService.deleteMemberByAdmin(librarian, 8));
        verify(memberRepository).deleteById(8);
    }

    @Test
    void deleteMemberByAdminReturnsFalseWhenMemberNotFound() throws SQLException {
        when(memberRepository.getById(999)).thenReturn(Optional.empty());

        assertFalse(memberService.deleteMemberByAdmin(librarian, 999));
        verify(memberRepository, never()).deleteById(999);
    }

    @Test
    void updateOwnProfileRejectsEmailOwnedByAnotherMember() throws SQLException {
        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(memberRepository.getByEmail("emma.hill88@email.com")).thenReturn(Optional.of(librarian));

        UpdateMyProfileDto dto = new UpdateMyProfileDto();
        dto.setFirstName("Abigail");
        dto.setLastName("Thomas");
        dto.setEmail("emma.hill88@email.com");

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> memberService.updateOwnProfile(activeReader, dto)
        );
        assertEquals("Email is already in use.", ex.getMessage());
        verify(memberRepository, never()).update(any());
    }

    @Test
    void librarianCanListSearchAndUpdateMembersWithEmailUniquenessCheck() throws SQLException {
        when(memberRepository.getAll()).thenReturn(List.of(librarian, activeReader));
        when(memberRepository.search("Abigail")).thenReturn(List.of(activeReader));

        List<MemberAdminDto> all = memberService.getAllForAdminView(librarian);
        assertEquals(2, all.size());

        List<MemberAdminDto> found = memberService.searchMembersForAdmin(librarian, " Abigail ");
        assertEquals(1, found.size());
        assertEquals("abigail.thomas4@email.com", found.getFirst().getEmail());

        assertThrows(IllegalArgumentException.class, () -> memberService.searchMembersForAdmin(librarian, "   "));

        UpdateMemberDto updateDto = new UpdateMemberDto();
        updateDto.setId(8);
        updateDto.setFirstName("Abigail");
        updateDto.setLastName("Thomas");
        updateDto.setEmail("abigail.thomas4@email.com");
        updateDto.setMembershipDate(LocalDate.of(2021, 7, 30));
        updateDto.setMembershipType("premium");
        updateDto.setStatus("suspended");

        when(memberRepository.getById(8)).thenReturn(Optional.of(activeReader));
        when(memberRepository.getByEmail("abigail.thomas4@email.com")).thenReturn(Optional.of(activeReader));

        Optional<MemberAdminDto> updated = memberService.updateMemberByAdmin(librarian, updateDto);
        assertTrue(updated.isPresent());
        assertEquals("suspended", updated.get().getStatus());
        assertEquals("premium", updated.get().getMembershipType());
        verify(memberRepository).update(activeReader);
    }
}
